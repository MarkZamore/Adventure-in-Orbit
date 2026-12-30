package orbit;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("orbitdata")
@Mod.EventBusSubscriber(modid="orbitdata", value=Dist.CLIENT)
public final class OrbitData {
    private static boolean waitingForMenu;
    public static void drawToasts(net.minecraft.client.gui.components.toasts.ToastComponent toasts,
                                  net.minecraft.client.gui.GuiGraphics graphics) {
        var mc = Minecraft.m_91087_();
        String screen = mc.f_91080_ == null ? "" : mc.f_91080_.getClass().getName();
        if (mc.m_91265_() != null || screen.equals("cyou.rimuru.rimulib.mc1201.client.render.ShaderWarmupScreen")
                || screen.equals("ru.lovashik0.videointro.VideoIntroScreen")) {
            if (!waitingForMenu) System.out.println("[Orbit] Toast drawing deferred");
            waitingForMenu = true;
            return;
        }
        if (waitingForMenu) System.out.println("[Orbit] Toast drawing resumed");
        waitingForMenu = false;
        toasts.m_94920_(graphics);
    }

    // RimuLib draws its next screen under the fading stars. Supply an opaque
    // backdrop and give the real title to the intro listener only on return.
    private static final class WarmupTarget extends net.minecraft.client.gui.screens.Screen {
        private final net.minecraft.client.gui.screens.TitleScreen title;
        WarmupTarget(net.minecraft.client.gui.screens.TitleScreen title) {
            super(net.minecraft.network.chat.Component.m_237119_());
            this.title = title;
        }
        @Override public void m_88315_(net.minecraft.client.gui.GuiGraphics g, int x, int y, float tick) {
            g.m_280509_(0, 0, f_96543_, f_96544_, 0xff000000);
        }
    }

    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void warmup(net.minecraftforge.client.event.ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof WarmupTarget target) {
            event.setNewScreen(target.title);
            System.out.println("[Orbit] Shooting Star warmup returned");
            return;
        }
        if (!(event.getNewScreen() instanceof net.minecraft.client.gui.screens.TitleScreen title)) return;
        String pkg = "cyou.rimuru.rimulib.mc1201.client.render.";
        try {
            Class<?> shader = Class.forName(pkg+"ShaderWarmup");
            if (!Boolean.TRUE.equals(shader.getMethod("any").invoke(null))) return;
            Object gpu = Class.forName(pkg+"GpuCheck").getMethod("result").invoke(null);
            if (!Boolean.TRUE.equals(gpu.getClass().getMethod("compatible").invoke(gpu))) return;
            var ctor = Class.forName(pkg+"ShaderWarmupScreen").getConstructor(net.minecraft.client.gui.screens.Screen.class);
            if (Boolean.TRUE.equals(shader.getMethod("offer").invoke(null))) {
                event.setNewScreen((net.minecraft.client.gui.screens.Screen)ctor.newInstance(new WarmupTarget(title)));
                System.out.println("[Orbit] Shooting Star warmup before intro");
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Review RimuLib 1.4.6 warmup API", error);
        }
    }
    // Sable rejects world-sized spatial queries. Steve only needs entities
    // already loaded on this server. Preserve the original box and predicate.
    public static <T extends net.minecraft.world.entity.Entity> java.util.List<T> loadedInBox(
            net.minecraft.world.level.LevelAccessor level, Class<T> type,
            net.minecraft.world.phys.AABB bounds, java.util.function.Predicate<? super T> filter) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel server))
            return level.m_6443_(type, bounds, filter);
        var matches = new java.util.ArrayList<T>();
        for (var entity : server.m_8583_()) {
            if (type.isInstance(entity) && entity.m_20191_().m_82381_(bounds) && filter.test(type.cast(entity)))
                matches.add(type.cast(entity));
        }
        return matches;
    }
    private static net.minecraft.client.gui.screens.ReceivingLevelScreen terrain;
    public static void waitForTerrain(){
        var mc=Minecraft.m_91087_();
        terrain=null;
        if(mc.f_91074_!=null && mc.f_91073_!=null &&
                (mc.f_91080_==null || mc.f_91080_ instanceof net.minecraft.client.gui.screens.DeathScreen)){
            terrain=new net.minecraft.client.gui.screens.ReceivingLevelScreen();
            mc.m_91152_(terrain);
            System.out.println("[Orbit] Waiting for respawn terrain");
        }
    }
    public static void positionArrived(){
        if(terrain!=null && Minecraft.m_91087_().f_91080_==terrain){
            terrain.m_202375_();
            System.out.println("[Orbit] Position received for respawn");
        }
        terrain=null;
    }
    // Xaero reports its footprint in GUI pixels, rounded down. Re-read it every frame
    // to cover screen resize, F11, GUI scale changes and changes to minimap settings.
    public static int minimapOffset(){
        var module=xaero.hud.minimap.BuiltInHudModules.MINIMAP;
        var map=module.getCurrentSession();
        if(map==null || !map.isActive())return 0;
        var window=Minecraft.m_91087_().m_91268_();
        double scale=window.m_85449_();
        var transform=module.getUsedTransform();
        if(transform.fromBottom || transform.fromRight || transform.centered)return 0;
        int y=map.getEffectiveY(window.m_85446_(),scale);
        var box=module.getPushState();
        if(box!=null && box.h==map.getHeight(scale))y=Math.max(y,box.y);
        return mapOffset(y,map.getHeight(1.0),scale);
    }
    public static int mapOffset(int y,int size,double scale){
        // Reserve Xaero's coordinate row and let Aura's built-in six-pixel margin follow.
        return Math.max(0,y+(int)Math.ceil(size/scale)+12);
    }

    private static final java.util.Map<String,String> phrases=new java.util.HashMap<>();
    private static final java.util.Map<java.util.regex.Pattern,String> patterns=new java.util.LinkedHashMap<>();
    static {
        try(var input=OrbitData.class.getResourceAsStream("phrases.tsv")){
            String table=new String(input.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);
            for(String row:table.split("\n")){
                var pair=row.split("\t");
                String raw=pair[0];
                if(raw.contains("\1") || raw.contains("%s")){
                    String[] parts=raw.split("\1|%s",-1);
                    String regex=java.util.Arrays.stream(parts).map(java.util.regex.Pattern::quote)
                        .collect(java.util.stream.Collectors.joining("(.{0,128}?)"));
                    patterns.put(java.util.regex.Pattern.compile(regex),pair[1]);
                }else phrases.put(raw,pair[1]);
            }
        }catch(java.io.IOException e){throw new IllegalStateException(e);}
    }
    // Keep the English fallback on the wire. Each client resolves its own language.
    public static net.minecraft.network.chat.MutableComponent phrase(String text){
        String key=phrases.get(text);
        if(key!=null)return net.minecraft.network.chat.Component.m_264568_(key,text);
        if(text!=null && text.length()<512)for(var entry:patterns.entrySet()){
            var match=entry.getKey().matcher(text);
            if(!match.matches())continue;
            Object[] args=new Object[match.groupCount()];
            for(int i=0;i<args.length;i++)args[i]=match.group(i+1);
            return net.minecraft.network.chat.Component.m_264642_(entry.getValue(),text.replace("%","%%"),args);
        }
        return net.minecraft.network.chat.Component.m_237113_(text);
    }
    // CommunityUI starts its language countdown as soon as the first snapshot arrives.
    // The server may still be creating the owner's first companion at this point.
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void defaultLanguage(net.minecraftforge.event.TickEvent.ClientTickEvent event){
        if(event.phase!=net.minecraftforge.event.TickEvent.Phase.START)return;
        var state=world.borya.client.BoryaClient.snapshot;
        if(state!=null && state.has("viewer") &&
           (!state.has("lang") || state.get("lang").isJsonNull() || state.get("lang").getAsString().isBlank()))
            state.addProperty("lang","ru");
    }
    @SubscribeEvent
    public static void onJoin(ClientPlayerNetworkEvent.LoggingIn event) {
        var options=Minecraft.m_91087_().f_91066_;
        options.m_92157_(CameraType.FIRST_PERSON);
        System.out.println("[Orbit] Camera at login "+options.m_92176_());
    }
}

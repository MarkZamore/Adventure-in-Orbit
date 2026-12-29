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

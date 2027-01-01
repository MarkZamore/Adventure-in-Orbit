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
        showHands(graphics);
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
    // Every camera keeps the actor ID supplied by the server. Tracking clients
    // can watch but never acquire a server lock or send the caster's commands.
    private static int skippedCaster=-1;
    private static long skippedSeed;
    public static boolean watchGalaxy(int id,long seed){
        var mc=Minecraft.m_91087_();
        if(mc.f_91074_==null || mc.f_91073_==null)return false;
        if(mc.f_91074_.m_19879_()==id)return true;
        if(id==skippedCaster && seed==skippedSeed)return false;
        if(!(mc.f_91073_.m_6815_(id) instanceof net.minecraft.client.player.AbstractClientPlayer actor)
                || !actor.m_6084_() || !mc.f_91074_.m_6084_())return false;
        var current=galaxia.client.cinematic.CinematicManager.current();
        if(current!=null)return current.casterId()==id && current.seed()==seed;
        return mc.f_91080_==null && !sceneBusy() && !com.aurafarm.mod.edit.client.EditClient.playing();
    }
    public static void observeGalaxy(galaxia.ability.Ability ability,net.minecraft.world.phys.Vec3 pos,
                                     long seed,int id,int ticks,float yaw,float pitch,int target){
        if(watchGalaxy(id,seed)){
            galaxia.client.cinematic.CinematicManager.startInvocation(ability,pos,seed,id,ticks,yaw,pitch,target);
        }else{
            galaxia.client.invocation.InvocationObservers.start(ability,pos,seed,id,ticks,yaw,pitch,target);
        }
    }
    private static boolean galaxyGuest(){
        var scene=galaxia.client.cinematic.CinematicManager.current();
        var player=Minecraft.m_91087_().f_91074_;
        return scene!=null && player!=null && scene.casterId()!=player.m_19879_();
    }
    public static void endGalaxy(int ability,int id,int ticks){
        if(ticks!=0 || ability!=-1 || !galaxyGuest())return;
        if(galaxia.client.cinematic.CinematicManager.current().casterId()==id)
            galaxia.client.cinematic.CinematicManager.stop();
    }
    public static void stopOwnedGalaxy(){
        if(!galaxyGuest())galaxia.client.cinematic.CinematicManager.stop();
    }
    @SubscribeEvent
    public static void exitGalaxy(net.minecraftforge.client.event.InputEvent.Key key){
        if(key.getKey()!=256 || key.getAction()!=1 || !galaxyGuest())return;
        var scene=galaxia.client.cinematic.CinematicManager.current();
        skippedCaster=scene.casterId();
        skippedSeed=scene.seed();
        galaxia.client.cinematic.CinematicManager.stop();
    }

    // Ten Rings distributes casts to nearby clients already. Borrow the camera,
    // never the caster's authority to signal an impact or cancel the attack.
    private static java.util.UUID guestCast;
    public static boolean selectFilm(boolean local, Object current, java.util.UUID caster, boolean burst, boolean enabled){
        if(local){guestCast=null;return true;}
        if(current!=null || burst || !enabled)return false;
        guestCast=caster;
        return true;
    }
    public static boolean viewingCast(){return guestCast!=null;}
    public static net.minecraft.client.player.AbstractClientPlayer filmActor(Minecraft mc){
        if(guestCast==null)return mc.f_91074_;
        if(mc.f_91073_!=null && mc.f_91073_.m_46003_(guestCast) instanceof net.minecraft.client.player.AbstractClientPlayer actor)
            return actor;
        return null;
    }

    // Post effects can replace the completed world color buffer. Finish the
    // directed scene just before the HUD, keeping the original stage and timer.
    private static net.minecraftforge.client.event.RenderLevelStageEvent pendingFilm;
    private static boolean presenting;
    private static net.minecraft.client.Camera spellCamera;
    private static float spellPartial;
    private static java.lang.reflect.Method spellRender;
    private static boolean drawingSpell, reportedSpell;
    private static int wandPasses;
    private static boolean drawingWand;
    public static boolean deferWand(int pass){
        if(drawingWand || Minecraft.m_91087_().f_91066_.f_92062_ ||
                net.godwand.client.AtomicPostFx.shaderPackActive())return false;
        wandPasses|=pass;
        return true;
    }
    private static void finishWand(){
        int passes=wandPasses;
        if(passes==0)return;
        wandPasses=0;
        drawingWand=true;
        try{
            if((passes&1)!=0)net.godwand.client.GodWandPostFxManager.renderAfterWorld();
            if((passes&2)!=0)net.godwand.client.AtomicPostFx.renderAfterWorld();
            if((passes&4)!=0)net.godwand.client.DominionPostFx.renderAfterWorld();
        }finally{drawingWand=false;}
    }
    public static boolean deferSpell(net.minecraft.client.Camera camera,float partial){
        if(drawingSpell)return false;
        spellCamera=null;
        if(!cyou.rimuru.rimulib.mc1201.client.api.FilmApi.active()
                || Minecraft.m_91087_().f_91066_.f_92062_)return false;
        spellCamera=camera;
        spellPartial=partial;
        return true;
    }
    private static void finishSpell(){
        if(spellCamera==null)return;
        var camera=spellCamera;
        spellCamera=null;
        drawingSpell=true;
        try{
            if(spellRender==null)spellRender=Class.forName("cyou.rimuru.rimulib.mc1201.client.render.PostFx")
                    .getMethod("render",net.minecraft.client.Camera.class,float.class);
            spellRender.invoke(null,camera,spellPartial);
            if(!reportedSpell)System.out.println("[Orbit] Spell composite before HUD");
            reportedSpell=true;
        }catch(ReflectiveOperationException ex){
            throw new IllegalStateException("Review RimuLib 1.4.6 PostFx",ex);
        }finally{drawingSpell=false;}
    }
    public static boolean deferFilm(net.minecraftforge.client.event.RenderLevelStageEvent e,boolean cinema){
        if(presenting || e.getStage()!=net.minecraftforge.client.event.RenderLevelStageEvent.Stage.AFTER_LEVEL)return false;
        pendingFilm=null;
        if(!cinema || Minecraft.m_91087_().f_91066_.f_92062_)return false;
        pendingFilm=e;
        return true;
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST,receiveCanceled=true)
    public static void presentFilm(net.minecraftforge.client.event.RenderGuiEvent.Pre event){
        finishWand();
        finishSpell();
        if(pendingFilm==null)return;
        var stage=pendingFilm;
        pendingFilm=null;
        presenting=true;
        try{dev.tenrings.RingsClient.render(stage);}
        finally{presenting=false;}
    }

    // Allow the spell packet and its first camera frame to arrive before
    // starting the edit. Do not start the music or advance the edit offscreen.
    private static final java.util.ArrayDeque<com.aurafarm.mod.edit.Edits.Start> edits=new java.util.ArrayDeque<>();
    private static com.aurafarm.mod.edit.Edits.Start replay;
    private static int quietTicks;
    private static boolean waited;
    private static java.lang.reflect.Field ringsCinema;
    public static boolean sceneBusy(){
        var mc=Minecraft.m_91087_();
        if(mc.f_91074_==null)return false;
        if(mc.f_91080_!=null && mc.f_91080_.getClass().getName().equals(
                "com.benji.netherman.client.gui.AzazelHumanCutsceneScreen"))return true;
        if((mc.m_91288_() instanceof net.minecraft.world.entity.decoration.ArmorStand && world.borya.client.BoryaClient.selected()!=null)
                || galaxia.client.cinematic.CinematicManager.isActive()
                || cyou.rimuru.rimulib.mc1201.client.api.FilmApi.active()
                || net.godwand.api.client.GodWandClientApi.isCutsceneActive()
                || com.fqkeh.illusioner.client.encounter.VictoryCinematic.active()
                || fr.limbbylimb.client.camera.VictimCamera.isActive())return true;
        try{
            if(ringsCinema==null){
                ringsCinema=dev.tenrings.RingsClient.class.getDeclaredField("cinema");
                ringsCinema.setAccessible(true);
            }
            return ringsCinema.getBoolean(null);
        }catch(ReflectiveOperationException ex){
            throw new IllegalStateException("Review Ten Rings camera flag",ex);
        }
    }
    public static boolean queueEdit(com.aurafarm.mod.edit.Edits.Start packet){
        if(packet==replay || Minecraft.m_91087_().f_91074_==null)return false;
        if(edits.isEmpty())quietTicks=0;
        if(edits.stream().noneMatch(p->p.serial()==packet.serial()))edits.addLast(packet);
        return true;
    }
    public static void cancelEdits(){
        edits.clear();
        quietTicks=0;
        waited=false;
    }
    @SubscribeEvent
    public static void playEdit(net.minecraftforge.event.TickEvent.ClientTickEvent event){
        if(event.phase!=net.minecraftforge.event.TickEvent.Phase.END)return;
        if(galaxyGuest()){
            var scene=galaxia.client.cinematic.CinematicManager.current();
            var actor=scene.caster();
            if(actor==null || !actor.m_6084_() || !Minecraft.m_91087_().f_91074_.m_6084_())
                galaxia.client.cinematic.CinematicManager.stop();
        }
        if(edits.isEmpty())return;
        var player=Minecraft.m_91087_().f_91074_;
        if(player==null || !player.m_6084_()){cancelEdits();return;}
        if(sceneBusy()){
            if(!waited)System.out.println("[Orbit] Aura edit waiting for scene "+edits.peek().serial());
            waited=true;
            quietTicks=0;
            return;
        }
        if(com.aurafarm.mod.edit.client.EditClient.playing() || ++quietTicks<4)return;
        replay=edits.removeFirst();
        quietTicks=0;
        try{
            if(waited)System.out.println("[Orbit] Aura edit after scene "+replay.serial());
            waited=false;
            com.aurafarm.mod.edit.client.EditClient.start(replay);
        }finally{replay=null;}
    }

    // The name tag event can be suppressed entirely. Track rendered mobs even
    // when another renderer bypasses the name tag hook used by PatPat.
    private static boolean reportedPat;
    private static final java.util.Map<Integer,Float> patTargets=new java.util.HashMap<>();
    @SubscribeEvent
    public static void clearLabels(net.minecraftforge.event.TickEvent.RenderTickEvent e){
        if(e.phase==net.minecraftforge.event.TickEvent.Phase.START){patTargets.clear();spellCamera=null;wandPasses=0;}
    }
    private static void trackPat(net.minecraft.world.entity.Entity entity){
        var pats=net.lopymine.patpat.client.manager.PatPatClientManager.PAT_ENTITIES;
        if(!pats.isEmpty() && pats.containsKey(entity.m_20148_())){
            patTargets.put(entity.m_19879_(),
                Math.abs(com.mojang.blaze3d.systems.RenderSystem.getProjectionMatrix().m11()));
        }
    }
    @SubscribeEvent
    public static void patMob(net.minecraftforge.client.event.RenderLivingEvent.Post<?,?> event){
        if(!(event.getEntity() instanceof net.minecraft.world.entity.player.Player))trackPat(event.getEntity());
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void patLabel(net.minecraftforge.client.event.RenderNameTagEvent event){
        if(event.getResult()==net.minecraftforge.eventbus.api.Event.Result.DENY)trackPat(event.getEntity());
    }
    private static void showHands(net.minecraft.client.gui.GuiGraphics g){
        var mc=Minecraft.m_91087_();
        var player=mc.f_91074_;
        if(player==null || mc.f_91066_.f_92062_ || patTargets.isEmpty())return;
        var camera=mc.m_91290_().f_114358_;
        if(camera==null)return;
        for(var pat:net.lopymine.patpat.client.manager.PatPatClientManager.PAT_ENTITIES.values()){
            var living=pat.getEntity();
            if(living==null || living==player || living.m_20145_())continue;
            var focal=patTargets.get(living.m_19879_());
            if(focal==null || !player.m_142582_(living))continue;
            var eye=camera.m_90583_();
            var at=living.m_20318_(mc.m_91296_());
            var delta=new org.joml.Vector3f((float)(at.f_82479_-eye.f_82479_),
                (float)(at.f_82480_-eye.f_82480_)+living.m_20206_()+0.18f,(float)(at.f_82481_-eye.f_82481_));
            new org.joml.Quaternionf(camera.m_253121_()).conjugate().transform(delta);
            // Camera in 1.20.1 looks along +Z, with +X to its left.
            if(delta.z<=0.1f)continue;
            float scale=focal/(2f*delta.z);
            var animation=pat.getAnimation();
            int frames=animation.getFrameConfig().totalFrames();
            int index=pat.getCurrentFrame();
            int w=g.m_280182_(),h=g.m_280206_();
            int size=Math.max(1,Math.round(h*scale*0.85f));
            int x=Math.round(w*.5f-h*scale*delta.x)-size/2;
            int y=Math.round(h*.5f-h*scale*delta.y)-size/2;
            com.mojang.blaze3d.systems.RenderSystem.enableBlend();
            com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
            com.mojang.blaze3d.systems.RenderSystem.disableDepthTest();
            try{
                g.m_280411_(animation.getTexture(),x,y,size,size,(float)index,0f,1,1,frames,1);
            }finally{
                com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
                com.mojang.blaze3d.systems.RenderSystem.disableBlend();
            }
            if(!reportedPat)System.out.println("[Orbit] PatPat sprite "+x+","+y+" size="+size+" "+animation.getTexture());
            reportedPat=true;
        }
    }

    // BodyLooks.of falls back to a player skin if no rendered model was
    // recorded. Cache the vanilla shape before a skeleton can die off camera.
    // Limb by Limb can replace it later with the actual rendered variant.
    private static fr.limbbylimb.client.gore.BodyShape boneShape;
    @SubscribeEvent
    public static void skeletonLook(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if (!event.getLevel().m_5776_()) return;
        var entity = event.getEntity();
        String type;
        if (entity.getClass() == net.minecraft.world.entity.monster.Skeleton.class) type = "skeleton";
        else if (entity instanceof net.minecraft.world.entity.monster.Stray) type = "stray";
        else if (entity instanceof net.minecraft.world.entity.monster.WitherSkeleton) type = "wither_skeleton";
        else return;
        var owner = entity.m_20148_();
        if (fr.limbbylimb.client.gore.BodyLooks.drawnShape(owner) != null) return;
        if (boneShape == null) {
            var model = new net.minecraft.client.model.SkeletonModel<>(
                    net.minecraft.client.model.SkeletonModel.m_170942_().m_171564_());
            var parts = fr.limbbylimb.client.mob.mc1.MobParts.of(model);
            var shape = fr.limbbylimb.client.gore.ModelShapes.of(parts.body(), parts::part);
            if (shape == null) return;
            boneShape = shape.of(fr.limbbylimb.limb.BodyKind.BONE);
        }
        fr.limbbylimb.client.gore.BodyLooks.record(owner,
                new net.minecraft.resources.ResourceLocation("minecraft", "textures/entity/skeleton/" + type + ".png"),
                boneShape);
    }

    // EntityFrame identifies the body pass, unlike the global camera setting
    // which is also first-person while drawing portraits and inventory previews.
    private static boolean reportedHead, reportedGear;
    public static boolean hideOwnHead(net.minecraft.world.entity.Entity entity, boolean portrait) {
        if (portrait || entity != Minecraft.m_91087_().f_91074_) return false;
        var frame = fr.limbbylimb.client.render.mc1.EntityFrame.of(entity);
        if (frame == null || !frame.firstPersonBody) return false;
        if (!reportedHead) System.out.println("[Orbit] First-person Aura head skipped");
        reportedHead = true;
        return true;
    }
    public static boolean hideOwnGear(net.minecraft.world.entity.Entity entity, Object bone) {
        if (!(bone instanceof Enum<?> part) || !part.name().equals("HEAD") || !hideOwnHead(entity, false)) return false;
        if (!reportedGear) System.out.println("[Orbit] First-person Aura headwear skipped");
        reportedGear = true;
        return true;
    }

    private static long loginStart;
    private static boolean positioned;
    private static net.minecraft.client.gui.screens.ReceivingLevelScreen joining;
    @SubscribeEvent
    public static void joinTick(net.minecraftforge.event.TickEvent.ClientTickEvent event) {
        if (loginStart == 0 || event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var mc = Minecraft.m_91087_();
        var player = mc.f_91074_;
        if (player == null || mc.f_91073_ == null || !player.m_6084_()) {
            loginStart = 0;
            joining = null;
            return;
        }
        var pos = player.m_20183_();
        boolean ready = positioned && mc.f_91073_.m_46805_(pos)
                && (player.m_5833_() || mc.f_91060_.m_202430_(pos));
        if (ready || System.nanoTime() - loginStart >= 30_000_000_000L) {
            System.out.println("[Orbit] Login terrain ready=" + ready);
            loginStart = 0;
            if (joining != null && mc.f_91080_ == joining) joining.m_7379_();
            joining = null;
        } else if (mc.f_91080_ == null) {
            // Only cover the gap left when a mod replaces the vanilla loading
            // screen. Do not replace character creation or disconnect screens.
            joining = new net.minecraft.client.gui.screens.ReceivingLevelScreen();
            mc.m_91152_(joining);
        }
    }
    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        loginStart = 0;
        spellCamera=null;
        wandPasses=0;
        cancelEdits();
        guestCast=null;
        pendingFilm=null;
        rightBottom=0;
        joining = terrain = null;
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
        positioned = true;
        if(terrain!=null && Minecraft.m_91087_().f_91080_==terrain){
            terrain.m_202375_();
            System.out.println("[Orbit] Position received for respawn");
        }
        terrain=null;
    }
    // Xaero reports its footprint in GUI pixels, rounded down. Re-read it every frame
    // to cover screen resize, F11, GUI scale changes and changes to minimap settings.
    // MrBeast scales the mission stack with the GUI height, including optional timer and cash.
    private static int rightBottom;
    public static void measureRightHud(float y,float height){
        rightBottom=(int)Math.ceil(y+height);
    }
    public static int rightHudTop(){
        return Math.max(72,rightBottom+6);
    }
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
        loginStart = System.nanoTime();
        positioned = false;
        joining = null;
        var options=Minecraft.m_91087_().f_91066_;
        options.m_92157_(CameraType.FIRST_PERSON);
        System.out.println("[Orbit] Camera at login "+options.m_92176_());
    }
}

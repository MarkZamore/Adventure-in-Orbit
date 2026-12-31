"""Build QA instrumentation for an isolated ForgeRuntimeQa reentry only. No shipped changes."""
import argparse
import os
from pathlib import Path
import subprocess

parser=argparse.ArgumentParser()
parser.add_argument('work',type=Path)
args=parser.parse_args()
work=args.work.resolve()
if not work.is_relative_to(Path('artifacts/agent-runs').resolve()):
    raise ValueError('Use a QA directory')
out=work/'probe'
out.mkdir(parents=True,exist_ok=True)
src=Path('tools/ForgeRuntimeQa/QaLifecycleAgent.java').read_text(encoding='utf8')
src=src.replace('optionsType.getDeclaredMethod("m_247394_").invoke(null)', 'optionsType.getConstructor(long.class,boolean.class,boolean.class).newInstance(-1693753585317500188L,true,false)')
anchor='event("client_state", state);'
if src.count(anchor)!=1: raise ValueError('Unrecognized instrumentation')
src=src.replace('private int menuSamples;', 'private int menuSamples; private boolean located; private volatile int nextProbe; private int filmWait; private volatile Object priorPlayer; private int respawnSamples;')
src=src.replace(anchor,anchor+'''
        if(player!=null && "net.minecraft.client.gui.screens.PauseScreen".equals(className(screen))){
            mc.getMethod("m_91152_",Class.forName("net.minecraft.client.gui.screens.Screen",true,mc.getClassLoader())).invoke(client,(Object)null);
            return false;
        }
        if(priorPlayer!=null && player!=null && player!=priorPlayer && respawnSamples<4){
            var py=player.getClass().getMethod("m_20186_").invoke(player);
            event("respawn_sample",Map.of("screen",String.valueOf(className(screen)),"y",py.toString()));
            if(screen==null && ++respawnSamples==2){
                var cl=mc.getClassLoader();
                var camera=Class.forName("net.minecraft.client.CameraType",true,cl);
                var options=mc.getField("f_91066_").get(client);
                options.getClass().getMethod("m_92157_",camera).invoke(options,camera.getField("FIRST_PERSON").get(null));
                var type=Class.forName("net.minecraft.client.gui.screens.inventory.InventoryScreen",true,cl);
                var inventory=type.getConstructor(Class.forName("net.minecraft.world.entity.player.Player",true,cl)).newInstance(player);
                mc.getMethod("m_91152_",Class.forName("net.minecraft.client.gui.screens.Screen",true,cl)).invoke(client,inventory);
            }else if(respawnSamples==2 && "net.minecraft.client.gui.screens.inventory.InventoryScreen".equals(className(screen))){
                var target=mc.getMethod("m_91385_");
                var take=Class.forName("net.minecraft.client.Screenshot",true,mc.getClassLoader()).getMethod("m_92279_",target.getReturnType());
                try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                    img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve("inventory.png"));
                }
                event("inventory_preview",Map.of("file","inventory.png"));
                mc.getMethod("m_91152_",Class.forName("net.minecraft.client.gui.screens.Screen",true,mc.getClassLoader())).invoke(client,(Object)null);
            }else if(respawnSamples==4)event("respawn_ready",Map.of("y",py.toString()));
        }
        if (screen!=null && screen.getClass().getName().equals("com.aurafarm.mod.looks.client.GenesScreen")) {
            Class<?> type=screen.getClass();
            for(String key:List.of("tone","hair")){
                var f=type.getDeclaredField(key);f.setAccessible(true);f.setInt(screen,key.equals("tone")?2:3);
            }
            var pick=type.getDeclaredMethod("pick",int.class);
            pick.setAccessible(true);pick.invoke(screen,0);
            event("appearance_submit",Map.of("tone",2,"hair",3));
        }
        if(nextProbe==1 && filmWait++<7)return false;
        if (screen==null && player!=null && located && nextProbe>=2 && nextProbe<=5) {
            var cl=mc.getClassLoader();
            var options=mc.getField("f_91066_").get(client);
            var camera=Class.forName("net.minecraft.client.CameraType",true,cl);
            var set=options.getClass().getMethod("m_92157_",camera);
            var target=mc.getMethod("m_91385_");
            var screenshot=Class.forName("net.minecraft.client.Screenshot",true,cl);
            var take=screenshot.getMethod("m_92279_",target.getReturnType());
            if (nextProbe==4 || nextProbe==2) {
                var looks=Class.forName("fr.limbbylimb.client.gore.BodyLooks",true,cl);
                var look=looks.getMethod("of",UUID.class).invoke(null,new UUID(0x0000000100000002L,0x0000000300000004L));
                var texture=look.getClass().getMethod("texture").invoke(look);
                event("skeleton_texture",Map.of("file",texture.toString(),"phase",nextProbe));
            }
            if(nextProbe==2)CompletableFuture.delayedExecutor(12000,TimeUnit.MILLISECONDS,(Executor)server).execute(()->{
                try{
                    Object commands=method(server.getClass(),"m_129892_").invoke(server);
                    Object base=method(server.getClass(),"m_129893_").invoke(server);
                    var run=commands.getClass().getMethod("m_230957_",base.getClass(),String.class);
                    // The companion can kill a hostile mob during the camera tests.
                    run.invoke(commands,base,"execute unless entity @e[tag=OrbitQaSkel] run summon minecraft:skeleton 3 221 -4 {Tags:[OrbitQaSkel],NoAI:1b}");
                    run.invoke(commands,base,"data merge entity @e[tag=OrbitQaSkel,limit=1] {Invulnerable:0b}");
                    var killed=run.invoke(commands,base,"damage @e[tag=OrbitQaSkel,limit=1] 100 minecraft:player_attack by @p");
                    event("skeleton_damage",Map.of("success",killed));
                    // Rank and cooldown differ on reentry. Use the native server
                    // command path when this kill did not start an edit.
                    Object world=method(server.getClass(),"m_129783_").invoke(server);
                    var sl=Class.forName("net.minecraft.server.level.ServerLevel",true,cl);
                    Object real=((List<?>)sl.getMethod("m_6907_").invoke(world)).get(0);
                    var sp=Class.forName("net.minecraft.server.level.ServerPlayer",true,cl);
                    var edits=Class.forName("com.aurafarm.mod.edit.EditServer",true,cl);
                    if(!(boolean)edits.getMethod("active",sp).invoke(null,real)){
                        var reason=Class.forName("com.aurafarm.mod.edit.Edits$Reason",true,cl);
                        var text=Class.forName("net.minecraft.network.chat.Component",true,cl);
                        var title=text.getMethod("m_237113_",String.class).invoke(null,"Orbit QA");
                        var start=edits.getDeclaredMethod("start",sp,reason,text,text,int.class,String.class,String.class);
                        start.setAccessible(true);
                        start.invoke(null,real,reason.getField("COMMAND").get(null),title,title,0xffffff,"","s40");
                        event("edit_command",Map.of("sent",true));
                    }
                }catch(Exception ex){ex.printStackTrace();}
            });
            String filename="paper-bag-"+nextProbe+".png";
            try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve(filename));
            }
            event("paper_bag_frame",Map.of("file",filename,"camera",options.getClass().getMethod("m_92176_").invoke(options).toString()));
            if(nextProbe==5 || nextProbe==3) {
                player.getClass().getMethod("m_146926_",float.class).invoke(player,0f);
                player.getClass().getMethod("m_146922_",float.class).invoke(player,nextProbe==5?5f:0f);
            }
            if(nextProbe==5){
                var packet=Class.forName("com.manolitodev.senorbestia.net.Net$Hud",true,cl);
                long now=(long)level.getClass().getMethod("m_46467_").invoke(level);
                var mission=packet.getConstructor(String.class,String.class,String.class,boolean.class,int.class,long.class,int.class,boolean.class,int.class,int.class,String.class)
                    .newInstance("ЗАДАНИЕ","Беги к дому за миллион","minecraft:compass",false,1,now+2400L,2400,true,171,0,"к особняку");
                var panel=Class.forName("com.manolitodev.senorbestia.client.Hud",true,cl);
                var money=Class.forName("com.manolitodev.senorbestia.net.Net$Dinero",true,cl);
                panel.getMethod("dinero",money).invoke(null,money.getConstructor(int.class,int.class).newInstance(1000000,0));
                var show=panel.getMethod("estado",packet);
                show.invoke(null,mission);
                for(int ms=100;ms<=3000;ms+=100)CompletableFuture.delayedExecutor(ms,TimeUnit.MILLISECONDS,(Executor)client).execute(()->{
                    try{show.invoke(null,mission);}catch(Exception ex){ex.printStackTrace();}
                });
            }
            if(nextProbe==4){
                var orbit=Class.forName("orbit.OrbitData",true,cl);
                var bottom=orbit.getDeclaredField("rightBottom");bottom.setAccessible(true);
                event("hud_spacing",Map.of("top",orbit.getMethod("rightHudTop").invoke(null),"bottom",bottom.getInt(null)));
                var manager=Class.forName("net.lopymine.patpat.client.manager.PatPatClientManager",true,cl);
                var config=Class.forName("net.lopymine.patpat.client.config.resourcepack.PlayerConfig",true,cl);
                var living=Class.forName("net.minecraft.world.entity.LivingEntity",true,cl);
                var cow=Class.forName("net.minecraft.world.entity.animal.Cow",true,cl);
                var pat=manager.getMethod("pat",living,config);
                for(Object mob:(Iterable<?>)level.getClass().getMethod("m_104735_").invoke(level)){
                    if(cow.isInstance(mob)){
                        var animation=pat.invoke(null,mob,config.getMethod("currentSession").invoke(null));
                        event("patpat",Map.of("entity",mob.toString(),"animation",animation!=null));
                        // Repeat the actual pat during first-join chunk uploads, which may
                        // consume the duration of a single animation before the next frame.
                        for(int delay:new int[]{550,1100})CompletableFuture.delayedExecutor(delay,TimeUnit.MILLISECONDS,(Executor)client).execute(()->{
                            try{pat.invoke(null,mob,config.getMethod("currentSession").invoke(null));}
                            catch(Exception ex){ex.printStackTrace();}
                        });
                        break;
                    }
                }
                for(int ms:new int[]{190,420,750,1250})java.util.concurrent.CompletableFuture.delayedExecutor(ms,java.util.concurrent.TimeUnit.MILLISECONDS,(Executor)client).execute(()->{
                    try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                        img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve("pat-"+ms+".png"));
                    }catch(Exception ex){ex.printStackTrace();}
                });
            }
            if(nextProbe==3)set.invoke(options,camera.getField("THIRD_PERSON_FRONT").get(null));
            if(nextProbe==2){
                set.invoke(options,camera.getField("FIRST_PERSON").get(null));
                var rings=Class.forName("dev.tenrings.RingsClient",true,cl);
                var cast=Class.forName("dev.tenrings.TenRings$Cast",true,cl);
                var ctor=cast.getDeclaredConstructors()[0];ctor.setAccessible(true);
                var receive=rings.getDeclaredMethod("receive",cast);receive.setAccessible(true);
                var vec=Class.forName("net.minecraft.world.phys.Vec3",true,cl).getConstructor(double.class,double.class,double.class);
                var owner=player.getClass().getMethod("m_20148_").invoke(player);
                var source=vec.newInstance(0d,221d,0d);
                var dest=vec.newInstance(0d,221d,35d);
                // Optional QA fixture input for an unattended client. Do not move
                // the user's OS focus. Restore Minecraft's flag after the sample.
                var focusField=mc.getDeclaredField("f_91022_");focusField.setAccessible(true);
                boolean simulateFocus=Files.exists(evidence.resolve("simulate-focus.flag"));
                boolean[] priorFocus={false};
                for(int ms:new int[]{10400,11900,13300,14500,16400,17900})CompletableFuture.delayedExecutor(ms,TimeUnit.MILLISECONDS,(Executor)client).execute(()->{
                    try{
                        String root="cyou.rimuru.rimulib.mc1201.client.";
                        var film=Class.forName(root+"api.FilmApi",true,cl);
                        var director=Class.forName(root+"cinematic.CutsceneDirector",true,cl);
                        var atomic=Class.forName("net.godwand.client.AtomicRenderer",true,cl);
                        var fx=Class.forName("net.godwand.network.AtomicFxPayload",true,cl);
                        var cameraFx=Class.forName("net.godwand.client.AtomicCinematic",true,cl);
                        if(ms==10400){
                            var entity=Class.forName("net.minecraft.world.entity.Entity",true,cl);
                            var vector=vec.getDeclaringClass();
                            var subject=film.getMethod("follow",entity,vector).invoke(null,player,dest);
                            var rail=film.getMethod("rail",List.class,List.class,float.class).invoke(null,
                                List.of(vec.newInstance(-4d,224d,3d),vec.newInstance(3d,224d,4d)),List.of(source,source),65f);
                            var shot=film.getMethod("cut",int.class,int.class,Class.forName(root+"cinematic.Shot$Path",true,cl)).invoke(null,0,140,rail);
                            var movie=film.getMethod("film",Class.forName(root+"cinematic.Subject",true,cl),String.class,String.class,int.class,List.class)
                                .invoke(null,subject,"Orbit QA","",140,List.of(shot));
                            film.getMethod("play",movie.getClass()).invoke(null,movie);
                        }
                        if(ms==14500){
                            if(simulateFocus){
                                priorFocus[0]=focusField.getBoolean(client);
                                event("atomic_focus_input",Map.of("original",priorFocus[0],"simulated",true));
                                focusField.setBoolean(client,true);
                            }
                            director.getMethod("clearAll").invoke(null);
                            long start=(long)level.getClass().getMethod("m_46467_").invoke(level);
                            var packet=fx.getConstructors()[0].newInstance(player.getClass().getMethod("m_19879_").invoke(player),start,0d,221d,0d,fx.getField("CHARGE").getInt(null),0L);
                            atomic.getMethod("receive",fx).invoke(null,packet);
                        }
                        var dispatcher=mc.getMethod("m_91290_").invoke(client);
                        var view=dispatcher.getClass().getField("f_114358_").get(dispatcher);
                        event("spell_camera",Map.of("ms",ms,"busy",Class.forName("orbit.OrbitData",true,cl).getMethod("sceneBusy").invoke(null),"eye",view.getClass().getMethod("m_90583_").invoke(view).toString(),
                            "player",player.getClass().getMethod("m_20182_").invoke(player).toString(),
                            "shared",film.getMethod("everyone").invoke(null),
                            "rimu",film.getMethod("active").invoke(null),"atomic",cameraFx.getMethod("active").invoke(null),
                            "focused",mc.getMethod("m_91302_").invoke(client)));
                        if(ms!=10400 && ms!=14500)try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                            img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve("spell-"+ms+".png"));
                        }
                        if(ms==17900){
                            atomic.getMethod("reset").invoke(null);
                            cameraFx.getMethod("reset").invoke(null);
                        }
                    }catch(Exception ex){ex.printStackTrace();}
                    finally{if(ms==17900 && simulateFocus){
                        try{focusField.setBoolean(client,priorFocus[0]);}catch(Exception ex){ex.printStackTrace();}
                    }}
                });
                var remote=new UUID(47L,92L);
                var orbit=Class.forName("orbit.OrbitData",true,cl);
                var viewing=orbit.getMethod("viewingCast");
                var dismiss=rings.getDeclaredMethod("dismiss");dismiss.setAccessible(true);
                var cinema=rings.getDeclaredField("cinema");cinema.setAccessible(true);
                var own=rings.getDeclaredField("own");own.setAccessible(true);
                // Both paths enter the mod's packet handler. No destructive cast in the test world.
                receive.invoke(null,ctor.newInstance(42L,owner,180,true,false,0f,source,dest));
                receive.invoke(null,ctor.newInstance(43L,remote,180,false,false,0f,source,dest));
                event("film_priority",Map.of("local",!(boolean)viewing.invoke(null)));
                receive.invoke(null,ctor.newInstance(43L,remote,-1,false,false,0f,source,dest));
                for(int ms:new int[]{3500,5200,7500,9500})CompletableFuture.delayedExecutor(ms,TimeUnit.MILLISECONDS,(Executor)client).execute(()->{
                    try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                        var current=own.get(null);
                        var frame=current.getClass().getDeclaredField("frame");frame.setAccessible(true);
                        event("tenrings",Map.of("ms",ms,"busy",orbit.getMethod("sceneBusy").invoke(null),"cinema",cinema.getBoolean(null),"guest",viewing.invoke(null),"frame",frame.getFloat(current)));
                        img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve("cast-"+ms+".png"));
                        if(ms==5200){
                            receive.invoke(null,ctor.newInstance(42L,owner,-1,true,false,0f,source,dest));
                            receive.invoke(null,ctor.newInstance(44L,remote,170,false,false,0f,source,dest));
                        }
                        if(ms==9500){
                            dismiss.invoke(null);
                            event("viewer_exit",Map.of("worldEffectKept",own.get(null)!=null,"hudRestored",!cinema.getBoolean(null)));
                            receive.invoke(null,ctor.newInstance(44L,remote,-1,false,false,0f,source,dest));
                        }
                    }catch(Exception ex){ex.printStackTrace();}
                });
            }

        }
        if (player != null && server != null && level != null && screen == null && (!located || nextProbe>0 && --nextProbe==0)) {
            boolean second=located; located = true;
            if(!second)try{
                var loader=mc.getClassLoader();
                var phone=Class.forName("com.aurafarm.mod.phone.PhoneScreen",true,loader);
                var ctor=phone.getDeclaredConstructor(int.class);
                ctor.setAccessible(true);
                Object test=ctor.newInstance(-1);
                phone.getMethod("m_6575_",mc,int.class,int.class).invoke(test,client,480,300);
                var page=phone.getDeclaredField("page");page.setAccessible(true);
                var reels=page.getType().getDeclaredField("REELS");reels.setAccessible(true);
                page.set(test,reels.get(null));
                var buffers=mc.getMethod("m_91269_").invoke(client);
                var source=buffers.getClass().getMethod("m_110104_").invoke(buffers);
                var graphics=Class.forName("net.minecraft.client.gui.GuiGraphics",true,loader);
                Object drawing=graphics.getConstructor(mc,buffers.getClass().getMethod("m_110104_").getReturnType()).newInstance(client,source);
                var render=phone.getMethod("m_88315_",graphics,int.class,int.class,float.class);
                var down=phone.getMethod("m_6375_",double.class,double.class,int.class);
                var up=phone.getMethod("m_6348_",double.class,double.class,int.class);
                var drag=phone.getMethod("m_7979_",double.class,double.class,int.class,double.class,double.class);
                var wheel=phone.getMethod("m_6050_",double.class,double.class,double.class);
                var fields=new java.util.HashMap<String,java.lang.reflect.Field>();
                for(Class<?> type:List.of(phone,phone.getSuperclass()))
                    for(var f:type.getDeclaredFields()){f.setAccessible(true);fields.put(f.getName(),f);}
                double x=fields.get("scrX").getInt(test)+12.0,y=fields.get("tabY").getInt(test)+10.0;
                render.invoke(test,drawing,-1,-1,0f);
                boolean empty=((List<?>)fields.get("clips").get(test)).isEmpty();
                // Simulate the original unconditional cleanup between press and release.
                down.invoke(test,x,y,0);
                var release=phone.getDeclaredMethod("releaseClip");release.setAccessible(true);
                boolean captured=fields.get("pressed").get(test)!=null;
                release.invoke(test);
                up.invoke(test,x,y,0);
                boolean baseline=captured && page.get(test)==reels.get(null) && fields.get("pressed").get(test)==null;
                down.invoke(test,x,y,0);
                render.invoke(test,drawing,-1,-1,0f);
                up.invoke(test,0d,0d,0);
                boolean cancel=page.get(test)==reels.get(null);
                down.invoke(test,x,y,0);
                for(int frame=0;frame<3;frame++)render.invoke(test,drawing,-1,-1,0f);
                up.invoke(test,x,y,0);
                boolean home=page.get(test).toString().equals("HOME");
                page.set(test,reels.get(null));
                var entry=Class.forName("com.aurafarm.mod.phone.Social$Entry",true,loader).getDeclaredConstructors()[0];
                entry.setAccessible(true);
                var entries=new java.util.ArrayList<Object>();
                for(long id:List.of(1L,2L))entries.add(entry.newInstance(id,0,null,null,0L,0L,false,List.of()));
                fields.get("clips").set(test,entries);
                var id=fields.get("id");id.setLong(test,1L);
                wheel.invoke(test,x,130d,-1d);
                boolean moved=id.getLong(test)==2L;
                down.invoke(test,x,150d,0);
                drag.invoke(test,x,80d,0,0d,-70d);
                up.invoke(test,x,80d,0);
                boolean swipe=fields.get("direction").getInt(test)==1 && fields.get("settling").getLong(test)!=0;
                var scroll=phone.getDeclaredMethod("scroll",int.class);scroll.setAccessible(true);
                scroll.invoke(test,fields.get("direction").getInt(test));
                event("phone_controls",Map.of("empty",empty,"baseline",baseline,"cancel",cancel,"home",home,
                    "wheel",moved,"swipe",swipe && id.getLong(test)==1L));
            }catch(Throwable ex){
                while(ex.getCause()!=null)ex=ex.getCause();
                event("phone_failure",Map.of("error",ex.toString(),"at",ex.getStackTrace()[0].toString()));
            }
            if(!second)try{
                var cl=player.getClass().getClassLoader();
                var minecraftClass=Class.forName("net.minecraft.client.Minecraft",true,cl);
                Object gameClient=minecraftClass.getMethod("m_91087_").invoke(null);
                Object gameWindow=minecraftClass.getMethod("m_91268_").invoke(gameClient);
                var setScale=gameWindow.getClass().getMethod("m_85378_",double.class);
                double previous=(double)gameWindow.getClass().getMethod("m_85449_").invoke(gameWindow);
                var offset=Class.forName("orbit.OrbitData",true,cl).getMethod("minimapOffset");
                var module=Class.forName("xaero.hud.minimap.BuiltInHudModules",true,cl).getField("MINIMAP").get(null);
                Object mapSession=module.getClass().getMethod("getCurrentSession").invoke(module);
                try{
                    for(int scale:new int[]{1,2,3,4,5,6,1}){
                        setScale.invoke(gameWindow,(double)scale);
                        int top=(int)offset.invoke(null)+6;
                        int height=(int)mapSession.getClass().getMethod("getHeight",double.class).invoke(mapSession,(double)scale);
                        int mapY=(int)mapSession.getClass().getMethod("getEffectiveY",int.class,double.class).invoke(mapSession,720/scale,(double)scale);
                        event("aura_map",Map.of("scale",scale,"top",top,"mapBottom",mapY+height));
                    }
                }finally{setScale.invoke(gameWindow,previous);}
                var dispatcher=mc.getMethod("m_91290_").invoke(client);
                var renderer=dispatcher.getClass().getMethod("m_114382_",Class.forName("net.minecraft.world.entity.Entity",true,cl)).invoke(dispatcher,player);
                var liveModel=renderer.getClass().getMethod("m_7200_").invoke(renderer);
                for(String part:List.of("f_102808_","f_102810_","f_102811_")){
                    Object bone=liveModel.getClass().getField(part).get(liveModel);
                    event("player_bone",Map.of("part",part,"class",bone.getClass().getName()));
                }
                var settings=Class.forName("world.borya.client.ClientAi",true,cl).getDeclaredField("SETTINGS");
                settings.setAccessible(true);
                Object ai=settings.get(null);
                for(String key:List.of("enabled","selected","hasShared"))
                    System.out.println("[OrbitQA] Borya "+key+"="+ai.getClass().getMethod(key).invoke(ai));
                var layer=Class.forName("com.aurafarm.mod.skin.client.HeadLayer",true,cl);
                var observer=layer.getDeclaredField("observer");
                observer.setAccessible(true);
                Object old=observer.get(null);
                var matrix=Class.forName("org.joml.Matrix4f",true,cl);
                var y=matrix.getMethod("m31");
                var x=matrix.getMethod("m30");
                var sy=matrix.getMethod("m11");
                var tilt=matrix.getMethod("m21");
                int[] count={0};
                Object watch=java.lang.reflect.Proxy.newProxyInstance(cl,new Class[]{observer.getType()},(proxy,m,av)->{
                    if(old!=null)m.invoke(old,av);
                    if(av!=null && av.length==3 && av[0]==player && count[0]<240){
                        Object mat=av[2];
                        if((float)x.invoke(mat)>50 && (float)y.invoke(mat)>50){
                            count[0]++;
                            System.out.println("[OrbitQA] portrait "+y.invoke(mat)+" "+sy.invoke(mat)+" "+tilt.invoke(mat));
                        }
                    }
                    return null;
                });
                layer.getMethod("onDraw",observer.getType()).invoke(null,watch);
            }catch(Throwable e){e.printStackTrace();}
            if(second)try {
                var cl=player.getClass().getClassLoader();
                var scene=Class.forName("orbit.SceneBody",true,cl);
                var draw=java.util.Arrays.stream(scene.getDeclaredMethods()).filter(x->x.getName().equals("drawPart")).findFirst().get();
                draw.setAccessible(true);
                var args=draw.getParameterTypes();
                var stack=args[3].getConstructor().newInstance();
                int[] total={0};
                Object sink=java.lang.reflect.Proxy.newProxyInstance(cl,new Class[]{args[4]},(proxy,m,av)->{
                    if(av!=null && av.length==14){
                        for(Object val:av)if(val instanceof Float n && !Float.isFinite(n))throw new ArithmeticException();
                        total[0]++;
                    }
                    return null;
                });
                for(Object part:args[1].getEnumConstants()){
                    String bone=switch(part.toString()){
                        case "TORSO" -> "Torso2";
                        case "LEFT_ARM" -> "leftArmSteve";
                        case "RIGHT_ARM" -> "rightArmSteve";
                        case "LEFT_LEG" -> "LeftLeg";
                        default -> "RightLeg";
                    };
                    draw.invoke(null,player,part,bone,stack,sink,15728880,0,1f,1f,1f,1f);
                }
                var head=Class.forName("com.aurafarm.mod.skin.client.HeadShape",true,cl);
                Object shape=head.getMethod("of",Class.forName("net.minecraft.world.entity.player.Player",true,cl)).invoke(null,player);
                Method mesh=head.getDeclaredMethod("mesh");mesh.setAccessible(true);
                System.out.println("[OrbitQA] mesh vertices="+total[0]+" head="+(shape!=null && mesh.invoke(shape)!=null));
            }catch(Throwable ex){ex.printStackTrace();}
            ((Executor) server).execute(() -> {
                try {
                    Object world = method(server.getClass(),"m_129783_").invoke(server);
                    if(!second)try {
                        var cl=world.getClass().getClassLoader();
                        var registries=Class.forName("net.minecraftforge.registries.ForgeRegistries",true,cl);
                        var registry=Class.forName("net.minecraftforge.registries.IForgeRegistry",true,cl);
                        var items=registries.getField("ITEMS").get(null);
                        var keys=registry.getMethod("getKeys").invoke(items);
                        var all=new java.util.TreeSet<String>();
                        for(Object id:(Iterable<?>)keys)all.add(id.toString());
                        java.nio.file.Files.write(evidence.resolve("items.txt"),all);
                        var manager=method(server.getClass(),"m_129894_").invoke(server);
                        var recipes=(Iterable<?>)method(manager.getClass(),"m_44051_").invoke(manager);
                        var recipe=Class.forName("net.minecraft.world.item.crafting.Recipe",true,cl);
                        var access=Class.forName("net.minecraft.core.RegistryAccess",true,cl);
                        var lookup=method(server.getClass(),"m_206579_").invoke(server);
                        var results=new java.util.TreeSet<String>();
                        for(Object r:recipes){
                            var id=recipe.getMethod("m_6423_").invoke(r);
                            var stack=recipe.getMethod("m_8043_",access).invoke(r,lookup);
                            var item=method(stack.getClass(),"m_41720_").invoke(stack);
                            results.add(id+" "+registry.getMethod("getKey",Object.class).invoke(items,item));
                        }
                        java.nio.file.Files.write(evidence.resolve("recipes.txt"),results);
                    }catch(Throwable error){error.printStackTrace();}
                    Class<?> pos = Class.forName("net.minecraft.core.BlockPos",false,world.getClass().getClassLoader());
                    Object commands=method(server.getClass(),"m_129892_").invoke(server);
                    Object base=method(server.getClass(),"m_129893_").invoke(server);
                    Object sender=method(base.getClass(),"m_81324_").invoke(base);
                    var run=commands.getClass().getMethod("m_230957_",sender.getClass(),String.class);
                    java.util.function.ToIntFunction<String> cmd=line->{
                        try{return (int)run.invoke(commands,sender,line);}
                        catch(Exception ex){throw new IllegalStateException(ex);}
                    };
                    if(!second)try{
                        var cl=world.getClass().getClassLoader();
                        var sl=Class.forName("net.minecraft.server.level.ServerLevel",true,cl);
                        var later=Class.forName("com.aurafarm.mod.village.VillageScan",true,cl).getDeclaredMethod("later",sl,int.class,int.class);
                        later.setAccessible(true);
                        for(int i=-4;i<=4;i++)for(int j=-4;j<=4;j++){
                            var future=(java.util.concurrent.CompletableFuture<?>)later.invoke(null,world,i,j);
                            future.whenComplete((v,e)->{
                                try{if(e!=null || ((java.util.Optional<?>)v).isPresent())event("village_scan",Map.of("value",String.valueOf(e!=null?e:v)));}
                                catch(Exception fail){fail.printStackTrace();}
                            });
                        }
                        var sp=Class.forName("net.minecraft.server.level.ServerPlayer",true,cl);
                        Object real=((List<?>)sl.getMethod("m_6907_").invoke(world)).get(0);
                        Object guest=Class.forName("net.minecraftforge.common.util.FakePlayerFactory",true,cl).getMethod("getMinecraft",sl).invoke(null,world);
                        var story=Class.forName("com.manolitodev.senorbestia.story.Story",true,cl);
                        var ctor=story.getDeclaredConstructor();ctor.setAccessible(true);
                        Object session=ctor.newInstance();
                        var phase=story.getDeclaredField("fase");phase.setAccessible(true);phase.setInt(session,29);
                        var count=story.getDeclaredField("comidos");count.setAccessible(true);count.setInt(session,98);
                        var money=story.getDeclaredField("dinero");money.setAccessible(true);int start=money.getInt(session);
                        var team=Class.forName("orbit.StoryParty",true,cl);
                        team.getMethod("select",story,sp).invoke(null,session,real);
                        var answer=team.getMethod("answer",story,sp);
                        var eat=story.getMethod("comio",sp);
                        for(Object who:List.of(real,guest,real))eat.invoke(session,who);
                        boolean won=(boolean)answer.invoke(null,session,guest);
                        phase.setInt(session,27);
                        for(Object who:List.of(real,guest))story.getMethod("leyoNota",sl,sp).invoke(session,world,who);
                        event("party_test",Map.of("guest",won,"next",answer.invoke(null,session,real),"total",count.getInt(session),"added",money.getInt(session)-start));
                    }catch(Throwable ex){while(ex.getCause()!=null)ex=ex.getCause();event("party_error",Map.of("why",ex.toString()));}
                    if(second){
                        int result=cmd.applyAsInt("execute if data block 0 239 0 Items[{id:'minecraft:oak_planks',Count:4b}]");
                        event("crafter_output",Map.of("success",result));
                        cmd.applyAsInt("fill 0 238 0 0 242 0 minecraft:air");
                        cmd.applyAsInt("forceload remove 0 0");
                        cmd.applyAsInt("spawnpoint @p 0 221 0");
                        cmd.applyAsInt("gamerule doImmediateRespawn true");
                        cmd.applyAsInt("item replace entity @p armor.head with minecraft:air");
                        cmd.applyAsInt("kill @e[tag=OrbitQaPat]");
                        priorPlayer=player;
                        cmd.applyAsInt("tp @p 768 230 768");
                        cmd.applyAsInt("kill @p");
                        return;
                    }
                    // Give the companion safe spawn space even on treetops and over water.
                    cmd.applyAsInt("fill -6 220 -6 6 220 6 minecraft:stone");
                    cmd.applyAsInt("tp @p 0 221 0");
                    cmd.applyAsInt("gamemode survival @p");
                    cmd.applyAsInt("effect give @p resistance 250 5 true");
                    // Exercise the same NATURAL finalizeSpawn path as a desert group, off the player platform.
                    try {
                        var loader=world.getClass().getClassLoader();
                        var types=Class.forName("net.minecraft.world.entity.EntityType",true,loader);
                        var create=types.getMethod("m_20615_",Class.forName("net.minecraft.world.level.Level",true,loader));
                        var lookup=types.getMethod("m_20632_",String.class);
                        var reason=Class.forName("net.minecraft.world.entity.MobSpawnType",true,loader);
                        Object natural=reason.getField("NATURAL").get(null);
                        Object origin=pos.getConstructor(int.class,int.class,int.class).newInstance(4,221,4);
                        Object difficulty=world.getClass().getMethod("m_6436_",pos).invoke(world,origin);
                        var access=world.getClass().getMethod("m_9598_").invoke(world);
                        var keyCls=Class.forName("net.minecraft.resources.ResourceKey",true,loader);
                        var key=Class.forName("net.minecraft.core.registries.Registries",true,loader).getField("f_256952_").get(null);
                        var biomeRegistry=Class.forName("net.minecraft.core.RegistryAccess",true,loader).getMethod("m_175515_",keyCls).invoke(access,key);
                        var location=Class.forName("net.minecraft.resources.ResourceLocation",true,loader);
                        var category=Class.forName("net.minecraft.world.entity.MobCategory",true,loader);
                        for(String name:List.of("desert","ocean","cold_ocean","plains")){
                            Object biome=Class.forName("net.minecraft.core.Registry",true,loader).getMethod("m_7745_",location)
                                .invoke(biomeRegistry,location.getConstructor(String.class).newInstance("minecraft:"+name));
                            var spawns=biome.getClass().getMethod("m_47518_").invoke(biome);
                            String id=name.equals("desert")?"parched":name.equals("plains")?"zombie_horse":"nautilus";
                            Object wanted=((java.util.Optional<?>)lookup.invoke(null,"minecraft:"+id)).orElseThrow();
                            int matches=0;
                            for(Object cat:category.getEnumConstants()){
                                var list=spawns.getClass().getMethod("m_151798_",category).invoke(spawns,cat);
                                for(Object row:(java.util.List<?>)list.getClass().getMethod("m_146338_").invoke(list))
                                    if(row.getClass().getField("f_48404_").get(row)==wanted)matches++;
                            }
                            event("backport_biome",Map.of("biome",name,"id",id,"count",matches));
                        }
                        var mcb=Class.forName("com.moderncontentbackport.ModEntities",true,loader);
                        var gear=Class.forName("com.moderncontentbackport.ModItems",true,loader);
                        for(String item:List.of("CAMEL_HUSK_SPAWN_EGG","PARCHED_SPAWN_EGG","NAUTILUS_SPAWN_EGG","ZOMBIE_NAUTILUS_SPAWN_EGG",
                                "COPPER_NAUTILUS_ARMOR","IRON_NAUTILUS_ARMOR","GOLDEN_NAUTILUS_ARMOR","DIAMOND_NAUTILUS_ARMOR","NETHERITE_NAUTILUS_ARMOR","IRON_SPEAR")){
                            var value=((java.util.function.Supplier<?>)gear.getField(item).get(null)).get();
                            event("backport_item",Map.of("id",item,"class",value.getClass().getName()));
                        }
                        for(String id:List.of("camel_husk","parched","nautilus","zombie_nautilus","bogged","breeze","husk","drowned")){
                            var type=((java.util.Optional<?>)lookup.invoke(null,"minecraft:"+id)).orElseThrow();
                            if(!id.equals("husk") && !id.equals("drowned") &&
                                    type!=((java.util.function.Supplier<?>)mcb.getField(id.toUpperCase(java.util.Locale.ROOT)).get(null)).get())
                                throw new IllegalStateException("Conflicting registry handles "+id);
                            Object sample=create.invoke(type,world);
                            String cls=sample.getClass().getName();
                            event("backport_entity",Map.of("id",id,"class",cls));
                            if(!id.equals("husk") && !id.equals("drowned"))continue;
                            var mob=sample.getClass();
                            var finalizeSpawn=java.util.Arrays.stream(mob.getMethods()).filter(m->m.getName().equals("m_6518_") && m.getParameterCount()==5).findFirst().orElseThrow();
                            String mount="";
                            int tries=0;
                            for(;tries<160 && mount.isEmpty();tries++){
                                Object rider=create.invoke(type,world);
                                mob.getMethod("m_6034_",double.class,double.class,double.class).invoke(rider,4.5,221.0,4.5);
                                finalizeSpawn.invoke(rider,world,difficulty,natural,null,null);
                                if(id.equals("drowned") && mob.getMethod("m_20202_").invoke(rider)==null){
                                    Object trident=Class.forName("net.minecraft.world.item.Items",true,loader).getField("f_42713_").get(null);
                                    var slot=Class.forName("net.minecraft.world.entity.EquipmentSlot",true,loader);
                                    var stack=Class.forName("net.minecraft.world.item.ItemStack",true,loader);
                                    mob.getMethod("m_8061_",slot,stack).invoke(rider,slot.getField("MAINHAND").get(null),
                                        stack.getConstructor(Class.forName("net.minecraft.world.level.ItemLike",true,loader)).newInstance(trident));
                                    mob.getMethod("vb$finalizeSpawn",finalizeSpawn.getParameterTypes()).invoke(rider,world,difficulty,natural,null,null);
                                }
                                Object vehicle=mob.getMethod("m_20202_").invoke(rider);
                                if(vehicle!=null){
                                    mount=vehicle.getClass().getName();
                                    vehicle.getClass().getMethod("m_146870_").invoke(vehicle);
                                }
                                mob.getMethod("m_146870_").invoke(rider);
                            }
                            event("backport_spawn",Map.of("id",id,"attempts",tries,"mount",mount));
                        }
                    }catch(Throwable failure){
                        while(failure.getCause()!=null)failure=failure.getCause();
                        event("backport_failure",Map.of("error",failure.toString()));
                        failure.printStackTrace();
                    }
                    int books=cmd.applyAsInt("clear @p grotesque_steve:manualbook 0");
                    event("manualbooks",Map.of("count",books));
                    int distance=cmd.applyAsInt("locate structure minecraft:trial_chambers");
                    cmd.applyAsInt("forceload add 0 0");
                    var chunk=world.getClass().getMethod("m_6325_",int.class,int.class);
                    chunk.invoke(world,0,0);
                    int core=0;
                    for(int i=0;i<160 && core==0;i++){
                        cmd.applyAsInt("loot give @p loot minecraft:chests/trial_chambers/reward_ominous_unique");
                        core=cmd.applyAsInt("clear @p minecraft:heavy_core");
                        cmd.applyAsInt("clear @p");
                    }
                    event("trial_rewards",Map.of("distance",distance,"cores",core));
                    var levelPlayers=(java.util.List<?>)method(world.getClass(),"m_6907_").invoke(world);
                    var cl=world.getClass().getClassLoader();
                    var pc=Class.forName("net.minecraft.world.entity.player.Player",false,cl);
                    var rating=Class.forName("com.aurafarm.mod.looks.Rating",false,cl);
                    Object person=levelPlayers.get(0);
                    Map<String,Object> stats=new LinkedHashMap<>();
                    for(String attr:List.of("genes","tone","hair","chosen")){
                        stats.put(attr,String.valueOf(rating.getMethod(attr,pc).invoke(null,person)));
                    }
                    event("server_appearance",stats);
                    var literal=Class.forName("orbit.OrbitData",true,cl).getMethod("phrase",String.class);
                    var rendered=Class.forName("net.minecraft.network.chat.Component",false,cl).getMethod("getString");
                    System.out.println("[OrbitQA] localized "+rendered.invoke(literal.invoke(null,"Lets go somewhere else"))+" / "+rendered.invoke(literal.invoke(null,"§4GET OUT.")));
                    Object center = pos.getConstructor(int.class,int.class,int.class).newInstance(0,-16,0);
                    var locate=world.getClass().getMethod("m_215069_",java.util.function.Predicate.class,pos,int.class,int.class,int.class);
                    for(String biome:List.of("minecraft:ice_caves","minecraft:dappled_forest","minecraft:pale_garden","minecraft:sulfur_caves")){
                        java.util.function.Predicate<Object> filter=h->h.toString().contains(biome);
                        Object found=locate.invoke(world,filter,center,4096,48,16);
                        if(found!=null){
                            Object where=found.getClass().getMethod("getFirst").invoke(found);
                            int x=(int)pos.getMethod("m_123341_").invoke(where);
                            int z=(int)pos.getMethod("m_123343_").invoke(where);
                            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++)chunk.invoke(world,(x>>4)+i,(z>>4)+j);
                        }
                        event("biome_probe",Map.of("biome",biome,"result",String.valueOf(found)));
                    }
                    cmd.applyAsInt("fill 0 238 0 0 242 0 minecraft:air");
                    cmd.applyAsInt("setblock 0 239 0 minecraft:chest");
                    int placed=cmd.applyAsInt("setblock 0 240 0 crafter:crafter[orientation=down_east]");
                    int input=cmd.applyAsInt("item replace block 0 240 0 container.0 with minecraft:oak_log");
                    cmd.applyAsInt("setblock 0 241 0 minecraft:redstone_block");
                    event("crafter_input",Map.of("placed",placed,"input",input));
                    cmd.applyAsInt("summon minecraft:skeleton 3 221 -4 {UUID:[I;1,2,3,4],Tags:[OrbitQaSkel],Invulnerable:1b,PersistenceRequired:1b,NoAI:1b,Silent:1b,Fire:-200s}");
                    cmd.applyAsInt("effect give @e[tag=OrbitQaSkel] minecraft:fire_resistance 180 0 true");
                    int bag=cmd.applyAsInt("item replace entity @p armor.head with aurafarm:paper_bag");
                    event("paper_bag",Map.of("equipped",bag));
                    cmd.applyAsInt("tp @p 0.5 221 0.5 0 70");
                    cmd.applyAsInt("item replace entity @p weapon.mainhand with minecraft:air");
                    cmd.applyAsInt("summon minecraft:cow 0.5 221 3.0 {NoAI:1b,Silent:1b,Tags:[OrbitQaPat]}");
                    nextProbe=5;
                } catch(Throwable e) {
                    try { event("biome_probe_error",Map.of("error",e.toString())); }
                    catch(Exception ignored) { e.printStackTrace(); }
                }
            });
        }''')
# Opt-in, short capture of the test client's own render target. Only the QA
# coordinator can arm it, after startup, by writing capture.flag before ready.
src=src.replace('private int menuSamples;', '''
    private long titleTime;
    private int samples;
    private boolean captureDone;
    private int menuSamples;''')
src=src.replace(anchor,anchor+'''
        if (!captureDone && Files.isRegularFile(evidence.resolve("capture.flag")) && level==null) {
            String kind=String.valueOf(className(screen));
            if(kind.endsWith(".TitleScreen") && overlay==null && titleTime==0)titleTime=System.nanoTime();
            if(samples<56 && (titleTime==0 || System.nanoTime()-titleTime < 11500000000L)){
                var target=mc.getMethod("m_91385_");
                var screenshot=Class.forName("net.minecraft.client.Screenshot",true,mc.getClassLoader());
                var take=screenshot.getMethod("m_92279_",target.getReturnType());
                try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                    String file=String.format(Locale.ROOT,"%02d-%s.png",samples++,screen==null?"null":screen.getClass().getSimpleName());
                    img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve(file));
                    event("menu_frame",Map.of("file",file,"screen",kind));
                }
                return false;
            }
            captureDone=true;
        }''')
src=src.replace('Thread.sleep(3000);','Thread.sleep(samples>0 && !captureDone ? (titleTime==0 ? 220 : 650) : 3000);')
src=src.replace('Thread.sleep(250);','Thread.sleep(samples>0 && !captureDone ? 20 : 250);')
java=out/'QaLifecycleAgent.java'
java.write_text(src,encoding='utf8')
jdk=Path(os.environ['JAVA_HOME'])/'bin'
subprocess.run([jdk/'javac.exe','--release','17','-encoding','UTF-8','-d',out,java],check=True)
subprocess.run([jdk/'jar.exe','--create','--file',work/'biome-probe.jar','--manifest',work/'MANIFEST.MF','-C',out,'QaLifecycleAgent.class'],check=True)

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
src=src.replace('private int menuSamples;', 'private int menuSamples; private boolean located; private volatile int nextProbe; private volatile Object priorPlayer; private int respawnSamples;')
src=src.replace(anchor,anchor+'''
        if(player!=null && "net.minecraft.client.gui.screens.PauseScreen".equals(className(screen))){
            mc.getMethod("m_91152_",Class.forName("net.minecraft.client.gui.screens.Screen",true,mc.getClassLoader())).invoke(client,(Object)null);
            return false;
        }
        if(priorPlayer!=null && player!=null && player!=priorPlayer && respawnSamples<4){
            var py=player.getClass().getMethod("m_20186_").invoke(player);
            event("respawn_sample",Map.of("screen",String.valueOf(className(screen)),"y",py.toString()));
            if(screen==null && ++respawnSamples==4)event("respawn_ready",Map.of("y",py.toString()));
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

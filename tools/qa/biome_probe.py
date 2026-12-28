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
src=src.replace('private int menuSamples;', 'private int menuSamples; private boolean located; private volatile int nextProbe;')
src=src.replace(anchor,anchor+'''
        if (screen!=null && screen.getClass().getName().equals("com.aurafarm.mod.looks.client.GenesScreen")) {
            Class<?> type=screen.getClass();
            for(String key:List.of("tone","hair")){
                var f=type.getDeclaredField(key);f.setAccessible(true);f.setInt(screen,key.equals("tone")?2:3);
            }
            var pick=type.getDeclaredMethod("pick",int.class);
            pick.setAccessible(true);pick.invoke(screen,0);
            event("appearance_submit",Map.of("tone",2,"hair",3));
        }
        if ((!located || nextProbe>0 && --nextProbe==0) && player != null && server != null && level != null && screen == null) {
            boolean second=located; located = true;
            if(!second)try{
                var cl=player.getClass().getClassLoader();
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
                    Class<?> pos = Class.forName("net.minecraft.core.BlockPos",false,world.getClass().getClassLoader());
                    Object commands=method(server.getClass(),"m_129892_").invoke(server);
                    Object base=method(server.getClass(),"m_129893_").invoke(server);
                    Object sender=method(base.getClass(),"m_81324_").invoke(base);
                    var run=commands.getClass().getMethod("m_230957_",sender.getClass(),String.class);
                    java.util.function.ToIntFunction<String> cmd=line->{
                        try{return (int)run.invoke(commands,sender,line);}
                        catch(Exception ex){throw new IllegalStateException(ex);}
                    };
                    if(second){
                        int result=cmd.applyAsInt("execute if data block 0 239 0 Items[{id:'minecraft:oak_planks',Count:4b}]");
                        event("crafter_output",Map.of("success",result));
                        cmd.applyAsInt("fill 0 238 0 0 242 0 minecraft:air");
                        cmd.applyAsInt("forceload remove 0 0");
                        return;
                    }
                    // Give the companion safe spawn space even on treetops and over water.
                    cmd.applyAsInt("fill -6 220 -6 6 220 6 minecraft:stone");
                    cmd.applyAsInt("tp @p 0 221 0");
                    cmd.applyAsInt("gamemode survival @p");
                    cmd.applyAsInt("effect give @p resistance 250 5 true");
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
java=out/'QaLifecycleAgent.java'
java.write_text(src,encoding='utf8')
jdk=Path(os.environ['JAVA_HOME'])/'bin'
subprocess.run([jdk/'javac.exe','--release','17','-encoding','UTF-8','-d',out,java],check=True)
subprocess.run([jdk/'jar.exe','--create','--file',work/'biome-probe.jar','--manifest',work/'MANIFEST.MF','-C',out,'QaLifecycleAgent.class'],check=True)

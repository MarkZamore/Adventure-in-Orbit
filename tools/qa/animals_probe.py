"""Offline Forge QA. Use a fresh disposable OrbitQa world, never a personal game."""
from pathlib import Path
import subprocess,sys,os
work=Path(sys.argv[1]).resolve()
if not work.is_relative_to(Path('artifacts/agent-runs').resolve()):
    raise ValueError('Only for a disposable QA fixture')
base=Path(__file__).with_name('biome_probe.py').read_text('utf8')
src=Path('tools/ForgeRuntimeQa/QaLifecycleAgent.java').read_text('utf8')
src=src.replace('optionsType.getDeclaredMethod("m_247394_").invoke(null)', 'optionsType.getConstructor(long.class,boolean.class,boolean.class).newInstance(-1693753585317500188L,true,false)')
guards=base[base.index('        if(player!=null && "net.minecraft.client.gui.screens.PauseScreen'):base.index('        if(priorPlayer!=null')]+base[base.index('        if (screen!=null && screen.getClass().getName().equals("com.aurafarm'):base.index('        if(nextProbe==1')]
src=src.replace('private int menuSamples;', '''private int menuSamples;
    private int sample, warmup;
    private String last="";
    private final List<Object> channels=new ArrayList<>();
    private void party(Object server,String action)throws Exception {
        var cl=server.getClass().getClassLoader();
        var srv=Class.forName("net.minecraft.server.MinecraftServer",true,cl);
        var level=Class.forName("net.minecraft.server.level.ServerLevel",true,cl);
        var world=srv.getMethod("m_129783_").invoke(server);
        var list=srv.getMethod("m_6846_").invoke(server);
        var pl=Class.forName("net.minecraft.server.players.PlayerList",true,cl);
        var players=(List<?>)pl.getMethod("m_11314_").invoke(list);
        var pc=Class.forName("net.minecraft.world.entity.player.Player",true,cl);
        var sp=Class.forName("net.minecraft.server.level.ServerPlayer",true,cl);
        var rating=Class.forName("com.aurafarm.mod.looks.Rating",true,cl);
        var aura=Class.forName("com.aurafarm.mod.core.Aura",true,cl);
        Object host=players.get(0);

            Object commands=method(server.getClass(),"m_129892_").invoke(server);
            Object base=method(server.getClass(),"m_129893_").invoke(server);
            var run=commands.getClass().getMethod("m_230957_",base.getClass(),String.class);
        if(action.equals("spawn")){
            for(String cmd:List.of("gamemode creative @p","gamerule mobGriefing false","time set day","gamerule doMobSpawning false","gamerule keepInventory true","gamerule doDaylightCycle false","fill -9 219 -9 9 219 9 stone","tp @p 0 220 0 0 0"))
                run.invoke(commands,base,cmd);
            var gp=Class.forName("com.mojang.authlib.GameProfile",true,cl);
            var con=Class.forName("net.minecraft.network.Connection",true,cl);
            var flow=Class.forName("net.minecraft.network.protocol.PacketFlow",true,cl);
            var handler=Class.forName("io.netty.channel.ChannelHandler",true,cl);
            var ec=Class.forName("io.netty.channel.embedded.EmbeddedChannel",true,cl);
            for(int i=players.size();i<3;i++){
                String name="OrbitBot"+i;
                var profile=gp.getConstructor(UUID.class,String.class).newInstance(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)),name);
                Object bot=sp.getConstructor(srv,level,gp).newInstance(server,world,profile);
                var conn=con.getConstructor(flow).newInstance(flow.getField("SERVERBOUND").get(null));
                // Bots have no receiving client. Complete writes without enqueuing chunks or
                // letting parallel mod sends corrupt the embedded outbound buffer.
                var outbound=Class.forName("io.netty.channel.ChannelOutboundHandler",true,cl);
                var promise=Class.forName("io.netty.channel.ChannelPromise",true,cl);
                var sink=java.lang.reflect.Proxy.newProxyInstance(cl,new Class<?>[]{outbound},(self,m,args)->{
                    if(m.getName().equals("hashCode"))return System.identityHashCode(self);
                    if(m.getName().equals("equals"))return self==args[0];
                    if(m.getName().equals("toString"))return "QA packet sink";
                    if(args!=null && args.length>0 && promise.isInstance(args[args.length-1]))
                        promise.getMethod("trySuccess").invoke(args[args.length-1]);
                    return null;
                });
                var handlers=Array.newInstance(handler,2);
                Array.set(handlers,1,sink);
                Array.set(handlers,0,conn);
                Object channel=ec.getConstructor(handlers.getClass()).newInstance(handlers);
                channels.add(channel);
                pl.getMethod("m_11261_",con,sp).invoke(list,conn,bot);
                run.invoke(commands,base,"tp "+name+" "+(i==1?-6:6)+" 220 4 180 0");
                var pick=rating.getDeclaredMethod("pick",sp,int.class,int.class,int.class);
                pick.setAccessible(true);
                pick.invoke(null,bot,0,i,i);
                event("joined_bot",Map.of("name",name,"count",players.size()));
            }
        }else if(action.equals("set")){
            for(int i=0;i<players.size();i++)aura.getMethod("set",sp,long.class).invoke(null,players.get(i),100L+i*50);
        }else if(action.equals("clear")){
            for(int i=players.size()-1;i>0;i--)pl.getMethod("m_11286_",sp).invoke(list,players.get(i));
            for(var ch:channels)ch.getClass().getMethod("finishAndReleaseAll").invoke(ch);
            channels.clear();
        }else if(action.equals("helm")){
            var pos=Class.forName("net.minecraft.core.BlockPos",true,cl);
            var point=pos.getConstructor(int.class,int.class,int.class).newInstance(6,222,-4);
            var helm=level.getMethod("m_7702_",pos).invoke(world,point);
            if(helm==null || !helm.getClass().getName().equals("org.valkyrienskies.eureka.blockentity.ShipHelmBlockEntity"))
                throw new IllegalStateException("Test helm not present");
            helm.getClass().getMethod("assemble",pc).invoke(helm,host);
        }else if(action.equals("sail") || action.equals("shipinfo")){
            String root="org.valkyrienskies.";
            var utils=Class.forName(root+"mod.common.VSGameUtilsKt",true,cl);
            var sw=Class.forName(root+"core.internal.world.VsiServerShipWorld",true,cl);
            var api=Class.forName(root+"core.api.ships.Ship",true,cl);
            var vessel=Class.forName(root+"core.api.ships.ServerShip",true,cl);
            var transform=Class.forName(root+"core.api.ships.properties.ShipTransform",true,cl);
            var vector=Class.forName("org.joml.Vector3dc",true,cl);
            var fleet=utils.getMethod("getShipObjectWorld",level).invoke(null,world);
            boolean sail=action.equals("sail");
            var ships=(Collection<?>)sw.getMethod(sail?"getLoadedShips":"getAllShips").invoke(fleet);
            if(sail && ships.size()!=1)throw new IllegalStateException("Expected one loaded Eureka ship");
            if(ships.isEmpty())event("shipinfo",Map.of("count",0));
            for(Object ship:ships){
                var id=api.getMethod("getId").invoke(ship);
                var dimension=api.getMethod("getChunkClaimDimension").invoke(ship);
                var pose=api.getMethod("getTransform").invoke(ship);
                if(sail){
                    if(Files.exists(evidence.resolve("pilot.flag"))){
                        var bounds=api.getMethod("getShipAABB").invoke(ship);
                        var pos=Class.forName("net.minecraft.core.BlockPos",true,cl);
                        var seat=Class.forName("org.valkyrienskies.eureka.blockentity.ShipHelmBlockEntity",true,cl);
                        var b=bounds.getClass();
                        boolean boarded=false;
                        for(int x=(int)b.getMethod("minX").invoke(bounds);x<=(int)b.getMethod("maxX").invoke(bounds);x++)
                        for(int y=(int)b.getMethod("minY").invoke(bounds);y<=(int)b.getMethod("maxY").invoke(bounds);y++)
                        for(int z=(int)b.getMethod("minZ").invoke(bounds);z<=(int)b.getMethod("maxZ").invoke(bounds);z++){
                            var block=pos.getConstructor(int.class,int.class,int.class).newInstance(x,y,z);
                            var h=level.getMethod("m_7702_",pos).invoke(world,block);
                            if(seat.isInstance(h))boarded=(boolean)seat.getMethod("sit",pc,boolean.class).invoke(h,host,true);
                        }
                        event("boarded",Map.of("pilot",boarded,"bounds",bounds.toString()));
                        if(!boarded)throw new IllegalStateException("Cannot sit");
                    }
                    var overworld=utils.getMethod("getDimensionId",Class.forName("net.minecraft.world.level.Level",true,cl)).invoke(null,world);
                    if(!overworld.equals(dimension))throw new IllegalStateException("Launch must start in the overworld");
                    var xyz=Class.forName("org.joml.Vector3d",true,cl).getConstructor(double.class,double.class,double.class);
                    var rotation=Class.forName("org.joml.Quaterniondc",true,cl);
                    var data=Class.forName(root+"core.internal.ShipTeleportData",true,cl);
                    // Launch 5 m short of the plane. A small upward impulse offsets gravity during the approach.
                    var launch=Class.forName(root+"core.impl.game.ShipTeleportDataImpl",true,cl)
                        .getConstructor(vector,rotation,vector,vector,String.class,Double.class,vector)
                        .newInstance(xyz.newInstance(0.5,225.5,1.5),transform.getMethod("getShipToWorldRotation").invoke(pose),
                                     xyz.newInstance(0.0,2.5,10.0),xyz.newInstance(0.0,0.0,0.0),overworld,null,null);
                    vessel.getMethod("setStatic",boolean.class).invoke(ship,false);
                    sw.getMethod("teleportShip",vessel,data).invoke(fleet,ship,launch);
                    event("sail",Map.of("id",id,"dimension",overworld,"startZ",1.5,"planeZ",6.5,"speedZ",10.0));
                    return;
                }
                var point=transform.getMethod("getPositionInWorld").invoke(pose);
                event("shipinfo",Map.of("id",id,"dimension",dimension,"x",vector.getMethod("x").invoke(point),
                        "y",vector.getMethod("y").invoke(point),"z",vector.getMethod("z").invoke(point)));
            }
            return;
        }else if(action.startsWith("cmd")){
            for(String cmd:Files.readAllLines(evidence.resolve(action+".txt")))if(!cmd.isBlank())run.invoke(commands,base,cmd);
        }
        for(int i=0;i<players.size();i++){
            var who=players.get(i);
            var stats=new LinkedHashMap<String,Object>();
            stats.put("entity",pc.getMethod("m_19879_").invoke(who));stats.put("index",i);stats.put("action",action);
            stats.put("id",pc.getMethod("m_20148_").invoke(who).toString());
            for(String k:List.of("chosen","genes","tone","hair"))
                stats.put(k,String.valueOf(rating.getMethod(k,pc).invoke(null,who)));
            stats.put("aura",aura.getMethod("get",pc).invoke(null,who));
            event("stats",stats);
        }
    }
''')
src=src.replace('event("client_state", state);','event("client_state", state);'+guards+'''
        if(freshWorld!=null && screen==null && overlay==null && player!=null && level!=null && server!=null && !Boolean.TRUE.equals(state.get("serverPublished"))){
            var cl=mc.getClassLoader();
            if(warmup++<12)return false; var request=evidence.resolve("step.txt");
            var line=Files.exists(request)?Files.readString(request).trim():"";
            if(!line.equals(last) && line.matches("[a-zA-Z0-9_-]+")){
                var options=mc.getField("f_91066_").get(client);
                var cam=Class.forName("net.minecraft.client.CameraType",true,cl);
                if(line.contains("cmd"))options.getClass().getMethod("m_92157_",cam).invoke(options,cam.getEnumConstants()[line.endsWith("front")?2:line.endsWith("back")?1:0]);
                last=line;
                sample=0;
                ((Executor)server).execute(()->{
                    try{party(server,line.substring(line.indexOf('_')+1));}
                    catch(Throwable t){t.printStackTrace();try{event("problem",Map.of("error",String.valueOf(t.getCause())));}catch(Exception ignored){}}
                });
            }
            if(!last.isEmpty() && sample++<40){
                if(last.endsWith("_sail"))((Executor)server).execute(()->{
                    try{party(server,"shipinfo");}catch(Exception ex){ex.printStackTrace();}
                });
                var opts=mc.getField("f_91066_").get(client);
                if(last.contains("walk") || last.contains("retreat")){
                    var key=opts.getClass().getField(last.contains("walk")?"f_92085_":"f_92087_").get(opts);
                    key.getClass().getMethod("m_7249_",boolean.class).invoke(key,sample<=4);
                }
                var dim=method(level.getClass(),"m_46472_").invoke(level);
                var sk=Class.forName("com.aurafarm.mod.skin.client.SkinClient",true,cl);
                var ac=Class.forName("net.minecraft.client.player.AbstractClientPlayer",true,cl);
                var skins=new ArrayList<String>();
                for(var who:(List<?>)method(level.getClass(),"m_6907_").invoke(level))
                    skins.add(String.valueOf(sk.getMethod("texture",ac).invoke(null,who)));
                var target=mc.getMethod("m_91385_");
                var take=Class.forName("net.minecraft.client.Screenshot",true,cl).getMethod("m_92279_",target.getReturnType());
                String file=last+"-"+sample+".png";
                try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                    img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve(file));
                }
                event("shot",Map.of("file",file,"skins",skins.toString(),"player",player.toString(),"dimension",dim.toString()));
            }
            return false;
        }
''')
src=src.replace("Thread.sleep(3000);","Thread.sleep(300);")
out=work/'probe'
out.mkdir(exist_ok=True)
java=out/'QaLifecycleAgent.java'
java.write_text(src,'utf8')
jdk=Path(os.environ['JAVA_HOME'])/'bin'
mf=work/'MANIFEST.MF'
mf.write_text('Manifest-Version: 1.0\nPremain-Class: QaLifecycleAgent\n\n')
subprocess.run([jdk/'javac.exe','--release','17','-encoding','UTF-8','-d',out,java],check=True)
subprocess.run([jdk/'jar.exe','--create','--file',work/'animals.jar','--manifest',mf,'-C',out,'QaLifecycleAgent.class'],check=True)

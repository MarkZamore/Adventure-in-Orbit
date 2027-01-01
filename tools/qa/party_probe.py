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
    private int sample;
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
        var ab=Class.forName("galaxia.ability.Ability",true,cl);
        var mgr=Class.forName("galaxia.ability.AbilityManager",true,cl);
        Object host=players.get(0);
        if(action.equals("spawn")){
            Object commands=method(server.getClass(),"m_129892_").invoke(server);
            Object base=method(server.getClass(),"m_129893_").invoke(server);
            var run=commands.getClass().getMethod("m_230957_",base.getClass(),String.class);
            for(String cmd:List.of("gamemode creative @p","gamerule mobGriefing false","time set day","fill -9 219 -9 9 219 9 stone","tp @p 0 220 0 0 0"))
                run.invoke(commands,base,cmd);
            var gp=Class.forName("com.mojang.authlib.GameProfile",true,cl);
            var con=Class.forName("net.minecraft.network.Connection",true,cl);
            var flow=Class.forName("net.minecraft.network.protocol.PacketFlow",true,cl);
            var handler=Class.forName("io.netty.channel.ChannelHandler",true,cl);
            var ec=Class.forName("io.netty.channel.embedded.EmbeddedChannel",true,cl);
            for(int i=players.size();i<4;i++){
                String name="OrbitBot"+i;
                var profile=gp.getConstructor(UUID.class,String.class).newInstance(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)),name);
                Object bot=sp.getConstructor(srv,level,gp).newInstance(server,world,profile);
                var conn=con.getConstructor(flow).newInstance(flow.getField("SERVERBOUND").get(null));
                var handlers=Array.newInstance(handler,1);
                Array.set(handlers,0,conn);
                Object channel=ec.getConstructor(handlers.getClass()).newInstance(handlers);
                channels.add(channel);
                pl.getMethod("m_11261_",con,sp).invoke(list,conn,bot);
                run.invoke(commands,base,"tp "+name+" "+((i-2)*2)+" 220 4 180 0");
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
        }else if(!action.equals("read")){
            var pair=action.split("-");
            var actor=players.get(pair.length==2?Integer.parseInt(pair[1]):0);
            mgr.getMethod("cancel",sp).invoke(null,actor);
            if(!pair[0].equals("stop")){
                mgr.getMethod("resetCooldowns",sp).invoke(null,actor);
                var ok=mgr.getMethod("castFromCommand",sp,ab).invoke(null,actor,ab.getField(pair[0]).get(null));
                event("cast",Map.of("mode",action,"ok",ok));
            }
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
        if(freshWorld!=null && player!=null && level!=null && server!=null && !Boolean.TRUE.equals(state.get("serverPublished"))){
            var cl=mc.getClassLoader();
            var request=evidence.resolve("step.txt");
            var line=Files.exists(request)?Files.readString(request).trim():"";
            if(!line.equals(last) && line.matches("[a-zA-Z0-9_-]+")){
                last=line;
                sample=0;
                ((Executor)server).execute(()->{
                    try{party(server,line.substring(line.indexOf('_')+1));}
                    catch(Throwable t){t.printStackTrace();try{event("problem",Map.of("error",String.valueOf(t.getCause())));}catch(Exception ignored){}}
                });
            }
            if(!last.isEmpty() && sample++<30){
                var cm=Class.forName("galaxia.client.cinematic.CinematicManager",true,cl);
                var now=cm.getMethod("current").invoke(null);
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
                event("shot",Map.of("file",file,"actor",now==null?-1:now.getClass().getMethod("casterId").invoke(now),"scene",String.valueOf(className(now)),"skins",skins.toString()));
            }
            return false;
        }
''')
src=src.replace("Thread.sleep(3000);","Thread.sleep(650);")
out=work/'probe'
out.mkdir(exist_ok=True)
java=out/'QaLifecycleAgent.java'
java.write_text(src,'utf8')
jdk=Path(os.environ['JAVA_HOME'])/'bin'
mf=work/'MANIFEST.MF'
mf.write_text('Manifest-Version: 1.0\nPremain-Class: QaLifecycleAgent\n\n')
subprocess.run([jdk/'javac.exe','--release','17','-encoding','UTF-8','-d',out,java],check=True)
subprocess.run([jdk/'jar.exe','--create','--file',work/'party.jar','--manifest',mf,'-C',out,'QaLifecycleAgent.class'],check=True)

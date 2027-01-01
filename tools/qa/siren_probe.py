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
    private int tries;
    private boolean setup,shown;
    private void test(Object server)throws Exception {
        var cl=server.getClass().getClassLoader();
        var srv=Class.forName("net.minecraft.server.MinecraftServer",true,cl);
        var level=Class.forName("net.minecraft.server.level.ServerLevel",true,cl);
        var world=srv.getMethod("m_129783_").invoke(server);
        var list=srv.getMethod("m_6846_").invoke(server);
        var pl=Class.forName("net.minecraft.server.players.PlayerList",true,cl);
        var players=(List<?>)pl.getMethod("m_11314_").invoke(list);
        var pc=Class.forName("net.minecraft.world.entity.player.Player",true,cl);

        Object host=players.get(0);
        if(!setup){
            setup=true;
            Object commands=method(server.getClass(),"m_129892_").invoke(server);
            Object base=method(server.getClass(),"m_129893_").invoke(server);
            var run=commands.getClass().getMethod("m_230957_",base.getClass(),String.class);

            for(String cmd:List.of("difficulty normal","time set midnight","gamerule doDaylightCycle false","tp @p 0 55 0","effect give @p minecraft:resistance infinite 4 true","effect give @p minecraft:night_vision infinite","fill -40 34 -40 40 34 40 stone","fill -40 51 -40 40 51 40 stone","fill -40 35 -40 40 38 40 air","fill -40 39 -40 40 42 40 air","fill -40 43 -40 40 46 40 air","fill -40 47 -40 40 50 40 air","tp @p 0 35 0 0 0","gamemode survival @p","item replace entity @p weapon.mainhand with upgrader:upgrader"))run.invoke(commands,base,cmd);
            Object held=pc.getMethod("m_21205_").invoke(host);
            var item=held.getClass().getMethod("m_41720_").invoke(held);
            var hand=Class.forName("net.minecraft.world.InteractionHand",true,cl);
            item.getClass().getMethod("m_7203_",Class.forName("net.minecraft.world.level.Level",true,cl),pc,hand).invoke(item,world,host,hand.getField("MAIN_HAND").get(null));
            var bus=Class.forName("net.minecraftforge.common.MinecraftForge",true,cl).getField("EVENT_BUS").get(null);
            var pr=Class.forName("net.minecraftforge.eventbus.api.EventPriority",true,cl);
            var ec=Class.forName("net.minecraftforge.event.entity.EntityEvent$EntityConstructing",true,cl);
            var get=ec.getMethod("getEntity");
            java.util.function.Consumer<Object> cb=e->{try{if(get.invoke(e).getClass().getName().endsWith(".SirenHeadEntity"))tries++;}catch(Exception ex){throw new RuntimeException(ex);}};
            Class.forName("net.minecraftforge.eventbus.api.IEventBus",true,cl).getMethod("addListener",pr,boolean.class,Class.class,java.util.function.Consumer.class).invoke(bus,pr.getField("NORMAL").get(null),false,ec,cb);
        }
        var tf=Class.forName("net.sph.sirenhead.SirenHeadMod",true,cl).getDeclaredField("TIMERS");
        tf.setAccessible(true);
        var timer=((Map<?,?>)tf.get(null)).get("minecraft:overworld");
        if(timer==null)return;
        var tc=timer.getClass();
        boolean valid=tc.getField("currentVictim").get(timer)==host;
        if(valid && !(boolean)tc.getMethod("isSpawnTimerReached").invoke(timer))
            tc.getField("currentSpawn").setInt(timer,tc.getField("targetSpawn").getInt(timer));
        var distance=Class.forName("net.sph.sirenhead.config.ServerConfig",true,cl).getField("SPAWN_DISTANCE").get(null);
        if(Files.exists(evidence.resolve("legacy.flag")) && distance.getClass().getMethod("get").invoke(distance).equals(24)){
            var helper=Class.forName("net.sph.sirenhead.util.Utils",true,cl).getDeclaredMethod("orbit$spawnDistance",int.class);
            helper.setAccessible(true);
            event("legacy",Map.of("default",24,"old",helper.invoke(null,128),"custom",helper.invoke(null,33)));
            distance.getClass().getMethod("set",Object.class).invoke(distance,128);
        }
        if(Files.exists(evidence.resolve("compare.flag")) && distance.getClass().getMethod("get").invoke(distance).equals(128))
            distance.getClass().getMethod("set",Object.class).invoke(distance,24);
        event("timer",Map.of("target",valid,"attempts",tries,"distance",distance.getClass().getMethod("get").invoke(distance),"player",host.toString()));
        for(Object e:(Iterable<?>)level.getMethod("m_8583_").invoke(world))
            if(e.getClass().getName().endsWith(".SirenHeadEntity"))
                event("spawn",Map.of("entity",e.toString(),"range",pc.getMethod("m_20270_",Class.forName("net.minecraft.world.entity.Entity",true,cl)).invoke(host,e)));
    }''')
src=src.replace('event("client_state", state);','event("client_state", state);'+guards+'''
        if(freshWorld!=null && player!=null && level!=null && server!=null && overlay==null && !Boolean.TRUE.equals(state.get("serverPublished"))){
            var cl=mc.getClassLoader();
            if(screen!=null && className(screen).contains("upgrader")){
                if(shown)player.getClass().getMethod("m_6915_").invoke(player);
                else{
                    shown=true;
                    var target=mc.getMethod("m_91385_");
                    var take=Class.forName("net.minecraft.client.Screenshot",true,cl).getMethod("m_92279_",target.getReturnType());
                    String file="upgrader.png";
                    try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                        img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve(file));
                    }
                    event("upgrader",Map.of("screen",className(screen)));
                }
            }
            if(screen==null || shown)((Executor)server).execute(()->{
                try{test(server);}catch(Throwable t){t.printStackTrace();try{event("problem",Map.of("error",t.toString()));}catch(Exception ignored){}}
            });
            return false;
        }
''')
src=src.replace("Thread.sleep(3000);","Thread.sleep(1250);")
out=work/'probe'
out.mkdir(exist_ok=True)
java=out/'QaLifecycleAgent.java'
java.write_text(src,'utf8')
jdk=Path(os.environ['JAVA_HOME'])/'bin'
mf=work/'MANIFEST.MF'
mf.write_text('Manifest-Version: 1.0\nPremain-Class: QaLifecycleAgent\n\n')
subprocess.run([jdk/'javac.exe','--release','17','-encoding','UTF-8','-d',out,java],check=True)
subprocess.run([jdk/'jar.exe','--create','--file',work/'siren.jar','--manifest',mf,'-C',out,'QaLifecycleAgent.class'],check=True)

"""Produce a separate opt-in client graphics probe for a fresh integrated QA world.
Run from the LANMinecraft root. Never load this agent in a personal profile.
"""
import argparse,subprocess,os
from pathlib import Path
parser=argparse.ArgumentParser()
parser.add_argument("work",type=Path)
parser.add_argument("test",choices=["fx","wand","preview","gear"])
args=parser.parse_args()
d=args.work.resolve()
if not d.is_relative_to(Path("artifacts/agent-runs").resolve()):
    raise ValueError("Use an isolated QA run directory")
d.mkdir(parents=True,exist_ok=True)
p=Path(__file__).resolve().parents[2]
a=Path('tools/ForgeRuntimeQa/QaLifecycleAgent.java').read_text('utf8')
base=(p/'tools/qa/biome_probe.py').read_text('utf8')
a=a.replace('optionsType.getDeclaredMethod("m_247394_").invoke(null)', 'optionsType.getConstructor(long.class,boolean.class,boolean.class).newInstance(-1693753585317500188L,true,false)')
guards=base[base.index('        if(player!=null && "net.minecraft.client.gui.screens.PauseScreen'):base.index('        if(priorPlayer!=null')]+base[base.index('        if (screen!=null && screen.getClass().getName().equals("com.aurafarm'):base.index('        if(nextProbe==1')]
a=a.replace('private int menuSamples;', 'private int menuSamples;private int frame;')
a=a.replace('event("client_state", state);','event("client_state", state);'+guards+"""
        if(freshWorld!=null && player!=null && level!=null && server!=null && screen==null && overlay==null && !Boolean.TRUE.equals(state.get("serverPublished"))){
            if(frame++==0){
                ((Executor)server).execute(()->{
                    try{
                        Object commands=method(server.getClass(),"m_129892_").invoke(server);
                        Object base=method(server.getClass(),"m_129893_").invoke(server);
                        var run=commands.getClass().getMethod("m_230957_",base.getClass(),String.class);
                        for(String s:List.of("gamemode creative @p","tp @p 0 160 0 0 30","item replace entity @p weapon.mainhand with tss:stellar_remote")){
                            event("setup",Map.of("cmd",s,"result",run.invoke(commands,base,s)));
                        }
                    }catch(Exception ex){ex.printStackTrace();}
                });
                var cl=mc.getClassLoader();
__TEST__
            }
            return false;
        }
""")

if args.test in ("preview","gear"):
    if args.test=="gear":
        import json
        commands=['gamemode survival @p','time set day','fill -6 219 -6 6 219 6 stone',
                  'tp @p 0 220 0 0 18','item replace entity @p armor.head with minecraft:iron_helmet']
        for x,biome in enumerate(('plains','desert','taiga','snow','plains'),-2):
            age=0 if x==2 else -24000
            commands.append('summon villager %d 220 2.6 {Age:%d,NoAI:1b,Silent:1b,Rotation:[180f,0f],'
                            'VillagerData:{level:1,profession:"minecraft:none",type:"minecraft:%s"}}'%(x,age,biome))
        setup='"gamemode creative @p","tp @p 0 160 0 0 30","item replace entity @p weapon.mainhand with tss:stellar_remote"'
        assert setup in a
        a=a.replace(setup,json.dumps(commands)[1:-1])
    else:
        a=a.replace('gamemode creative @p','gamemode survival @p').replace('tp @p 0 160 0 0 30','time set day').replace('weapon.mainhand with tss:stellar_remote','armor.head with minecraft:air')
    a=a.replace('event("client_state", state);', """event("client_state", state);
        if(freshWorld!=null && screen!=null && screen.getClass().getName().endsWith(".AccessibilityOnboardingScreen") && overlay==null){
            event("unexpected_onboarding",Map.of("screen",screen.getClass().getName()));
            screen.getClass().getMethod("m_7379_").invoke(screen);
            return false;
        }""")
    test="""                for(int ms:new int[]{3500,5500,6900,7600,8900,9900,11000,11900,13200,14300,15500,16500,17400})
                    CompletableFuture.delayedExecutor(ms+6000,TimeUnit.MILLISECONDS,(Executor)client).execute(()->{
                        try{
                            var view=Class.forName("net.minecraft.client.gui.screens.Screen",true,cl);
                            var change=mc.getMethod("m_91152_",view);
                            if(ms==5500 || ms==9900 || ms==14300){
                                var type=Class.forName("net.minecraft.client.gui.screens.inventory.InventoryScreen",true,cl);
                                change.invoke(client,type.getConstructor(Class.forName("net.minecraft.world.entity.player.Player",true,cl)).newInstance(player));
                            }else if(ms==7600 || ms==11900 || ms==16500){
                                change.invoke(client,(Object)null);
                                var opt=mc.getField("f_91066_").get(client);
                                var camera=Class.forName("net.minecraft.client.CameraType",true,cl);
                                opt.getClass().getMethod("m_92157_",camera).invoke(opt,camera.getField(ms==7600?"THIRD_PERSON_FRONT":"FIRST_PERSON").get(null));
                                if(ms==11900)((Executor)server).execute(()->{
                                    try{
                                        Object commands=method(server.getClass(),"m_129892_").invoke(server);
                                        Object base=method(server.getClass(),"m_129893_").invoke(server);
                                        commands.getClass().getMethod("m_230957_",base.getClass(),String.class).invoke(commands,base,"item replace entity @p armor.head with aurafarm:paper_bag");
                                    }catch(Exception ex){ex.printStackTrace();}
                                });
                            }else{
                                var target=mc.getMethod("m_91385_");
                                var take=Class.forName("net.minecraft.client.Screenshot",true,cl).getMethod("m_92279_",target.getReturnType());
                                try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                                    img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve("inventory-"+ms+".png"));
                                }
                            }
                            event("inventory",Map.of("ms",ms));
                        }catch(Exception ex){ex.printStackTrace();}
                    });
"""
    if args.test=="gear":
        test=test.replace("aurafarm:paper_bag","minecraft:diamond_helmet")
elif args.test=="wand":
    a=a.replace('tss:stellar_remote','godwand:god_wand')
    test="""                String[] modes={"spatial","singularity","drill","nova","cannon","atomic","fuga","gate","purple","dominion","sword","ice","crimson","enuma","ki","void"};
                for(int i=0;i<modes.length;i++)for(int delay:new int[]{0,250,1300,3100,4300}){
                    String mode=modes[i];
                    int ms=5000+i*4800+delay;
                    CompletableFuture.delayedExecutor(ms,TimeUnit.MILLISECONDS,(Executor)client).execute(()->{
                        try{
                            if(delay==0){
                                var pos=player.getClass().getMethod("m_20182_").invoke(player);
                                var vc=pos.getClass();
                                double x=vc.getField("f_82479_").getDouble(pos),y=vc.getField("f_82480_").getDouble(pos),z=vc.getField("f_82481_").getDouble(pos);
                                var vec=vc.getConstructor(double.class,double.class,double.class);
                                var aim=vec.newInstance(0d,0d,1d);
                                var center=vec.newInstance(x,y+1,z+6);
                                int id=(int)player.getClass().getMethod("m_19879_").invoke(player);
                                long t=(long)level.getClass().getMethod("m_46467_").invoke(level);
                                player.getClass().getMethod("m_146926_",float.class).invoke(player,0f);
                                player.getClass().getMethod("m_146922_",float.class).invoke(player,-7f);
                                switch(mode){
                                    case "spatial" -> send(cl,"SpatialAuraRenderer","SpatialAura",id,true,aim);
                                    case "singularity" -> impact(cl,x,y+15,z+80,4);
                                    case "drill" -> {send(cl,"DrillWindRenderer","DrillWind",t,x,y+1,z+6,4f,1f,1f);impact(cl,x,y+1,z+6,2);}
                                    case "nova" -> {send(cl,"SupernovaAccretionRenderer","ImpactFx",x,y+15,z+80,3,100,1f);impact(cl,x,y+15,z+80,3);}
                                    case "cannon" -> send(cl,"CannonPressureRenderer","CannonPressure",center,aim,3);
                                    case "atomic" -> send(cl,"AtomicRenderer","AtomicFx",id,t,x,y,z,0,0L);
                                    case "fuga" -> send(cl,"FugaRenderer","FugaFx",id,t,x,y,z,x,y,z+26,0,t);
                                    case "gate" -> send(cl,"SilentGateRenderer","SilentGate",id,t,t,0,x,y,z,0f,123L,12,80,new int[0],new double[0],-1);
                                    case "purple" -> send(cl,"BlueRedRenderer","BlueRed",7,id,-1,t,x,y+1,z+6,0d,0d,1d,0);
                                    case "dominion" -> {send(cl,"BlockDominionRenderer","BlockDominionState",id,1,1,65,1,0f,0f,1f,0f,0f,1f,new int[]{1,1,1},0,x,y,z+4,1);impact(cl,x,y,z+6,6);}
                                    case "sword" -> send(cl,"SwordRainRenderer","SwordRain",id,t,t,0,x,y,z,0f,1L,500,20d,x,y,z+10,-1,new int[0],new double[0]);
                                    case "ice" -> send(cl,"IceDomainCinematic","IceDomain",0,id,t,x,y,z,new int[0]);
                                    case "enuma" -> send(cl,"enuma.EaClient","EaFrame",id,t,35,-1,-1,90,4,x,y+1,z,0f,0f,1f);
                                    case "crimson","ki" -> {
                                        var kind=Class.forName("net.godwand.neoforge.crimson.CrimsonNet$Kind",true,cl);
                                        send(cl,"neoforge.client.crimson.CrimsonClient","neoforge.crimson.CrimsonNet$Fx",kind.getField(mode.equals("ki")?"KI_CHARGE":"OPEN").get(null),id,pos,aim,0f,24f,0,0,100);
                                    }
                                    case "void" -> send(cl,"neoforge.client.voidsky.VoidClient","neoforge.voidsky.VoidDomain$Sky",id,pos,aim,0,120);
                                }
                            }else if(delay==4300){
                                for(String n:new String[]{"AtomicRenderer","AtomicCinematic","FugaRenderer","FugaCinematic","IceDomainCinematic","SilentGateRenderer","SilentGateCinematic","SwordRainRenderer","SwordRainCinematic","BlueRedRenderer","PurpleCinematic","BlockDominionRenderer","GodWandPostFxManager","DominionPostFx","SpatialAuraRenderer","DrillWindRenderer","SupernovaAccretionRenderer","AtomicPostFx","CannonPressureRenderer","enuma.EaClient","neoforge.client.crimson.CrimsonClient","neoforge.client.crimson.KiClient","neoforge.client.voidsky.VoidClient"}){
                                    try{var reset=gw(cl,n).getDeclaredMethod("reset");reset.setAccessible(true);reset.invoke(null);}catch(NoSuchMethodException ignored){}
                                }
                            }else{
                                var target=mc.getMethod("m_91385_");
                                var take=Class.forName("net.minecraft.client.Screenshot",true,cl).getMethod("m_92279_",target.getReturnType());
                                try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                                    img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve(mode+"-"+delay+".png"));
                                }
                            }
                            event("wand",Map.of("mode",mode,"delay",delay,"cinema",gw(cl,"api.client.GodWandClientApi").getMethod("isCutsceneActive").invoke(null)));
                        }catch(Throwable e){e.printStackTrace();try{event("wand_error",Map.of("mode",mode,"error",e.toString()));}catch(Exception ignored){}}
                    });
                }
"""
else:
    test="""                for(int ms:new int[]{3000,5500,6800,8200,8900,9400,10300,11900,13500,15400,17900,20800,24000,28000,33500,39000,45000})
                CompletableFuture.delayedExecutor(ms,TimeUnit.MILLISECONDS,(Executor)client).execute(()->{
                    try{
                        String root="cyou.rimuru.rimulib.mc1201.";
                        Class<?> menu=Class.forName(root+"client.magic.WhiteSpace",true,cl);
                        if(ms==3000)menu.getMethod("openMenu",mc).invoke(null,client);
                        if(ms==6800)menu.getMethod("clear").invoke(null);
                        if(ms==8200){
                            Object mode=mc.getField("f_91072_").get(client);
                            Class<?> hand=Class.forName("net.minecraft.world.InteractionHand",true,cl);
                            var use=mode.getClass().getMethod("m_233721_",Class.forName("net.minecraft.world.entity.player.Player",true,cl),hand);
                            event("tss_use",Map.of("result",use.invoke(mode,player,hand.getField("MAIN_HAND").get(null)).toString()));
                        }
                        var film=Class.forName(root+"client.api.FilmApi",true,cl);
                        var target=mc.getMethod("m_91385_");
                        var take=Class.forName("net.minecraft.client.Screenshot",true,cl).getMethod("m_92279_",target.getReturnType());
                        try(var img=(AutoCloseable)take.invoke(null,target.invoke(client))){
                            img.getClass().getMethod("m_85066_",Path.class).invoke(img,evidence.resolve("fx-"+ms+".png"));
                        }
                        event("fx_frame",Map.of("ms",ms,"film",film.getMethod("active").invoke(null),"menu",menu.getMethod("active").invoke(null)));
                    }catch(Exception e){e.printStackTrace();}
                });
"""
a=a.replace('__TEST__',test)
a=a.replace('    private boolean inspect(', """
    static Class<?> gw(ClassLoader cl,String name)throws Exception{
        return Class.forName("net.godwand."+(name.contains(".")?"":"client.")+name,true,cl);
    }
    static void impact(ClassLoader cl,double x,double y,double z,int type)throws Exception{
        gw(cl,"GodWandPostFxManager").getMethod("triggerImpact",double.class,double.class,double.class,int.class,int.class,float.class).invoke(null,x,y,z,type,100,1f);
    }
    static void send(ClassLoader cl,String renderer,String payload,Object...args)throws Exception{
        var packet=gw(cl,payload.contains(".")?payload:"network."+payload+"Payload");
        var ctor=Arrays.stream(packet.getConstructors()).filter(c->c.getParameterCount()==args.length).findFirst().orElseThrow();
        gw(cl,renderer).getMethod(renderer.equals("IceDomainCinematic")?"onPayload":"receive",packet).invoke(null,ctor.newInstance(args));
    }
    private boolean inspect(""")
(d/'QaLifecycleAgent.java').write_text(a,'utf8')
(d/'MANIFEST.MF').write_text('Manifest-Version: 1.0\nPremain-Class: QaLifecycleAgent\n\n')
jdk=Path(os.environ['JAVA_HOME'])/'bin'
subprocess.run([jdk/'javac.exe','--release','17','-encoding','UTF-8','-d',d,d/'QaLifecycleAgent.java'],check=True)
subprocess.run([jdk/'jar.exe','--create','--file',d/(args.test+'.jar'),'--manifest',d/'MANIFEST.MF','-C',d,'QaLifecycleAgent.class'],check=True)

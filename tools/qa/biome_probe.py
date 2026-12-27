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
anchor='event("client_state", state);'
if src.count(anchor)!=1: raise ValueError('Unrecognized instrumentation')
src=src.replace('private int menuSamples;', 'private int menuSamples; private boolean located;')
src=src.replace(anchor,anchor+'''
        if (!located && player != null && server != null && level != null && screen == null) {
            located = true;
            ((Executor) server).execute(() -> {
                try {
                    Object world = method(server.getClass(),"m_129783_").invoke(server);
                    Class<?> pos = Class.forName("net.minecraft.core.BlockPos",false,world.getClass().getClassLoader());
                    Object center = pos.getConstructor(int.class,int.class,int.class).newInstance(0,-16,0);
                    var locate=world.getClass().getMethod("m_215069_",java.util.function.Predicate.class,pos,int.class,int.class,int.class);
                    for(String biome:List.of("minecraft:ice_caves","minecraft:dappled_forest","minecraft:pale_garden","minecraft:sulfur_caves")){
                        java.util.function.Predicate<Object> filter=h->h.toString().contains(biome);
                        Object found=locate.invoke(world,filter,center,2560,64,24);
                        event("biome_probe",Map.of("biome",biome,"result",String.valueOf(found)));
                    }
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

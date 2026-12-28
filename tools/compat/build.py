from pathlib import Path
import argparse, subprocess, os, zipfile
root=Path(__file__).resolve().parents[2]
parser=argparse.ArgumentParser()
parser.add_argument('work',type=Path)
work=parser.parse_args().work
work.mkdir(exist_ok=True,parents=True)
dest=root/'config/lanminecraft'
subprocess.run([Path(os.environ['JAVA_HOME'])/'bin/javac.exe','--release','17','-proc:none','-encoding','UTF-8','-cp',
                dest/'experimental-world-confirmation.jar','-d',work,Path(__file__).with_name('BackportCompat.java')],check=True)
with zipfile.ZipFile(dest/'orbit-compat.jar','w') as z:
    for name,data in [('META-INF/MANIFEST.MF',b'Manifest-Version: 1.0\r\nPremain-Class: orbit.BackportCompat\r\n\r\n'),
                      ('orbit/BackportCompat.class',(work/'orbit/BackportCompat.class').read_bytes())]:
        info=zipfile.ZipInfo(name,(2026,1,1,0,0,0))
        info.create_system=3
        z.writestr(info,data)

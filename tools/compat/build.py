from pathlib import Path
import argparse, subprocess, os, zipfile
import struct, zlib
# Original pixel sprite. A turquoise planet with an amber orbit and a guiding star.
sprite = (
    "................",
    "............s...",
    ".....kkkk..sws..",
    "...kkhhhtkk.s.kk",
    "..khhhhtttbk.kgk",
    "..khwhttbbbkggk.",
    ".khhhttbbbkgyk..",
    ".kttttbbkgyyk...",
    ".kttbbkgyybnkk..",
    "..kbkgyybbnnk...",
    ".kkgyybbnnnnk...",
    "kgyykbnnnnnk....",
    "kgk..kkkkkk.....",
    "kk..............",
    "................",
    "................",
)
colors=dict(k="131531",h="83f9ea",t="1ad5c8",b="2979c9",n="393787",
            g="ff8936",y="ffe270",w="fffef0",s="ffe795")
def icon(size):
    def chunk(name,data):
        return struct.pack(">I",len(data))+name+data+struct.pack(">I",zlib.crc32(name+data))
    palette={k:bytes.fromhex(v+"ff") for k,v in colors.items()}
    palette["."]=bytes(4)
    rows=b"".join(bytes(1)+b"".join(palette[sprite[y*16//size][x*16//size]]
                                  for x in range(size)) for y in range(size))
    return (bytes.fromhex("89504e470d0a1a0a")+chunk(b"IHDR",struct.pack(">IIBBBBB",size,size,8,6,0,0,0))
            +chunk(b"IDAT",zlib.compress(rows,9))+chunk(b"IEND",b""))

root=Path(__file__).resolve().parents[2]
parser=argparse.ArgumentParser()
parser.add_argument('work',type=Path)
work=parser.parse_args().work
work.mkdir(exist_ok=True,parents=True)
dest=root/'config/lanminecraft'
subprocess.run([Path(os.environ['JAVA_HOME'])/'bin/javac.exe','--release','17','-proc:none','-encoding','UTF-8','-cp',
                dest/'experimental-world-confirmation.jar','-d',work,Path(__file__).with_name('BackportCompat.java'),
                Path(__file__).with_name('ShipTransit.java')],check=True)
with zipfile.ZipFile(dest/'orbit-compat.jar','w') as z:
    for name,data in [('META-INF/MANIFEST.MF',b'Manifest-Version: 1.0\r\nPremain-Class: orbit.BackportCompat\r\n\r\n'),
                      ('orbit/BackportCompat.class',(work/'orbit/BackportCompat.class').read_bytes()),
                      ('orbit/ShipTransit.class',(work/'orbit/ShipTransit.class').read_bytes())]+[
                      (f'icons/icon_{n}x{n}.png',icon(n)) for n in (16,32,48,128,256)]:
        info=zipfile.ZipInfo(name,(2026,1,1,0,0,0))
        info.create_system=3
        z.writestr(info,data)

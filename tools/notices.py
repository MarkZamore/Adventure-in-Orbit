"""Collect upstream license files, provenance and the publisher's redistribution record."""
from pathlib import Path
import hashlib, json, zipfile, re, sys, io

root=Path(__file__).resolve().parents[1]
pack=Path(sys.argv[1])
out=Path(sys.argv[2])
rows=json.loads((root/'upstream-lock.json').read_bytes())
entries={'README.md':(root/'DISTRIBUTION.md').read_bytes(),'upstream-lock.json':(root/'upstream-lock.json').read_bytes()}
entries['immersive-portals-neoforge/LICENSE']=(root/'tools/LICENSE.immersive-portals.txt').read_bytes()
entries['eureka/LICENSE']=(root/'tools/LICENSE.eureka.txt').read_bytes()
entries['valkyrien-skies/LICENSE']=(root/'tools/LICENSE.valkyrien-skies.txt').read_bytes()
entries['valkyrien-skies/COPYING']=(root/'tools/COPYING.GPL-3.0.txt').read_bytes()
entries['valkyrien-skies/APACHE-2.0']=entries['eureka/LICENSE']
def collect(z,prefix,depth=0):
    if depth>4:raise ValueError(prefix)
    for info in z.infolist():
        name=info.filename
        if info.is_dir() or '..' in name.split('/') or name.startswith('/'):continue
        if name.lower().endswith('.jar'):
            with zipfile.ZipFile(io.BytesIO(z.read(info))) as child:collect(child,prefix+'/'+Path(name).name,depth+1)
        elif re.match(r'^(licen[cs]e|copying|notice|credits|authors)(\b|[_-])',Path(name).name,re.I):
            entries[prefix+'/'+name]=z.read(info)
for row in rows:
    file=pack/row['path']
    if hashlib.sha256(file.read_bytes()).hexdigest()!=row['upstreamSha256']:raise ValueError(file.name)
    with zipfile.ZipFile(file) as z:collect(z,row['slug'])
with zipfile.ZipFile(pack/'mods/videointro-forge-1.20.1-1.0.1-orbit.jar') as intro:
    collect(intro,'cinematic-intro',0)
entries['video.py']=(root/'tools/intro/video.py').read_bytes()
out.mkdir(exist_ok=True,parents=True)
pending=out/'notices.tmp'
with zipfile.ZipFile(pending,'w') as z:
    for name,data in sorted(entries.items()):
        info=zipfile.ZipInfo(name,(2026,1,1,0,0,0))
        info.create_system=3
        z.writestr(info,data,compress_type=zipfile.ZIP_DEFLATED)
sha=hashlib.sha256(pending.read_bytes()).hexdigest()
pending.replace(out/('mod-licenses-'+sha+'.zip'))
print(len(entries),'notice files',sha)

"""Read-only acceptance of the pinned Adventure in Orbit release and technical world."""
from pathlib import Path
import hashlib, json, gzip, zlib, re, sys, zipfile

root=Path(__file__).resolve().parents[2]
work=Path(sys.argv[1]).resolve()
fixture=work/'fixture'
game=fixture/'Minecraft/Personal/Instances/Adventure in Orbit'
world=game/'saves/OrbitQagen7'
def read(path):
    return json.loads(path.read_bytes())
def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
def check(value,detail):
    if not value:
        raise ValueError(detail)
checks={}
pins=read(root/'upstream-lock.json')
distribution=read(root/'tools/distribution-lock.json')
files={r['path']:r['sha256'] for r in distribution}
check(len(pins)==len({x['path'] for x in pins}),"Duplicate intake")
for row in pins:
    check(row['upstreamSha256']==files[row['path']]==row['sha256'],row['path'])
    check(all(any(r['project']==d['project_id'] for r in pins) for d in row['required']),row['path'])
for path,h in files.items():
    check(sha(work/'source'/path)==h,path)
    if path.startswith(('mods/','resourcepacks/','shaderpacks/')):
        check(sha(game/path)==h,'Installed '+path)
        with zipfile.ZipFile(game/path) as z:
            check(z.testzip() is None,'CRC '+path)
check(len(files)==len(distribution),'Duplicate payload')
reports={}
for label in ['gen7','final']:
    evidence=fixture/'evidence'/label
    log=(evidence/'latest.log').read_text(encoding='utf8',errors='replace')
    rows=[json.loads(line) for line in (evidence/'observations.jsonl').read_text().splitlines()]
    check(any(row.get('playerPresent') and row['levelPresent'] and row['integratedServerPresent'] and row['screenClass']==None for row in rows),label)
    check(read(evidence/'exit.json')['exitCode']==0,'exit')
    check('Mob equipment delegated' in log and '/FATAL]' not in log and 'Parsing error loading recipe' not in log and "Couldn't parse element" not in log and "Couldn't parse data file" not in log,'lifecycle')
    if label=='gen7':
        check('Intro started after loading' in log and 'Intro finished' in log,'intro')
    check(all(Path(k).name in log for k in files if k.startswith('resourcepacks/')),'animation resources')
    check((evidence/'native-mods.tsv').read_bytes()==(fixture/'evidence/gen7/native-mods.tsv').read_bytes(),'actual mods changed')
    keys=(evidence/'bindings.txt').read_text().splitlines()
    for key in (root/'launcher/controls-preset.txt').read_text().splitlines():
        check(key in keys,key)
    probes={r['biome']:r['result'].split('}')[0]+'}' for r in rows if r['kind']=='biome_probe' and r['result']!='null'}
    check('minecraft:ice_caves' in probes and len(probes)==4,probes)
    reports[label]=dict(status='PASS',joined=True,exitCode=0,biomes=probes,
                        logSHA256=sha(evidence/'latest.log'),errors=sum('/ERROR]' in line for line in log.splitlines()))
check(read(fixture/'evidence/final/launch-evidence.json')['world']=='OrbitQagen7','world')
check((world/'level.dat').is_file() and list((world/'playerdata').glob('*.dat')),'player')
check(b'minecraft:ice_caves' in gzip.decompress((world/'level.dat').read_bytes()),'climate')
palette=[b'minecraft:ice_caves',b'minecraft:icicle',b'minecraft:brittle_ice',b'minecraft:dappled_forest',b'minecraft:poplar_log']
counts={s.decode():0 for s in palette}
for region in (world/'region').glob('*.mca'):
    data=region.read_bytes()
    for slot in range(0,4096,4):
        off=int.from_bytes(data[slot:slot+3])*4096
        if off and data[off+4]==2:
            chunk=zlib.decompress(data[off+5:off+4+int.from_bytes(data[off:off+4])])
            for s in palette:
                counts[s.decode()]+=int(s in chunk)
check(all(counts.values()),counts)
result=dict(version='1.20.1',forge='47.4.29',java='17.0.20.1',payload=len(files),
    loaded=len(read(root/'library/loaded-mods.json')['mods']),distributionSHA256=sha(root/'tools/distribution-lock.json'),
    levelBeforeReentry=(work/'level-hash.txt').read_text().strip().lower(),levelAfterReentry=sha(world/'level.dat'),
    lifecycle=reports,chunksWithIdentifier=counts,skinAndSteamGuest='NOT RUN',steamApiInit='FAIL: Steam client unavailable',
    visualReview='NOT RUN',gameplayChecks='Biome search and region data. No manual combat, harvest or flight test.')
print(json.dumps(result,indent=2))

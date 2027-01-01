"""Check a fresh single-hull ForgeRuntimeQa run after clean shutdown."""
import hashlib
import json
from pathlib import Path
import sys
import zlib

work, label = Path(sys.argv[1]), sys.argv[2]
if not label.isalnum():
    raise ValueError(label)
evidence = work/'fixture/evidence'/label
game = work/'fixture/Minecraft/Personal/Instances/Adventure in Orbit'
world = game/'saves'/('OrbitQa'+label)
log = (evidence/'latest.log').read_text('utf8', errors='replace')
rows = [json.loads(s) for s in (evidence/'observations.jsonl').read_text('utf8').splitlines()]

def check(test, reason):
    if not test:
        raise ValueError(reason)

def blocks(directory):
    # The disposable world has only one ship and no other structures in shipyard chunks.
    found = {'planks': 0, 'helm': 0, 'helmEntity': 0}
    for f in directory.glob('r.*.*.mca'):
        if max(abs(int(v)) for v in f.name.split('.')[1:3]) < 100:
            continue
        data = f.read_bytes()
        for i in range(0,4096,4):
            a = int.from_bytes(data[i:i+3],'big')*4096
            if not a:
                continue
            check(data[a+4] == 2, 'unexpected region encoding')
            chunk = zlib.decompress(data[a+5:a+4+int.from_bytes(data[a:a+4],'big')])
            for k, name in [('planks',b'minecraft:oak_planks'),('helm',b'vs_eureka:oak_ship_helm'),('helmEntity',b'vs_eureka:ship_helm')]:
                found[k] += int(name in chunk)
    return found

check(json.loads((evidence/'exit.json').read_bytes())['exitCode']==0, 'client exit')
check(not any(x['kind']=='problem' for x in rows), 'probe error')
check(any(x['kind']=='boarded' and x['pilot'] for x in rows), 'pilot never seated')
sail, = [x for x in rows if x['kind']=='sail']
observations = [x for x in rows if x['kind']=='shipinfo' and x.get('id')==sail['id']]
check(observations[0]['dimension'].endswith(':overworld') and observations[0]['z']<sail['planeZ'], 'initial ship position')
check(observations[-1]['dimension'].endswith(':the_nether'), 'ship missing in Nether')
check(any(x['kind']=='shot' and x['file'].startswith('12_shipinfo-') and 'the_nether' in x['dimension'] for x in rows),'client did not follow')
check('[Orbit] Reboarded true' in log, 'helm not reclaimed')
for problem in ['ClassCastException: class qouteall','Ship transit disabled','Removing ship id:', 'Reboarded false',
                'Received ship create packet for already loaded ship']:
    check(problem not in log, problem)
source, dest = blocks(world/'region'),blocks(world/'DIM-1/region')
check(not any(source.values()) and dest['helm']==dest['helmEntity']==1 and dest['planks']>0, 'saved shipyard')
result = dict(status='PASS', scenario='Run-Animals.ps1 -Pilot', loader='Forge 47.4.29', clients=1, remoteGuests=0,
              compatSHA256=hashlib.sha256((game/'config/lanminecraft/orbit-compat.jar').read_bytes()).hexdigest(),
              start=observations[0], end=observations[-1], reboarded=True,
              shipyardChunksWithMarkers=dict(overworld=source,nether=dest))
print(json.dumps(result, indent=2))

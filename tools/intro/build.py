"""Build the Forge 47.4.29 data overlay against local installed SRG libraries."""
from pathlib import Path
import argparse, os, subprocess, zipfile, json, hashlib
p = argparse.ArgumentParser()
p.add_argument('libraries',type=Path)
p.add_argument('work',type=Path)
p.add_argument('jar',type=Path)
p.add_argument('intro',type=Path)
p.add_argument('ffmpeg',type=Path)
args=p.parse_args()
cp=sorted(f for f in args.libraries.rglob('*.jar') if
          ('1.20.1-47.4.29' in f.name or f.name in ('authlib-4.0.43.jar','eventbus-6.2.33.jar','mergetool-1.1.5-api.jar',
          'brigadier-1.1.8.jar','guava-31.1-jre.jar','gson-2.10.jar','joml-1.10.5.jar','annotations-24.0.1.jar','fastutil-8.5.9.jar')))
args.work.mkdir(exist_ok=True,parents=True)
for pattern in ('Catastrophe-Mod-*.jar','mrbeast_rus.jar','xaerominimap-*.jar','NeoJenny*jar','AuraFarm*jar','geckolib*jar','borya-forge*jar','limbbylimb-*.jar','PatPat-*.jar','tenrings-forge-*.jar','rimulib-*.jar','godwand-forge-*.jar','the-illusioner-*.jar'):
    cp.append(next(args.jar.parent.glob(pattern)))
cp.append(next(args.libraries.rglob('client-1.20.1-*-srg.jar')))
extra=[Path(__file__).with_name('AuraSkulls.java')]
subprocess.run([Path(os.environ['JAVA_HOME'])/'bin/javac.exe','--release','17','-encoding','UTF-8',
                '-proc:none','-cp',os.pathsep.join(map(str,cp)),'-d',args.work,Path(__file__).with_name('OrbitData.java'),Path(__file__).with_name('StoryParty.java'),Path(__file__).with_name('VillagePools.java'),Path(__file__).with_name('SceneBody.java'),Path(__file__).with_name('MenuLoop.java'),Path(__file__).with_name('BoryaDefaults.java'),*extra], check=True)
entries={'META-INF/mods.toml':b'''modLoader="javafml"
loaderVersion="[47,48)"
license="MIT"
[[mods]]
modId="orbitdata"
version="1.0.0"
displayName="Adventure in Orbit Data"
displayTest="IGNORE_ALL_VERSION"
authors="Adventure in Orbit"
description="Forge compatibility and Russian translations."
[[dependencies.orbitdata]]
modId="borya_world"
mandatory=true
versionRange="[2.1.1]"
ordering="AFTER"
side="BOTH"
[[dependencies.orbitdata]]
modId="sexmod"
mandatory=true
versionRange="[0,)"
ordering="AFTER"
side="BOTH"
[[dependencies.orbitdata]]
modId="grotesque_steve"
mandatory=true
versionRange="[0,)"
ordering="AFTER"
side="BOTH"
[[dependencies.orbitdata]]
modId="naturalist"
mandatory=true
versionRange="[0,)"
ordering="AFTER"
side="BOTH"
[[dependencies.orbitdata]]
modId="culturaldelights"
mandatory=true
versionRange="[0,)"
ordering="AFTER"
side="BOTH"
[[dependencies.orbitdata]]
modId="moderncontentbackport"
mandatory=true
versionRange="[3.2.2]"
ordering="AFTER"
side="BOTH"
[[dependencies.orbitdata]]
modId="terralith"
mandatory=true
versionRange="[0,)"
ordering="AFTER"
side="BOTH"
''','pack.mcmeta':b'{"pack":{"pack_format":15,"description":"Adventure in Orbit"}}',
'orbit/BoryaDefaults.class':(args.work/'orbit/BoryaDefaults.class').read_bytes(),
'orbit/MenuLoop.class':(args.work/'orbit/MenuLoop.class').read_bytes(),
'orbit/SceneBody.class':(args.work/'orbit/SceneBody.class').read_bytes(),
'orbit/VillagePools.class':(args.work/'orbit/VillagePools.class').read_bytes(),
'orbit/StoryParty.class':(args.work/'orbit/StoryParty.class').read_bytes(),
'orbit/OrbitData.class':(args.work/'orbit/OrbitData.class').read_bytes()}
# Vanilla Backport already inserts these biome spawns. MCB's entity switches
# do not remove its separate forge:add_spawns data files.
for rule in ('nautilus_spawns_cold','nautilus_spawns_temperate','parched_spawns','zombie_horse_spawns'):
    entries[f'data/minecraft/forge/biome_modifier/{rule}.json']=b'{"type":"forge:none"}'
entries['data/terralith/functions/toast.mcfunction']=b'# Welcome message disabled\n'
# Some parallel worldgen calls run outside MTI's thread-local pool alias context.
# A resolved alias still selects MTI's original single-mob templates.
with zipfile.ZipFile(next(args.jar.parent.glob('mti-*.jar'))) as trials:
    root='data/mti/worldgen/template_pool/trials/spawner/'
    for group in ('melee','small_melee','ranged','slow_ranged'):
        options=[]
        for key in sorted(trials.namelist()):
            if key.startswith(root+group+'/') and key.endswith('.json'):
                for item in json.loads(trials.read(key))['elements']:
                    loc=item['element']['location'].replace('mti:','data/mti/structures/')+'.nbt'
                    if loc not in trials.namelist():raise ValueError(loc)
                    options.append(item)
        if len(options)!=(4 if group=='small_melee' else 3):raise ValueError(group)
        entries[root+'contents/'+group+'.json']=json.dumps(dict(fallback='minecraft:empty',elements=options)).encode()
with zipfile.ZipFile(next(args.jar.parent.glob('grotesque_steve*.jar'))) as steve:
    hello='data/grotesque_steve/advancements/grotesque_hello.json'
    achievement=json.loads(steve.read(hello))
    assert achievement['rewards'].pop('function')=='grotesque_steve:give'
    entries[hello]=json.dumps(achievement).encode()
entries['data/minecraft/functions/manualgiver.mcfunction']=b'give @p grotesque_steve:manualbook\n'
# Keep the last frame under the buttons when Cinematic Intro closes.
if hashlib.sha256(args.intro.read_bytes()).hexdigest()!='cf366522f2ca630408af886e949032c4aaa89d795b64b39848bdbc3f91f51cec':
    raise ValueError('Review updated background')
with zipfile.ZipFile(args.intro) as src:
    frame=src.read('assets/reimagined-intro/textures/intro/frame_0161.jpg')
    for number in range(1,239):
        entries[f'orbit/loop/{number}.jpg']=src.read(f'assets/reimagined-intro/textures/loop/frame_{number:04d}.jpg')
overlay='assets/minecraft/textures/gui/title/background/panorama_overlay.png'
if str(args.ffmpeg)=='reuse':
    with zipfile.ZipFile(args.jar) as old:
        entries[overlay]=old.read(overlay)
    if hashlib.sha256(entries[overlay]).hexdigest()!='416fcdd75091f35f61bf1cb054fcf943cfaca597917bfa50bbaef37085e24b8e':
        raise ValueError('Unexpected intro fallback')
else:
    entries[overlay]=subprocess.run(
        [args.ffmpeg,'-loglevel','error','-i','pipe:0','-frames:v','1','-threads','1','-f','image2pipe','-vcodec','png','pipe:1'],
        input=frame,stdout=subprocess.PIPE,check=True).stdout
# Provide valid 1.20.1 data above the unchanged upstream archives.
pins=json.loads((Path(__file__).resolve().parents[2]/'upstream-lock.json').read_bytes())
for row in pins:
    if row['slug'] not in ('naturalist','cultural-delights','terralith'):
        continue
    path=args.jar.parent/Path(row['path']).name
    if hashlib.sha256(path.read_bytes()).hexdigest()!=row['sha256']:
        raise ValueError(path.name)
    with zipfile.ZipFile(path) as author:
        for key in author.namelist():
            if key=='data/minecraft/dimension/overworld.json' and row['slug']=='terralith':
                dimension=json.loads(author.read(key))
                biomes=dimension['generator']['biome_source']['biomes']
                if len(biomes)!=1705 or any(b['biome'] in ('minecraft:ice_caves','minecraft:pale_garden','minecraft:dappled_forest') for b in biomes):
                    raise ValueError('Review new Terralith climate table')
                # Split existing forest ranges. Retain all of Terralith's biome IDs.
                for entry in list(biomes):
                    target={'minecraft:dark_forest':'minecraft:pale_garden',
                            'minecraft:old_growth_birch_forest':'minecraft:dappled_forest'}.get(entry['biome'])
                    if not target:continue
                    span=entry['parameters']['humidity']
                    if not isinstance(span,list) or span[1]-span[0]<0.05:continue
                    cut=round(span[0]+0.68*(span[1]-span[0]),5)
                    entry['parameters']['humidity']=[span[0],cut]
                    biomes.append(dict(biome=target,parameters={**entry['parameters'],'humidity':[cut,span[1]]}))
                # MCB adds this point via OverworldBiomeBuilder. Terralith bypasses that builder.
                for temperature,continentalness,weirdness in [
                    ([-1,-0.8],[-1.05,-0.19],[0.5,1.1]),
                    ([-1,-0.45],[-0.19,0.65],[-1,1])]:
                    biomes.append(dict(biome='minecraft:ice_caves',parameters=dict(
                        temperature=temperature,humidity=[-1,0.7],continentalness=continentalness,
                        erosion=[-1,1],depth=[0.2,0.9],weirdness=weirdness,offset=0)))
                entries[key]=json.dumps(dimension,separators=(',',':')).encode()
            elif key=='data/naturalist/loot_tables/entities/tortoise.json':
                entries[key]=author.read(key).replace(b'minecraft:turtle_scute',b'minecraft:scute')
            elif key.startswith('data/minecraft/recipes/') and author.getinfo(key).file_size==0 and key.endswith('.json'):
                # The author deliberately removes the four vanilla soup recipes.
                entries[key]=b'{"conditions":[{"type":"forge:false"}],"type":"minecraft:crafting_shapeless"}'
            elif key=='data/culturaldelights/recipes/fermenting/pickle.json':
                recipe=json.loads(author.read(key))
                recipe['conditions']=[{'type':'forge:mod_loaded','modid':'brewinandchewin'}]
                entries[key]=json.dumps(recipe).encode()
            elif key.startswith('data/culturaldelights/loot_tables/blocks/'):
                item=Path(key).stem
                if item in ('avocado_leaf_carpet','avocado_bundle'):
                    entries[key]=b'{"type":"minecraft:block","pools":[]}'
                elif item=='exotic_roll_medley_block':
                    entries[key]=b'{"type":"minecraft:block","pools":[]}'
                    entries[key.replace('_block.json','.json')]=author.read(key).replace(b'exotic_roll_medley_block',b'exotic_roll_medley')
                elif item in ('avocado_leaves','fruiting_avocado_leaves'):
                    entries[key]=author.read(key).replace(b'"minecraft:alternative"',b'"minecraft:any_of"')
for f in sorted(Path(__file__).with_name('lang').glob('*.json')):
    entries['assets/'+f.stem+'/lang/ru_ru.json']=f.read_bytes()
translations={'orbit.appearance.'+k:v for k,v in dict(title='Внешность',subtitle='Выберите оттенок кожи и цвет волос',random='Готово',hair='Волосы',tone='Кожа').items()}
phrases=[]
for raw,translated in json.loads(Path(__file__).with_name('phrases.json').read_bytes()).items():
    key='orbit.dialog.'+hashlib.sha256(raw.encode()).hexdigest()[:16]
    assert raw.count(chr(1))==translated.count(chr(1))
    translations[key]=translated.replace(chr(1),'%s')
    phrases.append(raw+'\t'+key)
entries['assets/orbitdata/lang/ru_ru.json']=json.dumps(translations,ensure_ascii=False).encode()
entries['orbit/phrases.tsv']='\n'.join(phrases).encode()
entries['orbit/OrbitData$WarmupTarget.class']=(args.work/'orbit/OrbitData$WarmupTarget.class').read_bytes()
import survival
survival.apply(entries, args.jar.parent)
survival.shader_pack(args.jar.parent.parent)
with zipfile.ZipFile(args.jar,'w') as z:
    for n,b in entries.items():
        info=zipfile.ZipInfo(n,(2026,1,1,0,0,0))
        info.create_system=3
        z.writestr(info,b)
    for java in extra:
        for file in sorted((args.work/'orbit').glob(java.stem+'*.class')):
            info=zipfile.ZipInfo('orbit/'+file.name,(2026,1,1,0,0,0))
            info.create_system=0
            z.writestr(info,file.read_bytes(),compress_type=zipfile.ZIP_DEFLATED)

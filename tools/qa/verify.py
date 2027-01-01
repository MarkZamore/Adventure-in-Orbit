"""Read-only acceptance of the pinned Adventure in Orbit release and technical world."""
from pathlib import Path
import hashlib, json, gzip, zlib, re, sys, zipfile

root=Path(__file__).resolve().parents[2]
work=Path(sys.argv[1]).resolve()
fixture=work/'fixture'
game=fixture/'Minecraft/Personal/Instances/Adventure in Orbit'
world=game/'saves/OrbitQaReady'
def read(path):
    return json.loads(path.read_bytes())
def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
def check(value,detail):
    if not value:
        raise ValueError(detail)
def inventory_preview(path):
    from PIL import Image
    with Image.open(path) as image:
        check(image.size==(960,540),image.size)
        # Interior of the black preview pane, excluding the icon above the head.
        def sample(top,bottom):
            xs=[x for x in range(360,450) for y in range(top,bottom)
                if max(image.getpixel((x,y))[:3])>22]
            check(len(xs)>100 and min(xs)>360 and max(xs)<449,(path,top,len(xs)))
            center=(min(xs)+max(xs))/2
            check(abs(center-405)<=8,(path,top,center))
            return center
        return dict(headX=sample(145,177),bodyX=sample(190,216),sha256=sha(path))
def party_probe(evidence):
    rows=[json.loads(line) for line in (evidence/'observations.jsonl').read_text().splitlines()]
    check(read(evidence/'exit.json')['exitCode']==0,'party exit')
    check(not any(x['kind']=='problem' for x in rows),'party probe failure')
    log=(evidence/'latest.log').read_text('utf8',errors='replace')
    for text in ['Catastrophe cooperative camera galaxia/ability/AbilityManager 2',
                 'Catastrophe cooperative camera galaxia/client/ClientHooks 4',
                 'Catastrophe puppet uses Aura Farm head layer']:
        check(text in log,text)
    def states(step):
        return [r for r in rows if r['kind']=='stats' and r['action']==step]
    start=states('spawn')
    check(len(start)==4 and len({r['id'] for r in start})==4 and all(r['chosen']=='true' for r in start),'4 appearances')
    check(len({(r['tone'],r['hair']) for r in start})==4,'unique appearances')
    values=[100,150,200,250]
    for step in ('set','read'):
        check([r['aura'] for r in states(step)[:4]]==values,'independent Aura balances')
    frames=[r for r in rows if r['kind']=='shot']
    look=next(r['skins'] for r in frames if r['file']=='3_read-3.png')
    check(len(set(re.findall('aurafarm:skin/look_[0-9a-f]+',look)))==4,'4 client textures')
    tests={}
    for mode in ('HELIOS-2','ECLIPSE','SINGULARITY-1'):
        check(any(r['kind']=='cast' and r['mode']==mode and r['ok'] for r in rows),mode)
        i=int(mode.split('-')[1]) if '-' in mode else 0
        actor=start[i]['entity']
        shots=[r for r in frames if '_'+mode+'-' in r['file'] and r['actor']==actor]
        invocation=[r for r in shots if r['scene'].endswith('.InvocationCinematic')]
        main=[r for r in shots if r['scene'].lower().endswith('.'+mode.split('-')[0].lower()+'cinematic')]
        check(invocation and len(main)>=2,(mode,'handover'))
        hashes=[sha(evidence/r['file']) for r in (invocation[0],main[0],main[-1])]
        check(len(set(hashes))==3,mode)
        tests[mode]=dict(casterIndex=i,invocationFrames=len(invocation),mainFrames=len(main),samples=hashes)
    for name in ('5_stop-2','7_stop','9_clear'):
        exits=[r for r in frames if r['file'].startswith(name+'-')]
        check(len(exits)>=3 and exits[-1]['actor']==-1 and exits[-1]['scene']=='null',name)
    return dict(cancelAndDisconnect=True,connectedPlayers=4,renderedClients=1,embeddedGuests=3,steam=False,balances=values,appearances=4,casts=tests)
def gear_probe(evidence):
    from PIL import Image
    rows=[json.loads(line) for line in (evidence/'observations.jsonl').read_text().splitlines()]
    summons=[r for r in rows if r['kind']=='setup' and r['cmd'].startswith('summon villager')]
    check(len(summons)==5 and all(r['result']==1 for r in summons),'villager fixture')
    check(read(evidence/'exit.json')['exitCode']==0,'gear client exit')
    log=(evidence/'latest.log').read_text('utf8',errors='replace')
    check('First-person helmet guard installed' in log and '/FATAL]' not in log,'helmet guard')
    counts={}
    for ms in (3500,13200,17400):
        with Image.open(evidence/f'inventory-{ms}.png') as image:
            check(image.size==(960,540),image.size)
            # Iron and diamond interiors both obscure the warm villager skins.
            n=sum(r>g>b and r-b>28 for x in range(170,665) for y in range(250,337)
                  for r,g,b in [image.getpixel((x,y))[:3]])
            check(n>1500,('helmet blocks view',ms,n))
            counts[str(ms)]=n
    # The fixed camera faces the taiga child. Check the eyes and the empty band
    # between its head and nameplate where detached folded sleeves used to float.
    with Image.open(evidence/'inventory-17400.png') as image:
        eyes=sum(g>r+40 and g>b+40 for x in range(428,530) for y in range(312,345)
                 for r,g,b in [image.getpixel((x,y))[:3]])
        sleeves=sum(r>b+22 and r>=g for x in range(420,540) for y in range(208,239)
                    for r,g,b in [image.getpixel((x,y))[:3]])
        check(eyes>80 and sleeves<150,('baby villager',eyes,sleeves))
    previews=[inventory_preview(evidence/f'inventory-{ms}.png') for ms in (6900,11000,15500)]
    with Image.open(evidence/'inventory-15500.png') as image:
        check(sum(g-r>55 and b-r>55 for x in range(370,440) for y in range(145,178)
                  for r,g,b in [image.getpixel((x,y))[:3]])>100,'missing diamond helmet')
    return dict(eyePixels=eyes,floatingSleevePixels=sleeves,visiblePixels=counts,previews=previews,thirdPerson=sha(evidence/'inventory-8900.png'))
def control_lines(path):
    return sorted(l.strip() for l in path.read_text(encoding='utf-8-sig').splitlines()
                  if l.strip().lstrip('!').startswith('key_'))
preset=control_lines(root/'launcher/controls-preset.txt')
check(preset and len(set(l.split(':')[0] for l in preset))==len(preset),'unique preset keys')
for base in (root,work/'source'):
    defaults=(base/'launcher/options-default.txt').read_text('utf8').splitlines()
    check([k for k in defaults if k.startswith('version:')]==['version:3465'] and
          'lang:ru_ru' in defaults and '!onboardAccessibility:false' in defaults, 'fresh 1.20.1 options')
    check(control_lines(base/'launcher/controls-preset.txt')==preset,'staged preset')
    check(control_lines(base/'launcher/options-default.txt')==preset,'default controls differ from preset')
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
ipn=read(game/'config/inventoryprofilesnext/inventoryprofiles.json')
check(all(ipn['AutoRefillSettings'][k]['value'] is False for k in ('refill_before_tool_break','refill_armor')), 'IPN durability')
check(ipn['GuiSettings']['continuous_crafting_checkbox_value']=='UNCHECKED' and ipn['GuiSettings']['continuous_crafting_saved_value'] is False,'IPN crafting')
skin='assets/minecraft/textures/entity/villager/villager_baby.png'
with zipfile.ZipFile(game/'resourcepacks/Orbit-Veil.zip') as overlay, \
     zipfile.ZipFile(next((game/'mods').glob('tiny_takeover_backport-*.jar'))) as tiny:
    check(overlay.read(skin)==tiny.read(skin),'Tiny Takeover villager skin')
    check(not any(n.startswith('assets/veil/') for n in overlay.namelist()),'obsolete shader overlay')
compat='config/lanminecraft/orbit-compat.jar'
check(sha(game/compat)==files[compat],'installed compatibility agent')
with zipfile.ZipFile(game/compat) as icons:
    check(icons.testzip() is None,'icon archive')
    for size in (16,32,48,128,256):
        png=icons.read(f'icons/icon_{size}x{size}.png')
        check(png[:8]==bytes.fromhex('89504e470d0a1a0a') and png[16:24]==size.to_bytes(4,'big')*2,'icon size')
with zipfile.ZipFile(game/'mods/orbit-data-1.1.0.jar') as data:
    check(all(data.getinfo(f'orbit/loop/{i}.jpg').file_size>0 for i in range(1,239)),'menu frames')
    with zipfile.ZipFile(game/'mods/NeoJenny-forge-1.20.1.jar') as neo:
        en=json.loads(neo.read('assets/sexmod/lang/en_us.json'))
        ru=json.loads(data.read('assets/sexmod/lang/ru_ru.json'))
        check(en.keys()==ru.keys() and all(ru.values()),'NeoJenny locale')
        for key,value in en.items():
            check(re.findall(r'%[0-9$]*s',value)==re.findall(r'%[0-9$]*s',ru[key]),key)
        chat={entry['chat'] for file in neo.namelist() if '/keyframe_events/' in file and file.endswith('.json')
              for entry in json.loads(neo.read(file)).values() if 'chat' in entry}
        check(chat<=ru.keys(),'missing dialogue')
    hello=json.loads(data.read('data/grotesque_steve/advancements/grotesque_hello.json'))
    check('function' not in hello['rewards'],'start book')
    check(not any(f.endswith('/lang/en_us.json') for f in data.namelist()),'English overwritten')
    check('orbit/SceneBody.class' in data.namelist(),'missing model')
# Shared data: ensure merged tags stay additive and duplicate smithing recipes agree.
with zipfile.ZipFile(next((game/'mods').glob('MCB-*.jar'))) as modern, \
     zipfile.ZipFile(next((game/'mods').glob('VanillaBackport-*.jar'))) as vanilla:
    sharedData={}
    for path in sorted(set(modern.namelist()) & set(vanilla.namelist())):
        if not path.startswith('data/minecraft/') or not path.endswith('.json'):continue
        kind=path.split('/')[2]
        sharedData[kind]=sharedData.get(kind,0)+1
        lhs,rhs=json.loads(modern.read(path)),json.loads(vanilla.read(path))
        if kind=='tags':check(not lhs.get('replace') and not rhs.get('replace'),path)
        if kind=='recipes':check(lhs==rhs,path)
if sys.argv[2:]==['--files-only']:
    print(f'PASS: {len(files)} distribution files, installed archives, compatibility agent and controls')
    sys.exit(0)
reports={}
visual={'status':'NOT RUN'}
labels=['readyru','readyen']
if (fixture/'evidence/atomic').is_dir():
    labels.append('atomic')
for label in labels:
    evidence=fixture/'evidence'/label
    log=(evidence/'latest.log').read_text(encoding='utf8',errors='replace')
    rows=[json.loads(line) for line in (evidence/'observations.jsonl').read_text().splitlines()]
    check(not any(r['kind']=='backport_failure' for r in rows),'backport crash')
    types={r['id']:r['class'] for r in rows if r['kind']=='backport_entity'}
    items={r['id']:r['class'] for r in rows if r['kind']=='backport_item'}
    rides={r['id']:r['mount'] for r in rows if r['kind']=='backport_spawn'}
    weights={r['biome']:r['count'] for r in rows if r['kind']=='backport_biome'}
    check(weights==dict(desert=1,ocean=1,cold_ocean=1,plains=1),weights)
    shared=['camel_husk','parched','nautilus','zombie_nautilus']
    check(all(types[k].startswith('com.blackgear.vanillabackport.') for k in shared),types)
    check(all(types[k].startswith('com.moderncontentbackport.') for k in ('bogged','breeze')),types)
    check(rides==dict(husk=types['camel_husk'],drowned=types['zombie_nautilus']),rides)
    check(len(items)==10 and all(items[k.upper()+'_SPAWN_EGG'].endswith('SpawnEggItem') for k in shared),items)
    check(all(v.startswith('com.blackgear.vanillabackport.') for k,v in items.items() if k.endswith('_ARMOR')),items)
    check(items['IRON_SPEAR'].endswith('SpearItem'),items)
    for name,count in [('ModEntities',4),('ModItems',9),('ModEvents',6),('client/ClientEvents',4)]:
        check('Shared entities: com/moderncontentbackport/'+name+' changes='+str(count) in log,name)
    hud=[{k:r[k] for k in ('scale','top','mapBottom')} for r in rows if r['kind']=='aura_map']
    check([r['scale'] for r in hud]==[1,2,3,4,5,6,1] and hud[0]==hud[-1],hud)
    check(all(r['mapBottom']>0 and r['top']>=r['mapBottom']+12 for r in hud),hud)
    check(any(row.get('playerPresent') and row['levelPresent'] and row['integratedServerPresent'] and row['screenClass']==None for row in rows),label)
    check(read(evidence/'exit.json')['exitCode']==0,'exit')
    check('Failed to load options' not in log and 'AccessibilityOnboardingScreen' not in str(rows),'first startup')
    check('Sound snapshot guard' in log and 'Error executing task on Sound executor' not in log,'portal audio')
    for line in log.splitlines():
        if '[CHAT]' in line:
            check(not re.search(r'Immersive Portals|\b(?:ERROR|WARNING)\b|ошибка|предупреждение',line,re.I),line)
    check('[Orbit] Inventory preview isolated from first-person body' in log and
          any(r['kind']=='inventory_preview' for r in rows),'inventory')
    preview=inventory_preview(evidence/'inventory.png')
    check('Menu loop unavailable' not in log,'loop decoder')
    check('GL_INVALID_OPERATION' not in log and '########## GL ERROR' not in log,'rendering')
    check('Loading overlay toast guard installed' in log and 'Validated IPN mouse range' in log,'startup guards')
    check('Intro title backdrop: single logo, native widgets' in log and 'Skip prompt hidden' in log, 'menu')
    check('[Orbit] Window icons ready' in (evidence/'console.log').read_text(errors='replace'),'icons')
    check('Mob equipment delegated' in log and '/FATAL]' not in log and 'Parsing error loading recipe' not in log and "Couldn't parse element" not in log and "Couldn't parse data file" not in log,'lifecycle')
    if label=='readyru':
        stages=['Toast drawing deferred','Shooting Star warmup before intro','Shooting Star warmup returned',
                'Opening intro screen','Intro finished, opening title screen','Menu loop uploads=1 frame=1',
                'Menu loop uploads=20','Menu loop wrapped after']
        order=[log.find(text) for text in stages]
        check(min(order)>=0 and order==sorted(order), ('intro order',order))
        check(log.count('Opening intro screen')==log.count('Shooting Star warmup before intro')==1,'intro repeated')
        check(log.find('Toast drawing resumed')>order[4],'early toast')
        check('Warmed 42 spell shaders' in (evidence/'rimulib.log').read_text(encoding='utf8'),'TSS shaders')
        if (evidence/'capture.flag').exists():
            from PIL import Image
            snapshots=[r for r in rows if r['kind']=='menu_frame']
            names=[r['screen'].split('.')[-1] for r in snapshots]
            sequence=['ShaderWarmupScreen','VideoIntroScreen','TitleScreen']
            check(set(names)==set(sequence) and names==sorted(names,key=sequence.index),'unexpected screen sequence')
            titles=[r for r in snapshots if r['screen'].endswith('.TitleScreen')]
            backgrounds=set()
            for title in titles:
                with Image.open(evidence/title['file']) as image:
                    # Side of the cave outside buttons, cursor, logo and credits.
                    w,h=image.size
                    region=image.crop((w*3//4,h//3,w*9//10,h*4//5))
                    backgrounds.add(hashlib.sha256(region.tobytes()).hexdigest())
            check(len(backgrounds)>=5,'static menu')
            visual=dict(samples={k:names.count(k) for k in sequence},distinctMenuBackgrounds=len(backgrounds),
                        start=titles[0]['utc'],end=titles[-1]['utc'],warmupShaders=42)
        check('Menu loop uploads=20' in log and 'Menu loop wrapped after' in log,'menu animation')
        check(0<=log.find('Music fade started')<log.find('Resumed vanilla music')<log.find('Music level restored; gain=1.0'),'menu fade')
        mixer=re.search(r'Music mixer restored volume=([0-9.]+)',log)
        check(mixer and float(mixer[1])>0,'music volume')
        check('Opening intro screen' in log and 'Intro finished, opening title screen' in log and 'Intro audio started' in log,'intro')
    check(all(Path(k).name in log for k in files if k.startswith('resourcepacks/')),'animation resources')
    check((evidence/'native-mods.tsv').read_bytes()==(fixture/'evidence/readyru/native-mods.tsv').read_bytes(),'actual mods changed')
    native_items=set((evidence/'items.txt').read_text().splitlines())
    results=dict(line.split(' ',1) for line in (evidence/'recipes.txt').read_text().splitlines())
    check(results.get('upgrader:upgrader')=='upgrader:upgrader','Upgrader recipe')
    authored=read(root/'tools/intro/survival.json')
    for item,(_,ingredients) in authored.items():
        check(item in native_items and set(ingredients.values())<=native_items,item)
        recipe='orbitdata:survival/'+item.replace(':','/')
        check(results.get(recipe)==item,recipe)
        check(not any(word in item for word in ('creative','debug','spawn_egg')),item)
    check('Caught an error getting an Ingredient' not in log,'JEI ingredient tooltip')
    check('Aborting entity get for abnormally large AABB' not in log,'Steve lookup')
    keys=(evidence/'bindings.txt').read_text().splitlines()
    check({'key_key.valkyrienskies.ship_down:key.keyboard.z:CONTROL',
           'key_key.valkyrienskies.ship_cruise:key.keyboard.c:CONTROL'}<=set(keys),'Eureka controls')
    assigned=[k.partition(':')[2] for k in keys if ':key.keyboard.' in k and not k.endswith('.unknown')]
    missingKeys=('keypad','home','end','page.up','page.down','insert','right.control','pause','print.screen','scroll.lock')
    check(not any(k.startswith('key.keyboard.'+x) for k in assigned for x in missingKeys),'laptop keys')
    reserved={'left.alt','b:CONTROL','z:ALT','r:ALT','w:CONTROL','a:CONTROL','s:CONTROL','d:CONTROL',
              'w:SHIFT','a:SHIFT','s:SHIFT','d:SHIFT'}
    check(not set(assigned).intersection('key.keyboard.'+key for key in reserved),'reserved keyboard chord')
    check(len(assigned)==len(set(assigned)), 'duplicate keyboard chord')
    if label=='readyru':
        initialBindings=sorted(keys)
    else:
        check(initialBindings==sorted(keys),'bindings changed on restart')
    phone=next(row for row in rows if row['kind']=='phone_controls')
    controls={k:phone[k] for k in ('empty','baseline','cancel','home','wheel','swipe')}
    check(all(controls.values()) and 'Aura Farm empty reel button guard' in log,controls)
    party=next(row for row in rows if row['kind']=='party_test')
    check(party['guest'] and party['next'] and party['total']==100 and party['added']==2000,party)
    bones=[r['class'] for r in rows if r['kind']=='player_bone']
    check(bones==['net.minecraft.client.model.geom.ModelPart']*3,bones)
    check('Waiting for respawn terrain' in log and 'Position received for respawn' in log,'respawn')
    check(any(r['kind']=='respawn_ready' and float(r['y'])==221 for r in rows),'respawn position')
    villages=[r['value'] for r in rows if r['kind']=='village_scan']
    sites={k:sum(v.count('kind='+k) for v in villages) for k in ('PICKUP','CLINIC','GYM','AGENCY','BARBER')}
    check(all(sites.values()),sites)
    for village in villages:
        mask=int(re.search(r'wanted=([0-9]+)',village)[1])
        expected={name for i,name in enumerate(('PICKUP','CLINIC','GYM','BARBER','AGENCY')) if mask & (1<<i)}
        check(expected==set(re.findall(r'kind=([A-Z]+)',village)),village)
    if label=='readyru': first_villages=sorted(villages)
    else: check(first_villages==sorted(villages),'village reentry')
    check('Empty or non-existent pool: aurafarm:' not in log, 'pool')
    check("key_key.grotesque_steve.configbutton:key.keyboard.u" in keys and
          "key_key.grotesque_steve.open_manual:key.keyboard.f8" in keys, "Grotesque Steve shortcuts")
    for key in (root/'launcher/controls-preset.txt').read_text().splitlines():
        check(key in keys,key)
    probes={r['biome']:r['result'].split('}')[0]+'}' for r in rows if r['kind']=='biome_probe' and r['result']!='null'}
    check('minecraft:ice_caves' in probes and len(probes)==4,probes)
    check("Direct title menu" in log and "AgeGateScreen" not in str(rows), "title menu")
    check("Could not inspect net/minecraft/client/gui/screens/worldselection/WorldOpenFlows" not in log, "experimental prompts")
    appearance=next(r for r in rows if r['kind']=='server_appearance')
    check((appearance['genes'],appearance['tone'],appearance['hair'])==('SUB3','2','3'),appearance)
    check("Camera at login FIRST_PERSON" in log and "Aura Farm portrait frame captured" in log,"camera/portrait")
    check("Failed to load function" not in log and "Invalid mouse button" not in log,"startup")
    reward=next(r for r in rows if r['kind']=='trial_rewards')
    check(reward['distance']>0 and reward['cores']>0, reward)
    check(any(r['kind']=='crafter_output' and r['success']>0 for r in rows), "crafting")
    check(any(row['kind']=='manualbooks' and row['count']==0 for row in rows),'guide')
    check('GrotesqueMessageProcedure hooks=5' in log and 'CompanionRenderer hooks=2' in log,'mod hooks')
    check('[Orbit] Keepalive interval 15s, reply deadline 45s' in log, 'keepalive')
    check('[Orbit] Spell composite hook installed' in log, 'RimuLib PostFx')
    check(all('[Orbit] Wand composite hook net/godwand/client/'+n in log
              for n in ('GodWandPostFxManager','AtomicPostFx','DominionPostFx')), 'God Wand PostFx')
    check('[Orbit] Login terrain ready=true' in log,'initial terrain')
    check(all('First-person Aura '+part+' skipped' in log for part in ('head','headwear')),'first person')
    check(any(r['kind']=='paper_bag' and r['equipped']==1 for r in rows),'headwear')
    shots=[r for r in rows if r['kind']=='paper_bag_frame']
    check(len(shots)==4 and {s['camera'] for s in shots}=={'FIRST_PERSON','THIRD_PERSON_FRONT'},shots)
    check(all((evidence/r['file']).stat().st_size>1024 for r in shots),'camera captures')
    skeleton=[r['file'] for r in rows if r['kind']=='skeleton_texture']
    check(skeleton==['minecraft:textures/entity/skeleton/skeleton.png']*2,skeleton)
    check(any(r['kind']=='skeleton_damage' and r['success']==1 for r in rows),'skeleton')
    spacing=next(r for r in rows if r['kind']=='hud_spacing')
    check('[Orbit] PatPat sprite' in log and any(r['kind']=='patpat' and r['animation'] for r in rows),'PatPat')
    check('Ten Rings effect stopped' not in log,'Ten Rings')
    check(any(r['kind']=='film_priority' and r['local'] for r in rows),'local cast priority')
    check(any(r['kind']=='viewer_exit' and r['worldEffectKept'] and r['hudRestored'] for r in rows),'guest exit')
    films=[r for r in rows if r['kind']=='tenrings']
    check([r['guest'] for r in films]==[False,False,True,True] and all(r['cinema'] and r['busy'] for r in films),films)
    for first,last in (films[:2],films[2:]):
        check(last['frame']>first['frame'],'Ten Rings playback')
    castHashes=[sha(evidence/('cast-'+str(r['ms'])+'.png')) for r in films]
    check(len(set(castHashes))==4,'Ten Rings images')
    spells=[r for r in rows if r['kind']=='spell_camera']
    check('Spell camera priority installed' in log,'camera priority')
    check(len(spells)==6 and all(r['shared'] for r in spells),spells)
    # AtomicCinematic.active() requires Minecraft.m_91302_(). The unfocused
    # case must release the camera after RimuLib. Require a focused run as well.
    focus={r['focused'] for r in spells if r['ms']>=14500}
    check(len(focus)==1, 'window focus changed during Atomic')
    foreground=focus.pop()
    simulated=any(r['kind']=='atomic_focus_input' and r['simulated'] for r in rows)
    check(simulated==(label=='atomic') and (not simulated or foreground), 'Atomic focus fixture')
    for mode,times in [('rimu',(11900,13300)),('atomic',(16400,17900))]:
        samples=[r for r in spells if r['ms'] in times]
        if mode=='atomic' and not foreground:
            check(len(samples)==2 and all(not r['atomic'] and not r['busy'] for r in spells if r['ms']>=14500),spells)
        else:
            check(len(samples)==2 and all(r[mode] and r['busy'] for r in samples),samples)
        check(len({sha(evidence/('spell-'+str(ms)+'.png')) for ms in times})==2,mode)
    rail=[tuple(map(float,r['eye'].strip('()').split(','))) for r in spells if r['ms'] in (11900,13300)]
    check(all(abs(pos[1]-224)<0.01 for pos in rail) and rail[0]!=rail[1],rail)
    check('[SS21] Joined tss:stellar_remote' in log and "Quasar Jets joined TON 618's menu" in log,
          'SS-21 and Quasar Jets registration')
    check('[Orbit] TON 618 Addition HUD adapted to RimuLib 1.4.6' in log and
          "Couldn't draw RimuLib's menu" not in log and 'NoSuchMethodError' not in log, 'TON 618 HUD')
    check('[Orbit] Spell composite before HUD' in log, 'missing spell composite')
    queued=re.search(r'\[Orbit\] Aura edit waiting for scene (\d+)',log)
    check(queued,'missing Aura Farm request during film')
    serial=queued[1]
    resumed=log.find('[Orbit] Aura edit after scene '+serial,queued.end())
    track=re.search(r'\[aura\] edit track [^\n]+ #'+serial+r'\b',log)
    marks=[m.start() for m in re.finditer(r'\[Forge Runtime QA\] spell_camera',log)]
    check(len(marks)==6 and track and queued.start()<marks[3]<resumed<track.start(), 'Aura before RimuLib exit')
    if foreground:
        check(marks[-1]<resumed,'Aura before Atomic exit')
    else:
        check(track.start()<marks[4], 'Aura did not resume after unfocused Atomic declined the camera')
    check('RimuLib shared films by default' in log,'shared film hook')
    check({'skeletonsfeardogs','creepersfearcats'}<={m['id'] for m in read(root/'library/loaded-mods.json')['mods']},'animal mods')
    check('[Orbit] DogSkinwalker Aura fragments installed' in log,'dog hooks')
    expected={'imm_ptl_core':'3.0.7','immersive_portals':'3.0.7','q_misc_util':'3.0.7','upgrader':'1.2.1','siren_head':'2.1.6','shooting_star_ss21':'1.10.0+forge','galaxia':'2.3.2','ronova':'1.13.1','tss':'1.7.0','shooting_star_addition':'2.0.3',
              'ton618':'1.1.1','ton618_addition':'1.1.3','rimulib':'1.4.6'}
    loaded={m['id']:m['version'] for m in read(root/'library/loaded-mods.json')['mods']}
    expected.update(valkyrienskies='2.4.11',vs_eureka='1.7.0')
    check({'create','flywheel','ponder','aeronautics_bundled','aeronautics','simulated','offroad','sable','veil'}.isdisjoint(loaded),'obsolete airship mods')
    check(expected.items()<=loaded.items(), {k:loaded.get(k) for k in expected})
    check(spacing['bottom']>0 and spacing['top']>=spacing['bottom']+6,spacing)
    check('HUD spacing com/aurafarm/mod/client/HudLayout$Frame' in log,'HUD')
    phrase='Пойдём в другое место / §4УБИРАЙСЯ.' if label=='readyru' else 'Lets go somewhere else / §4GET OUT.'
    check('[OrbitQA] localized '+phrase in log,phrase)
    mesh=re.search(r'\[OrbitQA\] mesh vertices=(\d+) head=true',log)
    check(mesh and int(mesh[1])>0,'Aura mesh')
    check('Empty or non-existent pool: mti:trials/spawner/' not in log,'trial pool')
    for flag in ['enabled=true','selected=shared','hasShared=true']:
        check('[OrbitQA] Borya '+flag in log,'Borya '+flag)
    check('world.borya.client.CompanionMenu' not in str(rows),'Borya startup prompt')
    positions=[float(n) for n in re.findall(r'\[OrbitQA\] portrait ([0-9.]+)',log)]
    check(len(positions)>=30 and max(positions)-min(positions)<0.01,'portrait '+str(positions[:4]))
    tilt=[float(n) for n in re.findall(r'\[OrbitQA\] portrait [^ ]+ [^ ]+ ([-0-9.Ee+]+)',log)]
    check(len(tilt)==len(positions) and max(tilt)-min(tilt)>0.0001,'no portrait tilt')
    reports[label]=dict(steamInitialized='Steam Networking Messages initialized' in log,registeredItems=len(native_items),registeredRecipes=len(results),survivalRecipes=sorted(authored),
                        warmupBeforeIntro='Shooting Star warmup before intro' in log,
                        initialTerrainReady=True,firstPersonHeadGuard=True,skeletonTexture=skeleton[0],
                        inventoryPreview=preview,
                        castFrames=castHashes,spellSamples=spells,atomicCameraFocused=foreground,simulatedFocus=simulated,auraEditAfterScene=int(serial),editCommand=any(r["kind"]=="edit_command" for r in rows),patFrames=[sha(evidence/f'pat-{ms}.png') for ms in (190,420,750,1250)],
                        rightHudGap=spacing['top']-spacing['bottom'],cameraFrames=[sha(evidence/r['file']) for r in shots],
                        backportTypes=types,backportItems=items,mounts=rides,spawnEntries=weights,auraLayout=hud,
                        menuLoopWrapped=("Menu loop wrapped after" in log if "Opening intro screen" in log else None),musicRestored=("Music level restored; gain=1.0" in log if "Opening intro screen" in log else None),introBackdrop=True,windowIconSizes=[16,32,48,128,256],portraitTiltMatrixRange=max(tilt)-min(tilt),portraitFrames=len(positions),portraitDelta=max(positions)-min(positions),
                        phone=controls,party=party,respawnHeight=221,villages=len(villages),sites=sites,keyboardChords=len(assigned),playerBones=bones,boryaShared=True,auraMeshVertices=int(mesh[1]),guideCount=0,locale='ru_ru' if label=='readyru' else 'en_us',genes='SUB3',tone=2,hair=3,trialDistance=reward['distance'],heavyCoreDrop=True,crafterPlanks=4,directMenu=True,status='PASS',joined=True,exitCode=0,biomes=probes,
                        logSHA256=sha(evidence/'latest.log'),errors=sum('/ERROR]' in line for line in log.splitlines()))
check(any(r['atomicCameraFocused'] for r in reports.values()), 'Atomic requires one focused run')
check(read(fixture/'evidence/readyen/launch-evidence.json')['world']=='OrbitQaReady','world')
check(re.search(r'(?m)^\s*spawn_distance\s*=\s*24\s*$',(world/'serverconfig/siren_head-server.toml').read_text('utf8')), 'Siren Head default')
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
cats=read(world/'borya-world/companions.json')['companions']
check(len(cats)==1 and cats[0]['memory']['ui.lang']=='ru','Borya language')
check(any(read(f).get('grotesque_steve:grotesque_hello',{}).get('done') for f in (world/'advancements').glob('*.json')),'hello')
result=dict(sharedMinecraftData=sharedData,menuMixerVolume=float(mixer[1]),defaultPresetBindings=len(preset),boryaOwners=len({cat['owner'] for cat in cats}),boryaLanguage='ru',version='1.20.1',forge='47.4.29',java='17.0.20.1',payload=len(files),
    loaded=len(read(root/'library/loaded-mods.json')['mods']),distributionSHA256=sha(root/'tools/distribution-lock.json'),
    levelBeforeReentry=(work/'level-hash.txt').read_text().strip().lower(),levelAfterReentry=sha(world/'level.dat'),
    lifecycle=reports,chunksWithIdentifier=counts,skinAndSteamGuest='NOT RUN',steamApiInit=all(r['steamInitialized'] for r in reports.values()),
    visualReview=visual,gameplayChecks='Located Trial Chambers, sampled ominous unique loot, automated oak log crafting with redstone and checked biomes and region data. No manual combat, harvest or flight test.')
if (fixture/'evidence/after').exists():
    result['gear']=gear_probe(fixture/'evidence/after')
if (fixture/'evidence/group').is_dir():
    result['catastropheParty']=party_probe(fixture/'evidence/group')
for label in ('siren','legacy'):
    folder=fixture/'evidence'/label
    if not folder.exists(): continue
    events=[json.loads(line) for line in (folder/'observations.jsonl').read_text().splitlines()]
    check(read(folder/'exit.json')['exitCode']==0 and not any(e['kind']=='problem' for e in events),label)
    check(any(e.get('screen')=='net.execheinz.upgrader.client.UpgraderScreen' for e in events),'Upgrader menu')
    first=next(i for i,e in enumerate(events) if e['kind']=='spawn')
    before=[e for e in events[:first] if e['kind']=='timer']
    check(before[-1]['target'] and before[-1]['attempts']>0,'Siren Head attempts')
    sample=dict(upgraderMenu=sha(folder/'upgrader.png'),firstObservedDistance=events[first]['range'],
                attemptsThroughFirstObservation=before[-1]['attempts'],timerAccelerated=True,underground=True)
    if label=='siren':
        check(before[-1]['distance']==24,'comparison')
        sample['rejectedAt128']=max(e['attempts'] for e in before if e['distance']==128)
        check(sample['rejectedAt128']>=40,'stock distance')
    else:
        check(before[-1]['distance']==128 and any(e['kind']=='legacy' and e['old']==24 and e['custom']==33 for e in events),'old world')
    result[label]=sample
print(json.dumps(result,indent=2))

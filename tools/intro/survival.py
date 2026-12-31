"""Add survival recipes and recipe book unlocks to Orbit Data."""
from pathlib import Path
import json
import zipfile


def apply(entries, mods):
    # Load the overlay after the resources it replaces, including optional integrations.
    for mod in ('veil','megacells','expatternprovider','mekaweapons','aehelpers_more','extendedterminal'):
        entries['META-INF/mods.toml'] += (
            f'[[dependencies.orbitdata]]\nmodId="{mod}"\nmandatory=true\n'
            'versionRange="[0,)"\nordering="AFTER"\nside="BOTH"\n'
        ).encode()
    # ProjectE is absent. Neither interface is registered by its provider.
    for mod, block in [('megacells','mega_emc_interface'),('expatternprovider','ex_emc_interface')]:
        entries[f'data/{mod}/loot_tables/blocks/{block}.json'] = b'{"type":"minecraft:block","pools":[]}'
    # 4.2.1 ships an orphan recipe for an unregistered module.
    with zipfile.ZipFile(mods / 'MekanismWeapons-1.20.1-4.2.1.jar') as z:
        path = 'data/mekaweapons/recipes/module_arrowvelocity_unit.json'
        recipe = json.loads(z.read(path))
        recipe['conditions'] = [{'type':'forge:item_exists','item':recipe['result']['item']}]
        entries[path] = json.dumps(recipe).encode()
    with zipfile.ZipFile(mods / 'aehelpers_more-1.0.1.jar') as z:
        path = 'assets/aehelpers_more/ae2guide/ae2helpers/result_import_card.md'
        entries[path] = z.read(path).replace(b'ae2helpers:result_import_card', b'aehelpers_more:result_import_card')
    with zipfile.ZipFile(mods / 'ExtendedTerminal-1.20.1-15.1.1.jar') as z:
        for path in z.namelist():
            if '/terminals/' in path and path.endswith(('avaritianeo.md','extendedcrafting.md','re_avaritia.md')):
                entries[path] = z.read(path).replace(b'icon: avaritia:extreme_crafting_table', b'icon: extendedterminal:et_terminal').replace(b'icon: extendedcrafting:ultimate_table', b'icon: extendedterminal:et_terminal')
    recipes = json.loads(Path(__file__).with_name('survival.json').read_bytes())
    layouts = set()
    for result, (pattern, key) in recipes.items():
        assert len(pattern) == 3 and all(len(line) == 3 for line in pattern)
        assert set(''.join(pattern)) - {' '} == set(key)
        assert all(':' in item for item in key.values())
        layout = tuple(key.get(ch) for line in pattern for ch in line)
        assert layout not in layouts
        layouts.update((layout, tuple(key.get(c) for row in pattern for c in reversed(row))))
        name = 'survival/' + result.replace(':', '/')
        recipe = {
            'type': 'minecraft:crafting_shaped',
            'pattern': pattern,
            'key': {symbol: {'item': item} for symbol, item in key.items()},
            'result': {'item': result, 'count': 1},
        }
        unlock = {
            'parent': 'minecraft:recipes/root',
            'criteria': {'ingredient': {
                'trigger': 'minecraft:inventory_changed',
                'conditions': {'items': [{'items': [next(iter(key.values()))]}]},
            }},
            'requirements': [['ingredient']],
            'rewards': {'recipes': ['orbitdata:' + name]},
        }
        for folder, data in [('recipes', recipe), ('advancements/recipes', unlock)]:
            entries[f'data/orbitdata/{folder}/{name}.json'] = json.dumps(data).encode()


def shader_pack(pack):
    mods = pack / "mods"
    entries = {"pack.mcmeta": b'{"pack":{"pack_format":15,"description":"Orbit - Veil GLSL"}}'}
    # Intel requires matching varying locations. Keep the same GLSL source
    # on both sides of the fullscreen pass and avoid a mixed SPIR-V pipeline.
    base = 'assets/veil/pinwheel/shaders/program/'
    with zipfile.ZipFile(mods / 'Veil-forge-1.20.1-1.0.0.296-slim.jar') as veil:
        vertex = base + 'blit_screen.vsh'
        source = veil.read(vertex)
        assert source.count(b'layout(location = 0) out vec2 texCoord;') == 1
        entries[vertex] = source.replace(b'layout(location = 0) out', b'out')
        entries[base + 'blit_screen.json'] = b'{"vertex":"veil:blit_screen","fragment":"veil:blit_screen"}'
        compute = base + 'light/indirect_sphere.comp'
        entries[compute] = (b'#extension GL_ARB_shader_image_load_store : enable\n'
                            b'#extension GL_ARB_shading_language_420pack : enable\n' + veil.read(compute))


    # FA Extensions supplies a skin for a different baby mesh at the same path.
    # Reuse the matching skin from the pinned backport above FA in pack order.
    skin = 'assets/minecraft/textures/entity/villager/villager_baby.png'
    with zipfile.ZipFile(mods / 'tiny_takeover_backport-forge-1.20.1-1.8.4.jar') as tiny:
        entries[skin] = tiny.read(skin)

    with zipfile.ZipFile(pack / 'resourcepacks/Orbit-Veil.zip', 'w') as archive:
        for name, data in entries.items():
            info = zipfile.ZipInfo(name, (2026, 1, 1, 0, 0, 0))
            info.create_system = 3
            archive.writestr(info, data)

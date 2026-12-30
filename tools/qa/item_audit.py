"""Cross-check registered items against recipes and static acquisition sources.

Review candidates manually for mob drops, events, trades, machine outputs and
quest gates before adding a recipe. The full list includes technical items.
"""
import argparse
from collections import defaultdict
import gzip
import io
from pathlib import Path
import re
import zipfile


def scan(archive, sources):
    for name in archive.namelist():
        if name.endswith('.jar') and name.startswith('META-INF/'):
            with zipfile.ZipFile(io.BytesIO(archive.read(name))) as child:
                scan(child, sources)
        if not name.startswith('data/') or not name.endswith(('.json', '.nbt', '.mcfunction')):
            continue
        if not any(folder in name for folder in ('/loot_tables/', '/structures/', '/recipes/', '/functions/')):
            continue
        data = archive.read(name)
        if data.startswith(b'\x1f\x8b'):
            data = gzip.decompress(data)
        if '/recipes/' in name:
            if '/advancements/' in name:
                continue
            # Exclude ingredient references. Special machine recipes can also
            # have custom result formats, which require manual inspection.
            data = b' '.join(re.findall(
                rb'"(?:output|result|results)"\s*:\s*(?:\[\s*)?'
                rb'(?:\{[^{}]{0,160}?"(?:item|id)"\s*:\s*)?"([\w:]+)"', data))
        sources.update(item.decode() for item in re.findall(rb'[a-z0-9_]+:[a-z0-9_./]+', data))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('work', type=Path)
    parser.add_argument('--all', action='store_true', help='Include common block variants and vanilla items')
    args = parser.parse_args()
    evidence = args.work / 'fixture/evidence/readyru'
    items = set((evidence / 'items.txt').read_text().splitlines())
    sources = {line.split(' ')[1] for line in (evidence / 'recipes.txt').read_text().splitlines()}
    for file in (args.work / 'source/mods').glob('*.jar'):
        with zipfile.ZipFile(file) as archive:
            scan(archive, sources)

    common = re.compile('spawn_egg|_bucket|_template|_banner_pattern|_smithing|_pottery_sherd|'
                        '_boat|_ore$|_wall$|_leaves|_sapling|_sign$')
    candidates = defaultdict(list)
    for item in sorted(items - sources):
        namespace, path = item.split(':', 1)
        if args.all or (namespace != 'minecraft' and not common.search(path)):
            candidates[namespace].append(path)
    for namespace, entries in candidates.items():
        print(namespace, len(entries), *entries)


if __name__ == '__main__':
    main()

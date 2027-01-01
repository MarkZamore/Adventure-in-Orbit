"""Bind the reviewed Forge runtime's actual ModList output to the staged pack bytes."""

import argparse
import hashlib
import json
import re
from pathlib import Path, PurePosixPath
from urllib.parse import unquote
from zipfile import ZipFile
import io


FORGE = {"type": "forge", "version": "47.4.29"}
STEAM_FILE = "e4steam-forge-mc1.18.2-1.20.2-v0.3.8-lanmc-native-ui.2.jar"


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def read_rows(receipt):
    rows = {}
    for line in receipt.read_text(encoding="ascii").splitlines():
        mod_id, name, version, filename, owner = (bytes.fromhex(col).decode() for col in line.split("\t"))
        if mod_id in rows or not re.fullmatch(r"[a-z][a-z0-9_]{1,63}", mod_id) or not name or not version:
            raise ValueError(f"Invalid native inventory ID {mod_id}")
        rows[mod_id] = (name, version, filename, unquote(owner))
    if (rows["minecraft"][1] != "1.20.1" or rows["forge"][1] != FORGE["version"] or
            rows["e4steam"][2:] != (STEAM_FILE, f"mods/{STEAM_FILE}") or
            {"e4mc", "lanserverproperties"} & rows.keys()):
        raise ValueError("The actual runtime does not match the Steam candidate")
    return rows


def verified_jars(stage):
    jars = {p.relative_to(stage).as_posix(): digest(p) for p in (stage/'mods').glob('*.jar')}
    expected={r['path']:r['sha256'] for r in json.loads((Path(__file__).parent/'distribution-lock.json').read_bytes()) if r['path'].startswith('mods/')}
    if jars != expected:
        raise ValueError('Staged mods changed')
    return jars


def owner_source(stage, jars, filename, owner):
    if owner in jars and PurePosixPath(owner).name == filename:
        return owner, ()
    parts = re.split(r"#\d+!/", owner)
    if len(parts) < 2 or parts[0] not in jars or PurePosixPath(parts[-1]).name != filename:
        raise ValueError(f"The native owner of {filename} does not identify a shipped JAR")
    with ZipFile(stage / parts[0]) as parent:
        data = parent.read(parts[1])
    for path in parts[2:]:
        with ZipFile(io.BytesIO(data)) as archive:
            data = archive.read(path)
    with ZipFile(io.BytesIO(data)) as archive:
        if "META-INF/mods.toml" not in archive.namelist():
            raise ValueError(f"The selected nested JAR {filename} does not declare a Forge mod")
    return parts[0], parts[1:]


def build_inventory(stage, receipt):
    jars = verified_jars(stage)
    runtime = json.loads((Path(__file__).parents[1]/'library/runtime-sources.json').read_bytes())['sources']
    generated = {mid: r for r in runtime for mid in r['modIds']}
    mods = []
    for mod_id, (name, version, filename, owner) in sorted(read_rows(receipt).items()):
        if mod_id in ("minecraft", "forge", "e4steam"):
            continue
        if mod_id in generated:
            # RimuLib selects an embedded build before Forge discovers the mod.
            pin = generated[mod_id]
            cache = receipt.parents[2]/'Minecraft/Personal/Instances/Adventure in Orbit/.rimulib-cache'
            if filename != Path(pin['cachePath']).name or digest(cache/filename) != pin['sha256']:
                raise ValueError('Unexpected runtime JAR '+filename)
            source = next(k for k in jars if k.startswith('mods/rimulib-'))
            nested = ()
        else:
            source, nested = owner_source(stage, jars, filename, owner)
        row = {"id": mod_id, "name": name, "version": version, "source": source, "nativeSourceFile": filename}
        if nested:
            row["nativeNestedPaths"] = list(nested)
        mods.append(row)
    return {"schemaVersion": 1, "minecraftVersion": "1.20.1", "loader": FORGE,
            "upstreamLockSha256": digest(Path(__file__).parent / "distribution-lock.json"), "runtimeSources": {r["cachePath"]:r["sha256"] for r in runtime}, "sourceJars": jars, "mods": mods}


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('stage',type=Path)
    parser.add_argument('receipt',type=Path)
    args=parser.parse_args()
    file=Path(__file__).resolve().parents[1]/'library/loaded-mods.json'
    file.write_text(json.dumps(build_inventory(args.stage,args.receipt),ensure_ascii=False,indent=2)+'\n',encoding='utf8',newline='\n')

"""Rebuild from publisher originals and public pinned inputs, never floating versions."""
import argparse
import concurrent.futures
import hashlib
import json
import shutil
import subprocess
import sys
import urllib.request
from urllib.parse import quote
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]

def load(path):
    return json.loads((ROOT/path).read_bytes())

def pin(path):
    with path.open('rb') as stream:
        return {'sizeBytes':path.stat().st_size,'sha256':hashlib.file_digest(stream,'sha256').hexdigest()}

def export(row,inputs,out):
    path=out/row['path']
    if not path.resolve().is_relative_to(out) or path.parent.name not in ('mods','resourcepacks','shaderpacks'):
        raise ValueError(row['path'])
    path.parent.mkdir(parents=True,exist_ok=True)
    if not path.exists():
        source=inputs/path.name
        if not source.is_file():
            source=inputs/row['path']
        if source.is_file():
            shutil.copyfile(source,path)
        elif row.get('suppliedBy'):
            raise FileNotFoundError('Provide original publisher file: '+path.name)
        else:
            origin=row['origin']
            if origin=='curseforge':
                group,number=divmod(int(row['versionId']),1000)
                expected=f'https://mediafilez.forgecdn.net/files/{group}/{number}/'+quote(path.name)
            elif origin=='github':
                expected='https://github.com/kokkas56/'+row['project']+'/releases/download/'+row['version']+'/'+quote(path.name)
            elif origin=='maven':
                expected='https://maven.blamejared.com/foundry/veil/Veil-forge-1.20.1/'+row['version']+'/'+quote(path.name)
            else:
                prefix='https://cdn.modrinth.com/data/'+row['project']+'/versions/'+row['versionId']+'/'
                expected=row['url'] if row['url'].startswith(prefix) else None
            if not expected or row['url']!=expected:
                raise ValueError('Unexpected project URL')
            with urllib.request.urlopen(row['url'],timeout=90) as response, path.open('xb') as stream:
                shutil.copyfileobj(response,stream)
    if pin(path)!={'sizeBytes':row['sizeBytes'],'sha256':row['upstreamSha256']}:
        raise ValueError('Hash mismatch '+path.name)

if __name__=='__main__':
    parser=argparse.ArgumentParser()
    parser.add_argument('inputs',type=Path)
    parser.add_argument('libraries',type=Path)
    parser.add_argument('work',type=Path)
    parser.add_argument('--ffmpeg',type=Path,default=Path('ffmpeg'))
    args=parser.parse_args()
    work=args.work.resolve()
    out=work/'source'
    out.mkdir(parents=True,exist_ok=True)
    with concurrent.futures.ThreadPoolExecutor(4) as pool:
        list(pool.map(lambda row:export(row,args.inputs,out),load('upstream-lock.json')))
    for name in ['config','launcher']:
        shutil.copytree(ROOT/name,out/name,dirs_exist_ok=True)
    shutil.copyfile(ROOT/'portable-pack.json',out/'portable-pack.json')
    subprocess.run([sys.executable,'-B',ROOT/'tools/intro/build.py',args.libraries,
                    work/'intro',out/'mods/orbit-data-1.1.0.jar',args.inputs/'reimagined-intro-fabric-26.3-3.0.0-better-vanilla-logo.jar',args.ffmpeg],check=True)
    subprocess.run([sys.executable,'-B',ROOT/'tools/intro/video.py',args.inputs/'videointro-forge-1.20.1-1.0.1.jar',
                    args.inputs/'reimagined-intro-fabric-26.3-3.0.0-better-vanilla-logo.jar',args.ffmpeg,
                    work/'frames',out/'mods/videointro-forge-1.20.1-1.0.1-orbit.jar'],check=True)
    expected=load('tools/distribution-lock.json')
    if sorted([dict(path=p.relative_to(out).as_posix(),**pin(p)) for p in out.rglob('*') if p.is_file()],key=lambda r:r['path'])!=expected:
        raise ValueError('Unexpected, missing or changed distribution files')

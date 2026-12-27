"""Rebuild from publisher originals and public pinned inputs, never floating versions."""
import argparse
import concurrent.futures
import hashlib
import json
import shutil
import subprocess
import sys
import urllib.request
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
            if not row['url'].startswith('https://cdn.modrinth.com/data/'+row['project']+'/versions/'+row['versionId']+'/'):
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
                    work/'intro',out/'mods/orbitintro-1.0.0.jar'],check=True)
    expected=load('tools/distribution-lock.json')
    if sorted([dict(path=p.relative_to(out).as_posix(),**pin(p)) for p in out.rglob('*') if p.is_file()],key=lambda r:r['path'])!=expected:
        raise ValueError('Unexpected, missing or changed distribution files')

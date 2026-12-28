"""Adapt Cinematic Intro's media to the original Better Vanilla sequence."""
from pathlib import Path
import hashlib, zipfile, subprocess, argparse
p=argparse.ArgumentParser()
for n in ['player','intro','ffmpeg','work','out']:p.add_argument(n,type=Path)
args=p.parse_args()
def verify(path,sha):
    if hashlib.sha256(path.read_bytes()).hexdigest()!=sha:raise ValueError(path)
verify(args.player,'d79501b28aa8606da3f5697c650a4ad16d438a00aa34013de1eb0c4123b8d243')
verify(args.intro,'cf366522f2ca630408af886e949032c4aaa89d795b64b39848bdbc3f91f51cec')
args.work.mkdir(exist_ok=True,parents=True)
movie=args.work/'intro.mp4'
with zipfile.ZipFile(args.intro) as src:
    with subprocess.Popen([args.ffmpeg,'-loglevel','error','-y','-f','image2pipe','-framerate','25','-vcodec','mjpeg','-i','pipe:0','-vf','scale=1280:720:flags=lanczos','-an','-c:v','libx264','-threads','4','-pix_fmt','yuv420p','-profile:v','baseline','-bf','0','-crf','16','-movflags','+faststart',movie],stdin=subprocess.PIPE) as enc:
        for i in range(1,162):
            enc.stdin.write(src.read(f'assets/reimagined-intro/textures/intro/frame_{i:04d}.jpg'))
        enc.stdin.close()
        if enc.wait():raise RuntimeError('ffmpeg')
    media={'assets/videointro/video/intro.mp4':movie.read_bytes(),'assets/videointro/sounds/intro.ogg':src.read('assets/reimagined-intro/sounds/intro.ogg')}
    with zipfile.ZipFile(args.player) as player,zipfile.ZipFile(args.out,'w') as result:
        assert media.keys() <= set(player.namelist())
        for n in player.namelist():
            if n.endswith('/'):continue
            result.writestr(zipfile.ZipInfo(n,(2026,1,1,0,0,0)),media[n] if n in media else player.read(n),compress_type=zipfile.ZIP_DEFLATED)
        result.writestr(zipfile.ZipInfo('LICENSE_Reimagined Intro',(2026,1,1,0,0,0)),src.read('LICENSE_Reimagined Intro'))
print(hashlib.sha256(args.out.read_bytes()).hexdigest())

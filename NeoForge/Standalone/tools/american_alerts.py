"""Generate original radio cues with FFmpeg's local Flite voice."""
import subprocess,json
from pathlib import Path
root=Path('resources/assets/flightblocks')
registry=root/'sounds.json'
original=registry.read_text()
sounds=json.loads(original)
entries=[]
for key,words in dict(attack='Radar lock',decoy='Flares. Flares.',engine='Engine fire',fuel='Bingo fuel',g_limit='Over G',hot='Overheat',pull_up='Pull up. Pull up.',sink_rate='Sink rate',threat='Missile. Missile.',too_low_gear='Too low. Gear.').items():
    name='us_'+key
    subprocess.run(['ffmpeg','-loglevel','error','-y','-f','lavfi','-i','flite=voice=slt:text='+words,
        '-af','silenceremove=start_periods=1:start_threshold=-52dB,highpass=f=340,lowpass=f=3600,acompressor=threshold=0.06:ratio=4:makeup=2,alimiter=limit=0.91,aresample=44100',
        '-ac','1','-c:a','libvorbis','-q:a','5',root/'sounds'/(name+'.ogg')],check=True)
    if name not in sounds:
        entries.append('  "'+name+'": {"sounds":["flightblocks:'+name+'"]},')
if entries:
    registry.write_text(original.replace('{\n','{\n'+'\n'.join(entries)+'\n',1))

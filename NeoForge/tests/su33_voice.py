"""Check the voice pack in a built JAR, including the two cockpit alerts."""
import json, sys, zipfile

with zipfile.ZipFile(sys.argv[1]) as jar:
    root = 'assets/flightblocks/'
    sounds = json.loads(jar.read(root+'sounds.json'))
    captions = [json.loads(jar.read(root+'lang/'+lang+'.json')) for lang in ('ru_ru','en_us')]
    for event, clip in dict(too_low_terrain='low', too_low_gear='gear', terrain='height',
                            terrain_ahead='close', sink_rate='low', pull_up='climb',
                            incoming='incoming', lock='lock').items():
        key = 'su_33_'+event
        assert sounds[key]['sounds'] == ['flightblocks:su_33_'+clip]
        assert all(lang['voice.flightblocks.'+key] for lang in captions)
        data = jar.read(root+'sounds/su_33_'+clip+'.ogg')
        assert data.startswith(b'OggS') and b'vorbis' in data[:100]

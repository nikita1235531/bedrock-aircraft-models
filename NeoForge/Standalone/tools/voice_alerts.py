"""Generate RU and UA radio warnings with Piper 1.5+, NumPy, SciPy and FFmpeg.
Pass the directory containing the two .onnx models and their .onnx.json files.
"""
from pathlib import Path
import subprocess
import sys

import numpy as np
from piper_tts import PiperVoice, SynthesisConfig
from scipy.signal import butter, sosfilt

PACKS = {
    'ru': ('ru_RU-natasha-medium', {
        'attack': 'Захват радаром!',
        'threat': 'Внимание, пуск ракеты!',
        'decoy': 'Отстрел ловушек!',
        'g_limit': 'Перегрузка!',
        'engine': 'Пожар двигателя!',
        'hot': 'Перегрев!',
        'fuel': 'Мало топлива!',
        'pull_up': 'Тяни вверх!',
        'sink_rate': 'Опасное снижение!',
        'too_low_gear': 'Выпусти шасси!',
    }),
    'ua': ('uk_UA-lada-medium', {
        'attack': 'Захоплення радаром!',
        'threat': 'Увага, пуск ракети!',
        'decoy': 'Відстріл пасток!',
        'g_limit': 'Перевантаження!',
        'engine': 'Пожежа двигуна!',
        'hot': 'Перегрів!',
        'fuel': 'Мало пального!',
        'pull_up': 'Тягни вгору!',
        'sink_rate': 'Небезпечне зниження!',
        'too_low_gear': 'Випусти шасі!',
    })
}


def generate(models):
    root = Path('resources/assets/flightblocks/sounds')
    for prefix, (name, lines) in PACKS.items():
        voice = PiperVoice.load(models / (name+'.onnx'))
        rate = voice.config.sample_rate
        band = butter(3, [260, 4400], fs=rate, btype='bandpass', output='sos')
        for cue, text in lines.items():
            config = SynthesisConfig(length_scale=.94, noise_scale=.4, noise_w_scale=.25)
            samples = np.concatenate([c.audio_float_array for c in voice.synthesize(text, config)])
            start, end = np.flatnonzero(abs(samples) > .008)[[0,-1]]
            samples = samples[max(0,start-rate//40):end+rate//18]
            x = sosfilt(band, samples)
            x = .80*np.tanh(x*.22/max(.001,x.std()))
            # Keep each line inside the radio scheduler's slot.
            limit = {'attack': 1.34, 'g_limit': 1.54, 'threat': 2.2, 'decoy': 2.2}.get(cue, 1.88)
            tempo = max(1.,len(x)/rate/limit)
            key = prefix+'_'+cue
            subprocess.run(['ffmpeg','-loglevel','error','-y','-f','f32le','-ar',str(rate),
                            '-ac','1','-i','-','-af',f'atempo={tempo:.4f},afade=t=in:d=0.004',
                            '-c:a','libvorbis','-q:a','5',str(root/(key+'.ogg'))],
                           input=x.astype('<f4').tobytes(),check=True)
            print(key,round(len(x)/rate,2),round(tempo,2),flush=True)


if __name__ == '__main__':
    generate(Path(sys.argv[1]))

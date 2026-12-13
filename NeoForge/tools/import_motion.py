"""Repackage the supplied AMW 1.0.5 Minecraft movement component, without its mod entrypoint."""
from pathlib import Path
import sys,zipfile,hashlib
base=Path(__file__).resolve().parents[1]
src=Path(sys.argv[1])
assert hashlib.sha256(src.read_bytes()).hexdigest()=='2a400c54c695cccf6898ba9407eabc36facd12b9361123f2a17941d9ec9adcbb'
old=b'ru/player/cruisemissiles/missile'
new=b'flightblocks/compat/amw/movement'
assert len(new)==len(old)
with zipfile.ZipFile(src) as z:
 data=z.read(old.decode()+'/MountedReleaseFlight.class').replace(old,new)
 assert b'ru/player/' not in data
 dest=base/'resources'/new.decode()/'MountedReleaseFlight.class'
 dest.parent.mkdir(parents=True,exist_ok=True)
 dest.write_bytes(data)

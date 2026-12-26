"""Create and verify an offline backup. Never rewrite a world in place."""
from datetime import datetime, timezone
from pathlib import Path
import argparse
import os
import zipfile

def backup(world):
    world = world.resolve(strict=True)
    if not (world / 'level.dat').is_file():
        raise ValueError('Expected a Minecraft world with level.dat')
    lock = world / 'session.lock'
    stamp = datetime.now(timezone.utc).strftime('%Y%m%d-%H%M%S-%f')
    archive = world.parent / (world.name + '-before-0150-' + stamp + '.zip')
    with lock.open('a+b') as handle:
        if os.name == 'nt':
            import msvcrt
            handle.seek(0)
            msvcrt.locking(handle.fileno(), msvcrt.LK_NBLCK, 1)
        else:
            import fcntl
            fcntl.lockf(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
        with zipfile.ZipFile(archive, 'x', zipfile.ZIP_DEFLATED, allowZip64=True) as out:
            for path in world.rglob('*'):
                if path.is_symlink():
                    raise ValueError('Linked world data requires a manual backup')
                if path.is_file() and path != lock:
                    out.write(path, path.relative_to(world))
        with zipfile.ZipFile(archive) as check:
            if check.testzip() is not None or 'level.dat' not in check.namelist():
                raise RuntimeError('Backup verification failed')
    return archive

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('world', type=Path)
    print(backup(parser.parse_args().world))

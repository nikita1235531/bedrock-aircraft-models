"""Prepare an isolated Minecraft test server. Requires Java 21 and Python 3.9+."""
from hashlib import sha256
from pathlib import Path
import os
import shutil
import subprocess
import urllib.request

ROOT = Path(__file__).resolve().parent
SERVER = ROOT / "test-server"
FLIGHT = "FlightBlocks-Standalone-0.9.41.jar"
CAMPAIGN = "FlightBlocks-Campaign-0.3.5.jar"
BASE = "https://raw.githubusercontent.com/nikita1235531/bedrock-aircraft-models/c67d3149436de8c086f9f9ff1a8bf0ab436febd1/NeoForge/Standalone/"
FILES = [
    ("installer.jar", "https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.267/neoforge-21.1.267-installer.jar",
     "25bbe66e82205abeccdfd23bdac61e6a8e9ff1333885f3c9f31d392a5ec97e60"),
    ("mods/"+FLIGHT, BASE+FLIGHT, "82979879de64e99bfe6917e81cd0a92f1026561f47782b1dddb6838eae34ae71"),
    ("mods/create-1.21.1-6.0.10.jar", "https://cdn.modrinth.com/data/LNytGWDc/versions/UjX6dr61/create-1.21.1-6.0.10.jar",
     "ef87fe5709f1ba1f5b8bb20a2925b5afb4669e178fd6d8bf10c167759eefe37a"),
    ("mods/geckolib-neoforge-1.21.1-4.9.4.jar", "https://cdn.modrinth.com/data/8BmcQJ2H/versions/nxAPSFAR/geckolib-neoforge-1.21.1-4.9.4.jar",
     "5f5d93386b6a660439a77c5cfda67b47a957864a3a6462a015bcc8402bfbb5b3"),
]


def obtain(relative, url, expected):
    target = SERVER / relative
    if not target.exists():
        temp = target.with_suffix(".part")
        candidate = ROOT.parent / "NeoForge" / "Standalone" / FLIGHT
        if (ROOT / FLIGHT).is_file():
            candidate = ROOT / FLIGHT
        if target.name == FLIGHT and candidate.exists():
            shutil.copyfile(candidate, temp)
        else:
            print("Загрузка", target.name, flush=True)
            with urllib.request.urlopen(url, timeout=180) as src, temp.open("wb") as dst:
                shutil.copyfileobj(src, dst)
    else:
        temp = target
    if sha256(temp.read_bytes()).hexdigest() != expected:
        raise ValueError(f"SHA-256 не совпадает • {temp}")
    if temp != target:
        temp.rename(target)


def main():
    if not (ROOT / CAMPAIGN).exists():
        raise FileNotFoundError(f"Положите {CAMPAIGN} рядом с этим скриптом")
    if SERVER.exists() and not (SERVER / ".campaign-test").is_file():
        raise FileExistsError("Папка test-server уже занята. Распакуйте в новую папку.")
    if (SERVER / "watershed" / "level.dat").exists():
        raise FileExistsError("Тестовый мир уже создан. Установка остановлена.")
    (SERVER / "mods").mkdir(parents=True, exist_ok=True)
    (SERVER / ".campaign-test").touch()
    for entry in FILES:
        obtain(*entry)
    shutil.copyfile(ROOT / CAMPAIGN, SERVER / "mods" / CAMPAIGN)
    subprocess.run(["java", "-jar", "installer.jar", "--installServer"], cwd=SERVER, check=True)
    props = SERVER / "server.properties"
    if not props.exists():
        props.write_text("level-name=watershed\nlevel-type=fb_campaign:watershed\ngenerate-structures=false\nserver-ip=127.0.0.1\nserver-port=25565\n"
                         "online-mode=true\npvp=true\nmax-players=8\nview-distance=8\n"
                         "simulation-distance=6\nspawn-protection=0\ngamemode=survival\n"
                         "motd=Flight Blocks | Watershed Test\n", encoding="ascii")
    run = "run.bat nogui" if os.name == "nt" else "sh run.sh nogui"
    print(f"Готово. Перейдите в {SERVER} и выполните {run}. Соглашение EULA принимается отдельно.")


if __name__ == "__main__":
    main()

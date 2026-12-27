#!/usr/bin/env python3
"""Starts a real client (no Gradle, no class folders) with the jars of a mods folder, like a launcher does:
    DISPLAY=:95 python3 tools/fresh_client.py <game folder> <player name> [host:port]

Puts together the class path from Loom's cache and the Fabric loader profile; libraries go to <game folder>/../libraries and are loaded once.
Two clients: two game folders, two names, two displays. Needs one earlier build in fabric/ and the server in offline mode (skill server-tests).
"""
import concurrent.futures
import json
import os
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
GRADLE = Path.home() / '.gradle'


def main(folder, name, server=None):
    props = dict(line.split('=', 1) for line in (ROOT / 'fabric/gradle.properties').read_text().splitlines() if '=' in line and line[0] != '#')
    mc, loader = props['minecraft_version'], props['fabric_loader_version']
    cache = GRADLE / f'caches/fabric-loom/{mc}'
    vanilla = json.loads((cache / 'mojang_minecraft_info.json').read_text())
    with urllib.request.urlopen(f'https://meta.fabricmc.net/v2/versions/loader/{mc}/{loader}/profile/json') as r:
        fabric = json.load(r)

    jars = []
    for lib in fabric['libraries']:
        group, artifact, version = lib['name'].split(':')
        path = f"{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}.jar"
        jars.append((path, lib['url'] + path))
    for lib in vanilla['libraries']:
        systems = [rule['os'].get('name') for rule in lib.get('rules', []) if 'os' in rule]
        if 'artifact' in lib.get('downloads', {}) and (not systems or 'linux' in systems):
            jars.append((lib['downloads']['artifact']['path'], lib['downloads']['artifact']['url']))

    game = Path(folder).resolve()
    natives = game / 'natives'
    natives.mkdir(parents=True, exist_ok=True)

    def fetch(jar):
        target = game.parent / 'libraries' / jar[0]
        if not target.exists():
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(urllib.request.urlopen(jar[1]).read())
        return str(target)
    with concurrent.futures.ThreadPoolExecutor(12) as pool:
        class_path = [*pool.map(fetch, jars), str(cache / 'minecraft-client.jar')]

    if not (game / 'options.txt').exists():
        (game / 'options.txt').write_text('onboardAccessibility:false\nskipMultiplayerWarning:true\ntutorialStep:none\npauseOnLostFocus:false\n'
                                          'renderDistance:4\nguiScale:2\nmaxFps:30\n')
    java = next((GRADLE / 'jdks').glob('*25*/bin/java'))
    index = next((GRADLE / 'caches/fabric-loom/assets/indexes').glob(f'{mc}-*.json')).stem
    command = [str(java), '-Xmx1500M', '-XX:StackShadowPages=32', '--enable-native-access=ALL-UNNAMED', '--add-exports', 'java.base/jdk.internal.misc=ALL-UNNAMED',
               f'-Djava.library.path={natives}', f'-Dorg.lwjgl.system.SharedLibraryExtractPath={natives}', '-DFabricMcEmu= net.minecraft.client.main.Main ',
               '-cp', ':'.join(class_path), fabric['mainClass'], '--username', name, '--version', mc, '--gameDir', str(game),
               '--assetsDir', str(GRADLE / 'caches/fabric-loom/assets'), '--assetIndex', index, '--uuid', name.encode().hex().zfill(32)[-32:],
               '--accessToken', '0', '--width', '1280', '--height', '720']
    if server:
        command += ['--quickPlayMultiplayer', server]
    os.chdir(game)
    os.execve(str(java), command, {**os.environ, 'LIBGL_ALWAYS_SOFTWARE': '1', 'SDL_VIDEO_FORCE_EGL': '1'})


if __name__ == '__main__':
    if len(sys.argv) not in (3, 4):
        sys.exit(__doc__)
    main(*sys.argv[1:])

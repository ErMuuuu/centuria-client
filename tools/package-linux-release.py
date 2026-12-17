#!/usr/bin/env python3
"""Allowlisted Linux portable release. Never copy home data or the workspace."""
import hashlib
import json
import os
from pathlib import Path
import platform
import shutil
import subprocess
import tarfile
import time
import zipfile

ROOT = Path(__file__).resolve().parent.parent
BUILD = ROOT / 'launcher/build'


def digest(path):
    with path.open('rb') as stream:
        checksum = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            checksum.update(chunk)
        return checksum.hexdigest()


def validate_image(app):
    for relative in ['bin/Centuria Launcher', 'lib/runtime/bin/java', 'lib/runtime/legal',
                     'lib/app/Centuria Launcher.cfg', 'licenses/THIRD-PARTY-NOTICES.txt']:
        if not (app / relative).exists():
            raise ValueError('Missing app-image component: ' + relative)
    current = BUILD / 'install/launcher/lib'
    jars = list(current.glob('*.jar'))
    if not jars:
        raise ValueError('Missing current installDist libraries')
    for jar in jars:
        target = app / 'lib/app' / jar.name
        if not target.is_file() or digest(jar) != digest(target):
            raise ValueError('Stale or missing packaged library: ' + jar.name)
    for jar in (app / 'lib/app').glob('javafx-*.jar'):
        if jar.stem.endswith(('win', 'mac', 'aarch64')):
            raise ValueError('Unexpected JavaFX platform: ' + jar.name)
    launchers = list((app / 'lib/app').glob('launcher-*.jar'))
    if len(launchers) != 1:
        raise ValueError('Expected exactly one launcher JAR')
    with zipfile.ZipFile(launchers[0]) as archive:
        names = set(archive.namelist())
        required = {'legal/PRIVACY.md', 'legal/TERMS.md', 'legal/LICENSE.txt',
                    'images/skins/centuria-default.png', 'images/home/centuria-horizon.png'}
        if not required <= names or {'images/skins/steve.png', 'images/home/minecraft-panorama.png'} & names:
            raise ValueError('Missing current legal/original assets, or stock game artwork found')
        for name in ['centuria-logo-light.png', 'centuria-logo-dark.png']:
            if archive.read('images/' + name) != (ROOT / 'launcher/src/main/resources/images' / name).read_bytes():
                raise ValueError('Stale logo artwork')
        for name in ['PRIVACY.md', 'TERMS.md']:
            if archive.read('legal/' + name) != (ROOT / 'docs/legal' / name).read_bytes():
                raise ValueError('Stale legal document')


def main():
    if platform.system() != 'Linux' or platform.machine() != 'x86_64':
        raise SystemExit('Build this package on Linux x86_64.')
    candidates = [p / 'Centuria Launcher' for p in BUILD.glob('jpackage*')
                  if (p / 'Centuria Launcher/bin/Centuria Launcher').is_file()]
    if not candidates:
        raise SystemExit('Run tools/build-linux.sh first.')
    source = max(candidates, key=lambda p: p.parent.stat().st_mtime)
    validate_image(source)
    cfg = (source / 'lib/app/Centuria Launcher.cfg').read_text()
    version = next((line.split('=', 2)[2] for line in cfg.splitlines()
                    if line.startswith('java-options=-Djpackage.app-version=')), '')
    if not __import__('re').fullmatch(r'\d+\.\d+\.\d+', version):
        raise ValueError('Missing or invalid packaged version')
    name = f'Centuria-Client-{version}-linux-x86_64'
    release = ROOT / 'release'
    release.mkdir(exist_ok=True)
    staging = BUILD / name
    if staging.exists():
        staging = BUILD / (name + '-' + time.strftime('%Y%m%d-%H%M%S'))
    if staging.exists():
        raise ValueError('Release staging already exists')
    staging.mkdir()
    shutil.copytree(source, staging / 'app', symlinks=True)
    shutil.copy2(ROOT / 'launcher/src/main/resources/images/centuria-logo.png', staging / 'centuria.png')
    shutil.copy2(ROOT / 'LICENSE', staging / 'LICENSE')
    shutil.copytree(ROOT / 'docs/legal', staging / 'legal')
    shutil.copy2(ROOT / 'tools/install-packaged-linux-desktop.sh', staging / 'Install-Shortcuts.sh')
    start = staging / 'Centuria-Client.sh'
    start.write_text('#!/usr/bin/env bash\nset -euo pipefail\n'
                     'root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)\n'
                     'exec env -u _JPACKAGE_LAUNCHER -u LD_LIBRARY_PATH "$root/app/bin/Centuria Launcher" "$@"\n')
    start.chmod(0o755)
    (staging / 'Install-Shortcuts.sh').chmod(0o755)
    commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    (staging / 'README.txt').write_text(
        'CENTURIA CLIENT - Linux x86_64\n\n'
        'Extract the entire archive and run: bash ./Centuria-Client.sh\n'
        'First launch registers the application menu entry; for desktop shortcuts: bash ./Install-Shortcuts.sh\n'
        'Keep the entire folder together; rerun shortcut installation after moving it.\n'
        'Java is bundled. No sudo is needed. The shortcut helper requires python3.\n'
        'System dependencies: GTK 3, X11/XWayland, OpenGL drivers, libsecret and a running\n'
        'Secret Service keyring. CachyOS/Hyprland and Ubuntu CI startup were checked;\n'
        'other distributions, graphics drivers and all mod/version combinations are not certified.\n'
        'Data is stored in ~/.centuria and sessions in the OS keyring.\n'
        'Deleting this application does not remove worlds/packs or other user data.\n'
        'Use your own licensed Microsoft/Minecraft Java account. Initial downloads need internet.\n'
        'No Minecraft game downloads, personal accounts, logs, local tests or backups are included.\n'
        'Licenses: LICENSE, legal/, app/licenses/ and app/lib/runtime/legal/.\n'
        'Matching Temurin/OpenJFX/MinecraftAuth source archives accompany this release.\n'
        'Their unmodified library JARs remain separately replaceable under app/lib/app/.\n'
        'Not an official Minecraft product; not approved by Mojang or Microsoft.\n'
        'Source: https://github.com/ErMuuuu/centuria-client/tree/' + commit + '\n')
    metadata = {'product': 'Centuria Client', 'version': version, 'platform': 'linux-x86_64',
                'commit': commit, 'bundled_java': True, 'personal_data_included': False}
    (staging / 'release-info.json').write_text(json.dumps(metadata, indent=2) + '\n')
    blocked = {'accounts.json', 'microsoft-accounts.json', 'settings.json', 'modpacks.json',
               'profiles.json', 'credentials.json', '.env', 'latest.log', 'launcher.log', 'app.db'}
    blocked_dirs = {'.git', '.gradle', '.codex', '.local-backups', 'verification', 'saves',
                    'auth-sessions', 'vault', 'skin-history', 'logs', 'crash-reports', 'keyrings'}
    files = []
    for path in sorted(staging.rglob('*')):
        relative = path.relative_to(staging)
        if path.is_symlink() and not path.resolve().is_relative_to(staging.resolve()):
            raise ValueError('External symlink in app image')
        if path.name.lower() in blocked or blocked_dirs & set(relative.parts):
            raise ValueError('Private/generated data: ' + str(relative))
        if path.is_file():
            files.append((relative.as_posix(), digest(path)))
    (staging / 'FILES.sha256').write_text(''.join(f'{value}  {path}\n' for path, value in files))
    archive = release / (name + '.tar.gz')
    if archive.exists():
        raise ValueError('Refusing to overwrite existing release: ' + str(archive))
    def normalize(info):
        info.uid = info.gid = 0
        info.uname = info.gname = ''
        return info
    with tarfile.open(archive, 'w:gz', compresslevel=6) as output:
        output.add(staging, arcname=name, filter=normalize)
    (release / (archive.name + '.sha256')).write_text(digest(archive) + '  ' + archive.name + '\n')
    print('Validated Linux release:', archive)
    print('Source commit:', commit)


if __name__ == '__main__':
    main()

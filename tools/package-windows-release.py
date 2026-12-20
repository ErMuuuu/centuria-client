#!/usr/bin/env python3
"""Allowlisted Windows portable release. Never copy a workspace or user-data directory."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess
import sys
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
    required = ['Centuria Launcher.exe', 'runtime/bin/java.exe', 'runtime/legal',
                'app/Centuria Launcher.cfg', 'licenses/THIRD-PARTY-NOTICES.txt']
    for name in required:
        if not (app / name).exists():
            raise ValueError('Missing app-image component: ' + name)
    current = BUILD / 'install/launcher/lib'
    for jar in current.glob('*.jar'):
        if not (app / 'app' / jar.name).is_file() or digest(jar) != digest(app / 'app' / jar.name):
            raise ValueError('Stale or missing packaged library: ' + jar.name)
    launchers = list((app / 'app').glob('launcher-*.jar'))
    if len(launchers) != 1:
        raise ValueError('Expected exactly one launcher JAR')
    with zipfile.ZipFile(launchers[0]) as archive:
        names = set(archive.namelist())
        required_resources = {'legal/PRIVACY.md', 'legal/TERMS.md', 'legal/LICENSE.txt',
                              'images/centuria-logo-light.png', 'images/centuria-logo-dark.png',
                              'images/skins/centuria-default.png', 'images/home/centuria-horizon.png'}
        if not required_resources <= names:
            raise ValueError('Missing legal documents or current artwork')
        if {'images/skins/steve.png', 'images/home/minecraft-panorama.png'} & names:
            raise ValueError('Stock game artwork must not enter this release')
        for name in ['centuria-logo-light.png', 'centuria-logo-dark.png']:
            if archive.read('images/' + name) != (ROOT / 'launcher/src/main/resources/images' / name).read_bytes():
                raise ValueError('Stale brand artwork')
    for jar in (app / 'app').glob('javafx-*-*.jar'):
        if jar.stem.endswith(('linux', 'mac', 'aarch64')):
            raise ValueError('Non-Windows JavaFX library: ' + jar.name)
    blocked = {'accounts.json', 'microsoft-accounts.json', 'settings.json', 'modpacks.json',
               'profiles.json', 'credentials.json', 'latest.log', 'launcher.log', '.env'}
    blocked_dirs = {'.git', '.gradle', '.codex', '.local-backups', 'verification', 'saves',
                    'auth-sessions', 'vault', 'skin-history', 'logs', 'crash-reports'}
    for path in app.rglob('*'):
        if path.is_symlink():
            raise ValueError('Unexpected symlink in Windows app image')
        relative = path.relative_to(app)
        if path.name.lower() in blocked or blocked_dirs & set(relative.parts):
            raise ValueError('Private/generated data in app image: ' + str(relative))


def make_zip(folder, output):
    if output.exists():
        raise ValueError('Refusing to overwrite existing release: ' + str(output))
    with zipfile.ZipFile(output, 'w', zipfile.ZIP_DEFLATED, compresslevel=6) as archive:
        for path in sorted(folder.rglob('*')):
            if path.is_file():
                archive.write(path, folder.name + '/' + path.relative_to(folder).as_posix())


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--version', default='1.3.1')
    args = parser.parse_args()
    if sys.platform != 'win32':
        raise SystemExit('Build and validate the Windows image on Windows.')
    if not re.fullmatch(r'\d+\.\d+\.\d+', args.version):
        raise SystemExit('Invalid app version')
    candidates = [p / 'Centuria Launcher' for p in BUILD.glob('jpackage*')
                  if (p / 'Centuria Launcher/Centuria Launcher.exe').is_file()]
    if not candidates:
        raise SystemExit('Run tools/build-windows.ps1 first.')
    app = max(candidates, key=lambda p: p.parent.stat().st_mtime)
    validate_image(app)
    sources = BUILD / 'redistribution-sources'
    manifest = json.loads((sources / 'sources-manifest.json').read_text())
    if len(manifest) != 3:
        raise ValueError('Missing corresponding runtime/library source archives')
    for entry in manifest:
        if digest(sources / entry['file']) != entry['sha256']:
            raise ValueError('Source archive checksum mismatch')
    commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    out = ROOT / 'release'
    out.mkdir(exist_ok=True)
    name = f'Centuria-Client-{args.version}-windows-x86_64'
    staging = BUILD / name
    if staging.exists():
        raise ValueError('A staged release already exists; use a clean build directory.')
    staging.mkdir()
    shutil.copytree(app, staging / 'app')
    shutil.copy2(ROOT / 'LICENSE', staging / 'LICENSE')
    shutil.copytree(ROOT / 'docs/legal', staging / 'legal')
    shutil.copy2(ROOT / 'tools/install-packaged-windows-shortcuts.ps1', staging / 'Install-Shortcuts.ps1')
    (staging / 'Install-Shortcuts.cmd').write_text(
        '@echo off\nsetlocal\npowershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0Install-Shortcuts.ps1" %*\n'
        'if errorlevel 1 pause\n', encoding='utf-8')
    (staging / 'Start-Centuria.cmd').write_text(
        '@echo off\nsetlocal\ncd /d "%~dp0"\nset "_JPACKAGE_LAUNCHER="\n'
        'start "" "%~dp0app\\Centuria Launcher.exe" %*\n', encoding='utf-8')
    (staging / 'README.txt').write_text(
        'CENTURIA CLIENT - WINDOWS x64 (development preview)\n\n'
        'Extract the entire ZIP to a permanent folder. Double-click Start-Centuria.cmd\n'
        'or app/Centuria Launcher.exe. Keep the complete app directory together.\n'
        'Windows 10/11 x64 required. Java is bundled; administrator rights are not required.\n'
        'The first launch adds Centuria to your Start menu. Run Install-Shortcuts.cmd for a desktop shortcut too.\n'
        'Pin Centuria Client from the Start menu to your taskbar. Rerun the helper after moving the folder.\n'
        'This build is unsigned. Publisher: Er_Mu1; support: erimu5460@gmail.com.\n'
        'No Minecraft files, accounts, tokens, worlds or developer caches are included.\n'
        'Sign in with your own licensed Java Edition account; initial downloads require internet.\n'
        'Data defaults to %APPDATA%/.centuria; sessions use current-user Windows DPAPI encryption.\n'
        'Removing this application directory does not delete your game/account data.\n'
        'Not every loader/version/mod combination has been tested in a real game session.\n'
        'Not an official Minecraft product; not approved by Mojang or Microsoft.\n\n'
        'Licenses: LICENSE, legal/, app/licenses/ and app/runtime/legal/.\n'
        'Matching GPL/LGPL source archives are supplied as the separate -sources.zip release asset.\n'
        'Unmodified third-party JARs are separate and replaceable in app/app/.\n'
        'Centuria source: https://github.com/ErMuuuu/centuria-client/tree/' + commit + '\n', encoding='utf-8')
    (staging / 'release-info.json').write_text(json.dumps({
        'product': 'Centuria Client', 'version': args.version, 'platform': 'windows-x86_64',
        'commit': commit, 'development_preview': True, 'bundled_java': True,
        'personal_data_included': False, 'signed': False,
    }, indent=2) + '\n')
    binary = out / (name + '.zip')
    source_zip = out / (name + '-sources.zip')
    make_zip(staging, binary)
    make_zip(sources, source_zip)
    (out / 'SHA256SUMS.txt').write_text(''.join(digest(p) + '  ' + p.name + '\n' for p in [binary, source_zip]))
    print('Validated Windows release:', binary)
    print('Matching source archives:', source_zip)


if __name__ == '__main__':
    main()

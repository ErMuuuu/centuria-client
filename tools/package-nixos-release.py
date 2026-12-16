#!/usr/bin/env python3
"""Add a pinned Nix FHS runtime to the already verified, allowlisted Linux image."""
import argparse
import hashlib
import importlib.util
import json
from pathlib import Path
import re
import shutil
import subprocess
import tarfile

ROOT = Path(__file__).resolve().parent.parent
BUILD = ROOT / 'launcher/build'
RUNTIME_FILES = ('flake.nix', 'flake.lock', 'runtime.nix', 'run.sh', 'run-in-fhs.sh', 'module.nix')


def digest(path):
    checksum = hashlib.sha256()
    with path.open('rb') as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            checksum.update(chunk)
    return checksum.hexdigest()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--version', default='1.0.2')
    args = parser.parse_args()
    if not re.fullmatch(r'\d+\.\d+\.\d+', args.version):
        raise ValueError('Invalid application version')
    source = BUILD / f'Centuria-Client-{args.version}-linux-x86_64'
    info = json.loads((source / 'release-info.json').read_text())
    commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip()
    if (info['version'] != args.version or info['commit'] != commit
            or info['platform'] != 'linux-x86_64' or info['personal_data_included']):
        raise ValueError('Linux staging does not match this version/source')
    spec = importlib.util.spec_from_file_location('linux_packager', ROOT / 'tools/package-linux-release.py')
    linux_packager = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(linux_packager)
    linux_packager.validate_image(source / 'app')
    for line in (source / 'FILES.sha256').read_text().splitlines():
        expected, relative = line.split('  ', 1)
        file = source / relative
        if not file.resolve().is_relative_to(source.resolve()) or digest(file) != expected:
            raise ValueError('Linux staged-file checksum mismatch')
    for file in source.rglob('*'):
        if file.is_symlink() and not file.resolve().is_relative_to(source.resolve()):
            raise ValueError('External symlink in Linux staging')
    for name in RUNTIME_FILES:
        if not (ROOT / 'nixos' / name).is_file():
            raise ValueError('Missing NixOS runtime component: ' + name)
    lock = json.loads((ROOT / 'nixos/flake.lock').read_text())
    if not lock['nodes']['nixpkgs']['locked'].get('narHash', '').startswith('sha256-'):
        raise ValueError('Nixpkgs must be content-pinned')
    name = f'Centuria-Client-{args.version}-nixos-x86_64'
    staging = BUILD / name
    archive = ROOT / 'release' / (name + '.tar.gz')
    if staging.exists() or archive.exists():
        raise ValueError('Refusing to overwrite an existing NixOS candidate')
    shutil.copytree(source, staging, symlinks=True)
    (staging / 'nixos').mkdir()
    for filename in RUNTIME_FILES:
        shutil.copy2(ROOT / 'nixos' / filename, staging / 'nixos' / filename)
    shutil.copy2(ROOT / 'tools/start-packaged-nixos.sh', staging / 'Centuria-Client.sh')
    (staging / 'Centuria-Client.sh').chmod(0o755)
    info.update(platform='nixos-x86_64', runtime_type='nix-fhs', nixpkgs=lock['nodes']['nixpkgs']['locked'])
    (staging / 'release-info.json').write_text(json.dumps(info, indent=2) + '\n')
    (staging / 'README.txt').write_text(
        'CENTURIA CLIENT - NixOS x86_64\n\n'
        'Extract the entire archive to a permanent folder. Start with:\n'
        '  bash ./Centuria-Client.sh\n'
        'Check bundled Java and native linkage without opening the UI:\n'
        '  bash ./Centuria-Client.sh --check\n'
        'Install user application-menu/desktop shortcuts through the Nix runtime:\n'
        '  bash ./Centuria-Client.sh --install-shortcuts\n\n'
        'Nix resolves the pinned nixos/flake.lock dependencies on first run.\n'
        'The launcher and its downloaded Java/game children run in one FHS environment.\n'
        'Only the small nixos/ directory is a flake source; app/user data stays outside the store.\n'
        'No sudo, nix-ld, system library symlinks or automatic OS configuration changes are used.\n'
        'Keep XWayland, graphics drivers and an unlocked Secret Service provider enabled.\n'
        'The runtime is a compatibility environment, not a security sandbox for untrusted mods.\n'
        'Java is bundled; game/Java downloads still require internet.\n'
        'Accounts and game data remain under ~/.centuria and the OS keyring.\n'
        'Removing this application does not remove worlds, packs or account data.\n'
        'Native NixOS desktop/GPU/keyring and real-account gameplay coverage remains limited.\n'
        'No Minecraft, third-party mods, accounts, tests or backups are included.\n'
        'Licenses: LICENSE, legal/, app/licenses/, app/lib/runtime/legal/.\n'
        'Matching dependency source archives accompany the shared release.\n'
        'Not an official Minecraft product; not approved by Mojang or Microsoft.\n'
        'Documentation: https://github.com/ErMuuuu/centuria-client/blob/main/docs/NIXOS.md\n'
        'Source: https://github.com/ErMuuuu/centuria-client/tree/' + commit + '\n')
    inventory = []
    for file in sorted(staging.rglob('*')):
        if file.is_file() and file != staging / 'FILES.sha256':
            inventory.append((file.relative_to(staging).as_posix(), digest(file)))
    (staging / 'FILES.sha256').write_text(''.join(f'{value}  {path}\n' for path, value in inventory))
    def normalize(member):
        member.uid = member.gid = 0
        member.uname = member.gname = ''
        return member
    with tarfile.open(archive, 'w:gz', compresslevel=6) as output:
        output.add(staging, arcname=name, filter=normalize)
    (archive.parent / (archive.name + '.sha256')).write_text(digest(archive) + '  ' + archive.name + '\n')
    print('Validated NixOS candidate:', archive)
    print('Source commit:', commit)


if __name__ == '__main__':
    main()

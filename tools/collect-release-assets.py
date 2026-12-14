#!/usr/bin/env python3
"""Verify successful Windows/Linux/NixOS outputs before publishing a shared release."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import tarfile
import zipfile


def digest(path):
    with path.open('rb') as stream:
        checksum = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            checksum.update(chunk)
        return checksum.hexdigest()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--version', required=True)
    parser.add_argument('--verify-remote', type=Path)
    args = parser.parse_args()
    if not re.fullmatch(r'\d+\.\d+\.\d+', args.version):
        raise ValueError('Version must be major.minor.patch')
    out = Path('release-assets')
    if args.verify_remote:
        remote = json.loads(args.verify_remote.read_text())
        if remote['tag_name'] != 'v' + args.version or remote['target_commitish'] != os.environ['GITHUB_SHA']:
            raise ValueError('Remote release provenance mismatch')
        expected = dict(line.split(None, 1)[::-1] for line in (out / 'SHA256SUMS.txt').read_text().splitlines())
        expected = {name.strip(): value for name, value in expected.items()}
        expected['SHA256SUMS.txt'] = digest(out / 'SHA256SUMS.txt')
        actual = {a['name']: a for a in remote['assets']}
        if set(actual) != set(expected):
            raise ValueError('Published asset set differs from verified release')
        for name, value in expected.items():
            if actual[name]['state'] != 'uploaded' or actual[name]['digest'] != 'sha256:' + value:
                raise ValueError('Remote asset checksum mismatch: ' + name)
        print('All uploaded release digests verified')
        return
    windows = Path('release-input/Centuria-Windows-x86_64')
    linux = Path('release-input/Centuria-Linux-x86_64')
    nixos = Path('release-input/Centuria-NixOS-x86_64')
    name = 'Centuria-Client-' + args.version
    win = windows / (name + '-windows-x86_64.zip')
    sources = windows / (name + '-windows-x86_64-sources.zip')
    lin = linux / (name + '-linux-x86_64.tar.gz')
    nix = nixos / (name + '-nixos-x86_64.tar.gz')
    for manifest, directory in [(windows / 'SHA256SUMS.txt', windows),
                                (linux / (lin.name + '.sha256'), linux),
                                (nixos / (nix.name + '.sha256'), nixos)]:
        for line in manifest.read_text().splitlines():
            value, filename = line.split(None, 1)
            filename = filename.strip()
            if Path(filename).name != filename or digest(directory / filename) != value:
                raise ValueError('Platform checksum mismatch')
    with zipfile.ZipFile(win) as archive:
        win_info = json.loads(archive.read(name + '-windows-x86_64/release-info.json'))
    with tarfile.open(lin, 'r:gz') as archive:
        member = archive.extractfile(name + '-linux-x86_64/release-info.json')
        if member is None:
            raise ValueError('Missing Linux metadata')
        lin_info = json.load(member)
    with tarfile.open(nix, 'r:gz') as archive:
        member = archive.extractfile(name + '-nixos-x86_64/release-info.json')
        if member is None:
            raise ValueError('Missing NixOS metadata')
        nix_info = json.load(member)
    if nix_info.get('platform') != 'nixos-x86_64' or nix_info.get('runtime_type') != 'nix-fhs':
        raise ValueError('Wrong NixOS runtime metadata')
    for info in [win_info, lin_info, nix_info]:
        if info['commit'] != os.environ['GITHUB_SHA'] or info['version'] != args.version or info['personal_data_included']:
            raise ValueError('Platform release provenance mismatch')
    if out.exists():
        raise ValueError('Refusing to overwrite existing collected release assets')
    out.mkdir()
    for source, filename in [(win, win.name), (lin, lin.name), (nix, nix.name),
                             (sources, name + '-dependency-sources.zip')]:
        shutil.copy2(source, out / filename)
    (out / 'SHA256SUMS.txt').write_text(''.join(digest(p) + '  ' + p.name + '\n'
                                             for p in sorted(out.iterdir())))
    print('Windows, Linux and NixOS share commit:', os.environ['GITHUB_SHA'])
    print('Collected:', ', '.join(p.name for p in out.iterdir()))


if __name__ == '__main__':
    main()

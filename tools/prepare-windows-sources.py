#!/usr/bin/env python3
"""Fetch the exact GPL/LGPL source archives distributed beside platform binaries."""
import hashlib
import json
import os
from pathlib import Path
import re
import urllib.parse
import urllib.request

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / 'launcher/build/redistribution-sources'


def download(url, target):
    request = urllib.request.Request(url, headers={'User-Agent': 'Centuria-source-packager'})
    with urllib.request.urlopen(request, timeout=120) as response, target.open('wb') as output:
        while chunk := response.read(1024 * 1024):
            output.write(chunk)
    with target.open('rb') as stream:
        checksum = hashlib.sha256()
        for chunk in iter(lambda: stream.read(1024 * 1024), b''):
            checksum.update(chunk)
        return checksum.hexdigest()


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    release = Path(os.environ['JAVA_HOME']) / 'release'
    text = release.read_text()
    match = re.search(r'^IMPLEMENTOR_VERSION="Temurin-([^"\n]+)"', text, re.M)
    if not match:
        raise SystemExit('The release runtime must be Eclipse Temurin with a known matching source release.')
    version = match.group(1)
    tag = 'jdk-' + version
    name = 'OpenJDK21U-jdk-sources_' + version.replace('+', '_') + '.tar.gz'
    base = 'https://github.com/adoptium/temurin21-binaries/releases/download/' + urllib.parse.quote(tag, safe='') + '/'
    checksum_path = OUT / (name + '.sha256.txt')
    download(base + name + '.sha256.txt', checksum_path)
    expected = checksum_path.read_text().split()[0].lower()
    if not re.fullmatch('[0-9a-f]{64}', expected):
        raise SystemExit('Invalid Temurin source checksum.')
    actual = download(base + name, OUT / name)
    if expected != actual:
        raise SystemExit('Temurin corresponding source checksum mismatch.')
    entries = [{'component': 'Temurin runtime', 'version': version, 'file': name,
                'url': base + name, 'sha256': actual}]
    for component, filename, url in [
        ('OpenJFX 21.0.13.1, Java and native sources', 'OpenJFX-21.0.13.1-source.zip',
         'https://github.com/openjdk/jfx21u/archive/5497f2f46abff58bea405b310fb6c9670686709e.zip'),
        ('MinecraftAuth 5.0.2', 'MinecraftAuth-5.0.2-source.zip',
         'https://github.com/RaphiMC/MinecraftAuth/archive/refs/tags/v5.0.2.zip'),
    ]:
        digest = download(url, OUT / filename)
        if filename == 'OpenJFX-21.0.13.1-source.zip' and digest != '2f208ece482a355cc52d55a7a0627de82d3fbf2501894de0095590c08406f604':
            raise SystemExit('OpenJFX corresponding source checksum mismatch.')
        entries.append({'component': component, 'file': filename, 'url': url, 'sha256': digest})
    (OUT / 'sources-manifest.json').write_text(json.dumps(entries, indent=2) + '\n')
    (OUT / 'README.txt').write_text(
        'Corresponding upstream source for the unmodified Temurin runtime, OpenJFX and MinecraftAuth\n'
        'distributed with this Windows/Linux release. Build scripts and license notices remain in each archive.\n'
        'Centuria source is available from the exact Git commit identified in release-info.json.\n'
        'MinecraftAuth and OpenJFX remain separate, replaceable JARs in app/app/ (Windows) or app/lib/app/ (Linux).\n'
        'You may replace interface-compatible libraries and debug your modifications.\n'
        'Keep these source archives available alongside the matching binary download.\n')
    print('Prepared matching redistribution sources:', len(entries))


if __name__ == '__main__':
    main()

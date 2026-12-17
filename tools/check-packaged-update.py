#!/usr/bin/env python3
"""Offline native self-update check in an isolated directory; never uses real account/game data."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import stat
import subprocess
import tarfile
import tempfile
import time
import zipfile

ROOT = Path(__file__).resolve().parent.parent

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--version', required=True)
    parser.add_argument('--classpath-file', required=True, type=Path)
    args = parser.parse_args()
    win = os.name == 'nt'
    platform = 'windows-x86_64' if win else 'linux-x86_64'
    candidates = [p / 'Centuria Launcher' for p in (ROOT / 'launcher/build').glob('jpackage*')
                  if (p / 'Centuria Launcher' / ('Centuria Launcher.exe' if win else 'bin/Centuria Launcher')).is_file()]
    source = max(candidates, key=lambda p: p.parent.stat().st_mtime)
    classpath = args.classpath_file.read_text().strip()
    work = Path(tempfile.mkdtemp(prefix='centuria native update '))
    try:
        app = work / 'installed/app'
        shutil.copytree(source, app)
        (app / 'old-marker').write_text('previous application image')
        name = f'Centuria-Client-{args.version}-{platform}'
        bundle = work / name
        bundle.mkdir()
        # Archive the current image; no workspace/user data is traversed.
        (bundle / 'release-info.json').write_text(json.dumps({
            'version': args.version, 'platform': platform, 'commit': 'b' * 40,
            'personal_data_included': False}))
        entries = [(f'app/{p.relative_to(source).as_posix()}', p)
                   for p in sorted(source.rglob('*')) if p.is_file()]
        entries.append(('release-info.json', bundle / 'release-info.json'))
        (bundle / 'FILES.sha256').write_text(''.join(
            hashlib.sha256(path.read_bytes()).hexdigest() + '  ' + relative + '\n'
            for relative, path in entries))
        archive = work / (name + ('.zip' if win else '.tar.gz'))
        if win:
            with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as out:
                for relative, path in entries:
                    out.write(path, name + '/' + relative)
                out.write(bundle / 'FILES.sha256', name + '/FILES.sha256')
        else:
            with tarfile.open(archive, 'w:gz') as out:
                out.add(source, arcname=name + '/app')
                out.add(bundle / 'release-info.json', arcname=name + '/release-info.json')
                out.add(bundle / 'FILES.sha256', arcname=name + '/FILES.sha256')
        java = app / ('runtime/bin/java.exe' if win else 'lib/runtime/bin/java')
        command = [str(java), '-cp', classpath, 'dev.freebuff.launcher.update.PackagedUpdateCheck']
        env = dict(os.environ)
        for key in ['JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS', '_JPACKAGE_LAUNCHER', 'CENTURIA_UPDATE_READY']:
            env.pop(key, None)
        env['CENTURIA_DATA_ROOT'] = str(work / 'user data')
        subprocess.run(command + ['prepare', str(work), str(archive), args.version, platform], check=True, env=env, timeout=150)
        # Never reopen the old image while the helper is moving it (Windows locks loaded JVM DLLs).
        plan = Path((work / 'plan-path.txt').read_text())
        verifier = [str(plan.parent / ('helper-runtime/bin/java.exe' if win else 'helper-runtime/bin/java')),
                    '-cp', classpath, 'dev.freebuff.launcher.update.PackagedUpdateCheck']
        subprocess.run(verifier + ['finish', str(work)], check=True, env=env, timeout=130)
    except Exception:
        print('Native update test retained for diagnostics:', work, flush=True)
        for pattern in ['installed/.centuria-update-*/update.log', 'user data/logs/update-restart.log']:
            for path in work.glob(pattern):
                print(path, path.read_text(errors='replace')[-10000:], flush=True)
        raise
    else:
        def remove_readonly(function, path, error):
            # jpackage marks some native launchers read-only. Only this owned fixture is changed.
            if not isinstance(error[1], PermissionError):
                raise error[1]
            os.chmod(path, stat.S_IREAD | stat.S_IWRITE)
            function(path)
        for attempt in range(20):
            try:
                shutil.rmtree(work, onerror=remove_readonly)
                break
            except PermissionError:
                if attempt == 19:
                    raise
                time.sleep(0.5)

if __name__ == '__main__':
    main()

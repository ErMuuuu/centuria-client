#!/usr/bin/env python3
"""Exercise portable desktop registration with isolated XDG/HOME and unusual paths."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

root = Path(__file__).resolve().parent.parent
with tempfile.TemporaryDirectory(prefix='centuria-desktop-') as temporary:
    base = Path(temporary)
    package = base / 'Centuria boşluk "quoted" $literal `tick` %f'
    package.mkdir()
    shutil.copy2(root / 'tools/install-packaged-linux-desktop.sh', package / 'Install-Shortcuts.sh')
    shutil.copy2(root / 'launcher/src/main/resources/images/centuria-logo.png', package / 'centuria.png')
    (package / 'Centuria-Client.sh').write_text('#!/usr/bin/env bash\nprintf "%s" "$1" > "$(dirname -- "$0")/started"\n')
    (package / 'Centuria-Client.sh').chmod(0o755)
    home = base / 'home'
    (home / 'Desktop').mkdir(parents=True)
    env = dict(os.environ, HOME=str(home), XDG_DATA_HOME=str(home / '.local/share'), XDG_CONFIG_HOME=str(home / '.config'))
    for _ in range(2):
        subprocess.run(['bash', str(package / 'Install-Shortcuts.sh'), '--menu-only'], env=env, check=True, stdout=subprocess.DEVNULL)
    entry = home / '.local/share/applications/CenturiaClient.desktop'
    assert entry.is_file()
    assert not (home / 'Desktop/Centuria Client.desktop').exists(), 'Menu-only launch wrote a desktop shortcut'
    assert 'StartupWMClass=CenturiaClient\n' in entry.read_text()
    # A direct icon path bypasses stale Qt/theme-name caches in running docks.
    icon = next(line[5:] for line in entry.read_text().splitlines() if line.startswith('Icon='))
    assert Path(icon).is_absolute() and Path(icon).is_file()
    assert Path(icon).read_bytes() == (package / 'centuria.png').read_bytes()
    subprocess.run(['desktop-file-validate', str(entry)], check=True)
    subprocess.run(['gio', 'launch', str(entry), 'desktop-argument'], env=env, check=True, stdout=subprocess.DEVNULL)
    import time
    for _ in range(30):
        if (package / 'started').exists(): break
        time.sleep(.1)
    assert (package / 'started').read_text() == str(Path('desktop-argument').resolve()), repr((package / 'started').read_text())
print('PASS: isolated portable menu registration, repeat install, WM_CLASS, no desktop side effect and real Exec launch with escaped path')

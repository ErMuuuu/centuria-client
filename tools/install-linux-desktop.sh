#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
python3 - "$PWD" <<'PY'
from pathlib import Path
import os, shutil, subprocess, sys

root=Path(sys.argv[1]).resolve()
data=Path(os.environ.get('XDG_DATA_HOME') or str(Path.home()/'.local/share'))
apps=data/'applications'
icons=data/'icons/hicolor'
icon=icons/'512x512/apps/CenturiaClient.png'
apps.mkdir(parents=True,exist_ok=True)
icon.parent.mkdir(parents=True,exist_ok=True)
shutil.copyfile(root/'launcher/src/main/resources/images/centuria-logo.png',icon)
def quote(value):
    return '"'+str(value).replace('\\','\\\\').replace('"','\\"').replace('`','\\`').replace('$','\\$').replace('%','%%')+'"'
entry='\n'.join([
    '[Desktop Entry]','Version=1.0','Type=Application','Name=Centuria Client',
    'Comment=Centuria Minecraft launcher',
    'Exec=/usr/bin/bash '+quote(root/'start-linux.sh').replace('\\','\\\\'),
    'Path='+str(root),'Icon='+str(icon).replace('\\','\\\\'),'Terminal=false',
    'Categories=Game;','StartupNotify=false','StartupWMClass=CenturiaClient','',
])
registered=apps/'CenturiaClient.desktop'
registered.write_text(entry,encoding='utf-8')
registered.chmod(0o755)
if shutil.which('desktop-file-validate'):
    subprocess.run(['desktop-file-validate',str(registered)],check=True)
if shutil.which('xdg-user-dir'):
    value=subprocess.run(['xdg-user-dir','DESKTOP'],text=True,capture_output=True,check=True).stdout.strip()
    desktop=Path(value) if value else None
else:
    desktop=next((p for p in [Path.home()/'Masaüstü',Path.home()/'Desktop'] if p.is_dir()),None)
if desktop and desktop.is_dir() and desktop!=Path.home():
    shortcut=desktop/'Centuria Client.desktop'
    shortcut.write_text(entry,encoding='utf-8')
    shortcut.chmod(0o755)
    print('Desktop shortcut:',shortcut)
for tool,args in [('update-desktop-database',[str(apps)]),('gtk-update-icon-cache',['-f','-t',str(icons)])]:
    if shutil.which(tool):
        result=subprocess.run([tool,*args],text=True,capture_output=True)
        if result.returncode:print('Cache refresh skipped:',tool,file=sys.stderr)
print('Application entry:',registered)
print('Icon:',icon)
PY

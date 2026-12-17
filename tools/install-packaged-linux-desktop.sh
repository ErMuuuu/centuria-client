#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
if ! command -v python3 >/dev/null 2>&1; then
    echo 'Shortcut installation requires python3. You can run Centuria-Client.sh directly.' >&2
    exit 1
fi
python3 - "$root" "$@" <<'INSTALL_PY'
from pathlib import Path
import os,shutil,subprocess,sys
root=Path(sys.argv[1])
data=Path(os.environ.get('XDG_DATA_HOME') or str(Path.home()/'.local/share'))
apps=data/'applications';icons=data/'icons/hicolor';icon=icons/'512x512/apps/CenturiaClient.png'
apps.mkdir(parents=True,exist_ok=True);icon.parent.mkdir(parents=True,exist_ok=True)
shutil.copyfile(root/'centuria.png',icon)
def escape(value):
 return str(value).replace('\\','\\\\').replace('\n','\\n').replace('\r','\\r').replace('\t','\\t')
def quoted(value):
 # Escape the Exec argument first, then Desktop Entry string escapes.
 text=str(value).replace('\\','\\\\').replace('"','\\"').replace('`','\\`').replace('$','\\$').replace('%','%%')
 return escape('"'+text+'"')
entry='\n'.join(['[Desktop Entry]','Version=1.0','Type=Application','Name=Centuria Client','Comment=Centuria Minecraft launcher','Exec=/usr/bin/bash '+quoted(root/'Centuria-Client.sh'),'Path='+escape(root),'Icon='+str(icon).replace('\\','\\\\'),'Terminal=false','Categories=Game;','StartupNotify=false','StartupWMClass=CenturiaClient',''])
registered=apps/'CenturiaClient.desktop';registered.write_text(entry,encoding='utf-8');registered.chmod(0o755)
if shutil.which('desktop-file-validate'):subprocess.run(['desktop-file-validate',str(registered)],check=True)
desktop=None
if shutil.which('xdg-user-dir'):
 value=subprocess.run(['xdg-user-dir','DESKTOP'],text=True,capture_output=True).stdout.strip()
 if value:desktop=Path(value)
if desktop is None:desktop=next((p for p in [Path.home()/'Masaüstü',Path.home()/'Desktop'] if p.is_dir()),None)
if '--menu-only' not in sys.argv[2:] and desktop and desktop.is_dir() and desktop!=Path.home():
 shortcut=desktop/'Centuria Client.desktop';shortcut.write_text(entry,encoding='utf-8');shortcut.chmod(0o755)
for tool,args in [('update-desktop-database',[str(apps)]),('gtk-update-icon-cache',['-f','-t',str(icons)])]:
 if shutil.which(tool):subprocess.run([tool,*args],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
print('Centuria Client was added to the application menu.')
print('Run this installer again after moving the folder.')
INSTALL_PY

#!/usr/bin/env python3
"""Package only the built Linux app and public release assets; never the workspace/home data."""
from pathlib import Path
import datetime, hashlib, json, os, shutil, tarfile, zipfile

repo=Path(__file__).resolve().parent.parent
build=repo/'launcher/build'
candidates=[p/'Centuria Launcher' for p in build.glob('jpackage*') if (p/'Centuria Launcher/bin/Centuria Launcher').is_file()]
if not candidates:raise SystemExit('Run tools/build-linux.sh first.')
source=max(candidates,key=lambda p:p.parent.stat().st_mtime)
# Never repackage an older app-image that predates the legal/assets preparation.
packaged=source/'lib/app/launcher-1.0.0.jar'
current=repo/'launcher/build/install/launcher/lib/launcher-1.0.0.jar'
if not packaged.is_file() or not current.is_file() or hashlib.sha256(packaged.read_bytes()).digest()!=hashlib.sha256(current.read_bytes()).digest():
 raise SystemExit('The app-image is stale. Rebuild :launcher:jpackage before packaging. No files changed.')
with zipfile.ZipFile(packaged) as archive:
 required={'legal/PRIVACY.md','legal/TERMS.md','legal/LICENSE.txt','images/skins/centuria-default.png','images/home/centuria-horizon.png'}
 if not required.issubset(archive.namelist()):raise SystemExit('Missing legal documents/original assets. No files changed.')
 if 'images/skins/steve.png' in archive.namelist() or 'images/home/minecraft-panorama.png' in archive.namelist():raise SystemExit('Old game assets detected. No files changed.')
# Version is read from the actual packaged application, not inferred from the date.
version='1.0.0'
for line in (source/'lib/app/Centuria Launcher.cfg').read_text().splitlines():
 if line.startswith('java-options=-Djpackage.app-version='):version=line.split('=',2)[2]
date=datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=3))).strftime('%Y-%m-%d')
name=f'Centuria-Client-{version}-linux-x86_64-{date}-multi-launcher'
release=repo/'release';release.mkdir(exist_ok=True)
staging=release/name
if staging.exists():
 name+='-'+datetime.datetime.now().strftime('%H%M%S-%f');staging=release/name
staging.mkdir()
shutil.copytree(source,staging/'app',symlinks=True)
shutil.copyfile(repo/'launcher/src/main/resources/images/centuria-logo.png',staging/'centuria.png')
shutil.copyfile(repo/'LICENSE',staging/'LICENSE')
shutil.copytree(repo/'docs/legal',staging/'legal')
shutil.copytree(repo/'launcher/src/legal',staging/'licenses')
(staging/'LEGAL-NOTICE.txt').write_text('NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.\nPublisher: Er_Mu1 — erimu5460@gmail.com\nPrivacy: legal/PRIVACY.md\nTerms: legal/TERMS.md\n')
start='''#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
if [[ $(uname -s) != Linux || $(uname -m) != x86_64 ]]; then
    echo 'Centuria: Bu paket Linux x86_64 içindir. / This package requires Linux x86_64.' >&2
    exit 1
fi
# Avoid inheriting another jpackage application's private runtime environment.
exec env -u _JPACKAGE_LAUNCHER -u LD_LIBRARY_PATH "$root/app/bin/Centuria Launcher" "$@"
'''
(staging/'Centuria-Client.sh').write_text(start);(staging/'Centuria-Client.sh').chmod(0o755)
installer='''#!/usr/bin/env bash
set -euo pipefail
root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd -P)
if ! command -v python3 >/dev/null 2>&1; then
    echo 'Kısayol kurulumu için python3 gerekli. Uygulamayı Centuria-Client.sh ile açabilirsin.' >&2
    exit 1
fi
python3 - "$root" <<'INSTALL_PY'
from pathlib import Path
import os,shutil,subprocess,sys
root=Path(sys.argv[1])
data=Path(os.environ.get('XDG_DATA_HOME') or str(Path.home()/'.local/share'))
apps=data/'applications';icons=data/'icons/hicolor';icon=icons/'512x512/apps/CenturiaClient.png'
apps.mkdir(parents=True,exist_ok=True);icon.parent.mkdir(parents=True,exist_ok=True)
shutil.copyfile(root/'centuria.png',icon)
def escape(value):
 return str(value).replace('\\\\','\\\\\\\\').replace('\\n','\\\\n').replace('\\r','\\\\r').replace('\\t','\\\\t')
def quoted(value):
 # Escape the Exec argument first, then Desktop Entry string escapes.
 text=str(value).replace('\\\\','\\\\\\\\').replace('"','\\\\"').replace('`','\\\\`').replace('$','\\\\$').replace('%','%%')
 return escape('"'+text+'"')
entry='\\n'.join(['[Desktop Entry]','Version=1.0','Type=Application','Name=Centuria Client','Comment=Centuria Minecraft launcher','Exec='+quoted(root/'Centuria-Client.sh'),'Path='+escape(root),'Icon=CenturiaClient','Terminal=false','Categories=Game;','StartupNotify=false','StartupWMClass=CenturiaClient',''])
registered=apps/'CenturiaClient.desktop';registered.write_text(entry,encoding='utf-8');registered.chmod(0o755)
if shutil.which('desktop-file-validate'):subprocess.run(['desktop-file-validate',str(registered)],check=True)
desktop=None
if shutil.which('xdg-user-dir'):
 value=subprocess.run(['xdg-user-dir','DESKTOP'],text=True,capture_output=True).stdout.strip()
 if value:desktop=Path(value)
if desktop is None:desktop=next((p for p in [Path.home()/'Masaüstü',Path.home()/'Desktop'] if p.is_dir()),None)
if desktop and desktop.is_dir() and desktop!=Path.home():
 shortcut=desktop/'Centuria Client.desktop';shortcut.write_text(entry,encoding='utf-8');shortcut.chmod(0o755)
for tool,args in [('update-desktop-database',[str(apps)]),('gtk-update-icon-cache',['-f','-t',str(icons)])]:
 if shutil.which(tool):subprocess.run([tool,*args],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
print('Centuria Client uygulama menüsüne eklendi. / Added to the application menu.')
print('Klasörü taşırsan bu kurulumu tekrar çalıştır. / Run this installer again after moving the folder.')
INSTALL_PY
'''
(staging/'Install-Shortcuts.sh').write_text(installer);(staging/'Install-Shortcuts.sh').chmod(0o755)
(staging/'BENI-OKU.txt').write_text('''CENTURIA CLIENT — LINUX x86_64

1. Arşivi tamamen bir klasöre çıkar. Arşivin içinden doğrudan çalıştırma.
2. Klasörü kalıcı tutmak istediğin yere taşı.
3. Centuria-Client.sh dosyasını çalıştır.
   Terminal: bash ./Centuria-Client.sh
4. Menü ve masaüstü kısayolu istersen:
   bash ./Install-Shortcuts.sh
   Bu isteğe bağlı kurucu python3 kullanır. Sudo gerekmez.
   Masaüstü ortamı sorarsa kısayol için “Çalıştırmaya izin ver” seç.

Java paketin içindedir; ayrı Java kurmana gerek yoktur.
Paket x86_64 Linux içindir; ARM, Windows ve macOS için değildir.
GTK 3, X11/XWayland ve ekran kartının OpenGL sürücüsü sistemde bulunmalıdır.
Hyprland/Wayland üzerinde XWayland kullanılabilir. Anahtarlık için libsecret
ve oturumunda çalışan Secret Service sağlayıcısı (ör. GNOME Keyring) gerekir.
Asgari dağıtım uyumluluğu başka cihazlarda test edilmedi; CachyOS üzerinde doğrulandı.

Kendi Microsoft/Minecraft hesabınla giriş yap. Geçerli Minecraft Java lisansı
ve ilk indirmeler için internet gerekir. Minecraft, mod paketleri ve oyun için
gereken Java sürümleri gerektiğinde indirilir; oyun dosyaları bu arşivde yoktur.

Kurulu launcher paketlerin ilk açılışta aranır. Daha sonra Modpaketler →
Diğer clientlerden aktar düğmesini kullanabilirsin. Modrinth, Prism/MultiMC,
CurseForge, ATLauncher ve standart Minecraft profilleri tanınır. Lunar/Badlion
için standart oyun verileri ve uyumlu modlar alınır; özel HUD/kozmetikler
dönüştürülmez. Fabric, Forge, NeoForge, Quilt ve Vanilla aktarımı desteklenir. Vanilla profillerinde
Centuria oyun içi mod özellikleri etkin değildir.
Modlar, dünyalar, ayarlar ve kaynak paketleri bağımsız kopyaya alınır.

BU ARŞİV HAKKINDA
Kişisel hesap, token, dünya, ekran kaydı, log ve geliştirici önbelleği içermez.
Kendi verilerin varsayılan olarak ~/.centuria içinde oluşturulur; anahtarlık
kimlik bilgilerini işletim sisteminin anahtarlığında tutar.
Klasörü taşır veya yeniden adlandırırsan kısayol kurucusunu tekrar çalıştır.
Uygulamayı kaldırmak kullanıcı oyun verilerini otomatik silmez.

Lisanslar ve bağımlılık bildirimleri: app/licenses ve app/lib/runtime/legal.
Kütüphanelerin kendi JAR dosyalarındaki lisans bildirimleri de korunmuştur.
Minecraft/Mojang/Microsoft ile resmi bir bağlantısı yoktur.
''')
(staging/'README.txt').write_text('''CENTURIA CLIENT — Linux x86_64

Extract the archive, move the whole folder to a permanent location, then run:
  bash ./Centuria-Client.sh
Optional application-menu/desktop shortcut installer (requires python3):
  bash ./Install-Shortcuts.sh
No sudo or separate Java installation is required. Re-run the shortcut installer
if you move the folder. Keep app/, centuria.png and the scripts together.

Requires Linux x86_64, GTK 3, X11/XWayland, a working OpenGL driver, libsecret
and an active Secret Service keyring provider. Tested on CachyOS only;
compatibility with other distribution versions has not been verified.
Sign in with your own licensed Microsoft/Minecraft Java account. Initial game,
modpack and game-Java downloads require internet. No Minecraft game files,
accounts, credentials, worlds, recordings or development caches are included.
User data defaults to ~/.centuria; credentials use the operating system keyring.
Installed Modrinth, Prism/MultiMC, CurseForge, ATLauncher and standard Minecraft
profiles are detected as independent copies. Lunar/Badlion standard game data
and compatible mods can transfer; proprietary HUD/cosmetics are not converted.
Fabric, Forge, NeoForge, Quilt and Vanilla imports are supported. Centuria in-game mod features require Fabric.

See app/licenses and app/lib/runtime/legal for licenses and dependency notices.
Not affiliated with Minecraft, Mojang Studios or Microsoft.
''')
metadata={'product':'Centuria Client','version':version,'build_date':date,'platform':'linux-x86_64','personal_data_included':False,'bundled_java':True}
(staging/'release-info.json').write_text(json.dumps(metadata,indent=2)+'\n')
# Fail closed if something unexpected entered the allowlisted application tree.
blocked={'accounts.json','microsoft-accounts.json','settings.json','modpacks.json','.env','latest.log','launcher.log','app.db'}
files=[]
for p in sorted(staging.rglob('*')):
 if p.is_symlink():
  if not p.resolve().is_relative_to(staging.resolve()):raise SystemExit('External symlink in app image')
 if not p.is_file():continue
 if p.name.lower() in blocked or any(part in {'.git','.gradle','.codex','saves','launcher_logs','keyrings'} for part in p.relative_to(staging).parts):raise SystemExit('Unexpected private/generated file')
 files.append((p.relative_to(staging).as_posix(),hashlib.sha256(p.read_bytes()).hexdigest()))
(staging/'FILES.sha256').write_text(''.join(f'{digest}  {path}\n' for path,digest in files))
archive=release/(name+'.tar.gz')
def normalize(info):
 info.uid=info.gid=0;info.uname=info.gname='';return info
with tarfile.open(archive,'w:gz',compresslevel=6) as tar:tar.add(staging,arcname=name,filter=normalize)
checksum=hashlib.sha256(archive.read_bytes()).hexdigest()
(release/(archive.name+'.sha256')).write_text(checksum+'  '+archive.name+'\n')
report={'archive':str(archive),'size_bytes':archive.stat().st_size,'sha256':checksum,'source_image':str(source),'files':len(files)+1,'private_filename_scan':'passed','archive_owner_metadata':'normalized to uid/gid 0 with empty owner names'}
(release/'verification.json').write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps(report,indent=2))

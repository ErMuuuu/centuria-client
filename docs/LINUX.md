# Centuria — Linux / CachyOS

Linux portu Windows desteğini korur. Oyun içi zoom doğrulaması `ZOOM.md`, son özellik denetimi ve Windows süre karşılaştırması `LINUX-PERFORMANCE.md` dosyasındadır.

## CachyOS / Arch kurulumu

```bash
sudo pacman -S --needed jdk21-openjdk libsecret gtk3 xorg-xwayland xdg-utils
```

Microsoft oturumlarını saklamak için masaüstünde Secret Service sağlayıcısı gerekir. KDE'de KWallet, GNOME'da GNOME Keyring kullanılabilir. Anahtarlık açık olmalı; izin penceresi gelirse Centuria erişimine izin ver. KWallet kullanılmıyorsa `gnome-keyring` kurulabilir; iki sağlayıcıyı aynı anda başlatma. Oturum açma işlemleri libsecret üzerinden güvenli depoya gider; düz metin dosya yedeği yoktur. Windows DPAPI kayıtları Linux'a taşınmaz; Microsoft hesabını tekrar ekle.

Wayland masaüstünde JavaFX 21 XWayland üzerinden açılır. Grafik sürücüsü ve oyun için OpenGL desteği sistemde hazır olmalıdır.

## Derle ve paketle

```bash
./tools/build-linux.sh
```

Betik önce `/usr/lib/jvm/java-21-openjdk`, sonra varsa proje içindeki `.tools/jdk-21*` JDK’sını seçer. Farklı JDK için `JAVA_HOME` belirt. Gradle önbelleği varsayılan olarak proje içindeki `.gradle-user-home` klasöründedir. İlk derleme internete ihtiyaç duyar. Derleme JavaFX ve oyun yerel kütüphanelerini Linux için seçer.

```bash
./start-linux.sh
# Sistem Java’sı ile çalıştırmak için:
./launcher/build/install/launcher/bin/launcher
# Java kurulu olmayan bir makineye de taşınabilen, runtime içeren paket:
"./launcher/build/jpackage/Centuria Launcher/bin/Centuria Launcher"
```

Paket yeniden oluşturulursa önceki çıktı korunur; yeni çıktı `launcher/build/jpackage-TARIH-SAAT/` altında oluşur. Bütün `Centuria Launcher` klasörünü birlikte taşı. `jpackageInstaller` Windows EXE içindir; Linux için app-image klasörü üretilir (AppImage dosya biçimi değildir).

Yeni kurulumda launcher verileri Linux'ta `~/.centuria` altında tutulur; ortak `.minecraft` dizini kullanılmaz. Sürümün istediği oyun Java runtime'ı ayrıca seçilir/indirilir. Microsoft Client ID yapılandırması Windows'takiyle aynıdır; uygulama onayı ve Minecraft lisans/profil denetimi geçerlidir.

## Linux kontrolleri

```bash
./verification/linux/check.sh
```

Bu komut yalnız sentetik veriler kullanır. `--native` seçeneği mevcut masaüstü anahtarlığına rastgele test hesabı için geçici, sentetik kayıt yazar ve siler; gerçek hesapları okumaz. Anahtarlık erişim penceresi açılabilir. İzole D-Bus oturumu ve geçici GNOME Keyring ile çalıştırılması tercih edilir.

API başvuruları: [libsecret depolama](https://gnome.pages.gitlab.gnome.org/libsecret/func.password_storev_sync.html), [okuma](https://gnome.pages.gitlab.gnome.org/libsecret/func.password_lookupv_sync.html), [silme](https://gnome.pages.gitlab.gnome.org/libsecret/func.password_clearv_sync.html).

İzole native kontrol (GNOME Keyring kurulu olmalı):

```bash
./verification/linux/check-isolated-keyring.sh
```

12 Aralık 2026 doğrulaması: CachyOS x86_64 üzerinde tam Linux paketlemesi başarılı; paket kendi Java runtime’ıyla açıldı ve JavaFX penceresi doğrulandı. 40 Linux/anahtarlık kontrolü, Linux kütüphane/native seçimi ve 131 sentetik Microsoft kimlik doğrulama kontrolü geçti. Gerçek Microsoft hesabıyla giriş ve Minecraft oyun oturumu bu port doğrulamasında denenmedi. KWallet sağlayıcısı ayrıca denenmedi; native depo testi izole GNOME Keyring ile yapıldı.

## Hyprland ipuçları

Linux'ta uygulamanın kendi hover ipuçları ayrı JavaFX popup penceresi açmadan, mevcut scene içinde gösterilir. Böylece dosya adı ve düğme açıklamaları compositor tarafından bağımsız pencere olarak ele alınmaz. Arka plan opaktır; ipuçları pencere sınırlarına sığdırılır ve fare tıklaması, klavye, kaydırma, odak kaybı veya sayfa değişiminde kapanır. Diğer işletim sistemlerindeki standart tooltip davranışı korunur.

`./verification/linux/check-hints.sh` geçici bir test penceresi açıp gerçek fare hareketleri gönderir; açık masaüstü oturumu gerekir. Hyprland üzerinde sentetik Lithium satırı, ek pencere açılmaması, opak arka plan, düğme tıklaması, uzun metnin kenarlara sığması ve kapanma davranışları için 15 kontrol geçti. Masaüstü kısayolu yeni paketi seçer; önceden açık launcher'ın kapatılıp yeniden açılması gerekir.

## Oyun içi Esc menüsü

Modern oyun sürümlerinde Centuria tasarımlı duraklatma menüsü için [PAUSE-MENU.md](PAUSE-MENU.md). Minecraft 26.3 üzerinde doğrulandı; yeni paketin runtime’ı için launcher ve oyun yeniden açılmalı.

## 1.6.0: Esc alt ekranları ve envanter girdisi

[Esc ve ayarlar tasarımı](ESC-UI.md), [envanter/sandık Shift düzeltmesi](INVENTORY-INPUT.md). Yeni paket için launcher ve Minecraft yeniden açılmalı.

## Uygulama adı ve masaüstü simgesi

Linux uygulama adı `Centuria Client`, GTK/XWayland pencere sınıfı ve desktop-file kimliği `CenturiaClient` olarak eşleşir. Kayıt ve masaüstü kısayolu için:

```bash
./tools/install-linux-desktop.sh
```

Betik uygulamayı `$XDG_DATA_HOME/applications/CenturiaClient.desktop` altına (varsayılan `~/.local/share/applications`) kaydeder; logoyu hicolor 512×512 uygulama simgesi olarak kurar, uygulama/simge önbelleğini yeniler ve mevcut masaüstü kısayolunu günceller. Proje başka konuma taşınırsa betik tekrar çalıştırılmalı.

JavaFX 21 GTK adaptörünün tek seferlik uygulama adı, varsayılan Java sınıf adından önce atanır. GLib program/uygulama adı da ayarlanır. Sahne içindeki büyük görsel yerine native pencere simgesi için 32/64/128/256px logo sürümleri hazırlanır; GTK bu oturumda 128px sürümünü seçti. Gerçek paket ayrı, boş bir profille açılarak `WM_CLASS = CenturiaClient`, pencere başlığı `Centuria Client` ve `_NET_WM_ICON` içindeki altın logo doğrulandı: [sonuç](../verification/linux/desktop-identity-results.json).

Önceden açık pencereler eski kimliği korur; launcher kapatılıp masaüstü kısayolundan yeniden açılmalı. Kullanıcı hesapları ve Minecraft dünyaları bu değişiklikte kullanılmadı.

Mevcut tek bir kurulum veri düzeninden tanınırsa klasörü taşınmadan kullanılır; böylece oyun verileri ve yol bazlı anahtarlık kimliği korunur. Ayrıntılar: [GitHub kaynak düzeni ve uyumluluk](GITHUB-PREPARATION.md).

# Linux özellik denetimi ve Windows süre karşılaştırması

13 Aralık 2026, CachyOS / Hyprland. Son Linux paketi açılıyor; aşağıdaki kapsamda kontroller geçti. Bütün özelliklerin her Linux ortamında eksiksiz çalıştığı doğrulanmış değildir. Özellikle Linux'ta **sistem temasını otomatik takip etme uygulanmamış**: `Theme.detectSystemDark()` Windows dışındaki sistemlerde koyu döndürüyor. Elle açık/koyu seçimi çalışıyor.

## Açılış ve ekran süreleri

Değerler ortanca; saniye. Native açılış Windows'ta 3, Linux'ta 5 deneme. Arayüz satırları iki tarafta da 5 deneme.

| İşlem | Windows kaydı | Son Linux paketi |
|---|---:|---:|
| Native uygulama → görünür ana pencere | 2,579 | 1,769 |
| Mod ekranı ilk açılış, 70 kart | 1,180 | 0,977 |
| Özellikler ekranı ilk açılış | 0,414 | 0,449 |
| Ayarlar ekranı ilk açılış | 0,193 | 0,239 |
| Paket ayrıntısı ilk açılış, 100 mod | 0,499 | 0,221 |
| Yerel Microsoft giriş penceresi | 0,678 | 0,192 |

Son Linux native seri: **1,810 / 1,732 / 1,795 / 1,769 / 1,768 saniye**; aralık 1,732–1,810. Windows: **4,496 / 2,559 / 2,579 saniye**; aralık 2,559–4,496.

Pencere düzeltmesinden önce aynı oturumdaki Linux native serisi 2,781 / 2,526 / 2,416 / 2,383 / 3,490 saniyeydi (ortanca **2,526 saniye**). Bu seri de saklandı. Pencere geri getirme düzeltmesi ilk açılış yolunu değiştirmiyor; hız farkını bu düzeltmeye bağlayan kanıt yok. Dosya önbelleği, arka plan yükü, güç/ısı durumu ve compositor zamanlaması kontrol edilmedi. Dolayısıyla son Linux serisi daha kısa olsa da **işletim sisteminin tek başına yüzde kaç hızlandırdığı çıkarılamaz**. Bazı Linux ekranları Windows kaydından yavaş; tablo bunları da içeriyor.

### Ölçüm yöntemi ve karşılaştırma sınırları

- Windows kayıtları kullanıcının 12 Aralık tam yedek ZIP'inden alındı; kayıtların tarihi 11 Aralık 2026. En son `privacy-home` sonrası native ölçümler ve beşli eşleştirilmiş arayüz serisi kullanıldı. Orijinal ZIP yolları [sources.json](../verification/linux-timing/windows/sources.json), orijinal native ölçüm kodu [Measure-Exe.ps1](../verification/linux-timing/windows/Measure-Exe.ps1) içinde.
- Native başlangıç: uygulama prosesi başlatılmadan hemen önce → o prosese ait görünür, en az 400×200 ana pencere. Her iki tarafta 25 ms sorgulama; Windows Win32 + alt proses keşfi, Linux X11/XWayland `_NET_WM_PID` kullanıyor. İşletim sistemlerinin sorgulama maliyeti aynı değil.
- Her denemede boş, izole profil ve `discordPresence=false`. Linux paketinin kendi runtime'ı kullanıldı. Yeni profil oluşturmak, işletim sistemi önbelleğini boşaltmak anlamına gelmiyor; bunlar soğuk bilgisayar açılış testleri değil.
- Native pencere boyutu Hyprland döşemesiyle değişebiliyor; CSV gerçek boyutu kaydeder. Arayüz karşılaştırması ise **1150×850 scene**, Türkçe/koyu tema, 100 sentetik kurulu mod, 3 paket, yerel sunucudan 100 sonuç / ekranda 70 kart, `-Xms128m -Xmx512m` ile yapıldı. Hyprland'de yalnız testin kendi penceresi PID ile floating yapılıp boyutlandırıldı. İlk, boyutu tutmayan Linux arayüz denemeleri karşılaştırmaya alınmadı.
- Arayüz `ready_ms` değeri işlemin başlatılmasından beklenen düğüm/veri hazır olana kadardır; sayfa geçişini, JavaFX iş kuyruğunu ve layout'u içerir. Her pikselin fiziksel ekranda sunulma süresi değildir. `shell_construct_to_show_return` JVM başlangıcını içermez; native açılış yerine kullanılmadı.
- CPU modeli iki kayıtta da Intel Core i5-1235U, 10 çekirdek / 12 mantıksal işlemci. Windows Java 21.0.11; Linux paket Java 21.0.13.1, JavaFX 21.0.2, kernel 7.3.8-1-cachyos, Hyprland 0.57.2, Wayland oturumunda XWayland. Uygulama sürümleri de farklı; bu, aynı kodun iki işletim sisteminde eşzamanlı kontrollü deneyi değil.
- Microsoft pencere satırı sahte device-code ile yalnız yerel UI açılışıdır. Gerçek Microsoft girişi, indirme/internet hızı veya Minecraft'ın ana menüye ulaşması ölçülmedi. Windows'ta karşılaştırılabilir gerçek oyun açılış kaydı bulunamadı; sentetik native/library hazırlama süreleri oyun açılışı diye kullanılmadı.

Tüm işlemlerin örnek sayısı, ortanca ve aralığı: [comparison.csv](../verification/linux-timing/comparison.csv), [comparison.json](../verification/linux-timing/comparison.json). Ham kayıtlar: [son Linux açılışı](../verification/linux-timing/linux/startup.csv), [önceki Linux serisi](../verification/linux-timing/linux-before-window-fix/startup.csv), [paket ve ortam](../verification/linux-timing/linux/environment.json), `verification/linux-timing/{windows,linux}/operations-*.csv`.

## Özellik denetimi

Bu turda tekrar çalıştırılan testlerin tamamlanan sonuçları `verification/linux-audit/results/` altında. Testler sentetik hesap/dosya ve gerektiğinde yerel HTTP sunucusu kullandı. Kullanıcının hesapları ve dünyaları kullanılmadı.

| Kapsam | Sonuç | Sınır |
|---|---|---|
| Sürüm/preset/runtime kuralları | 86 kontrol geçti | Sentetik fixture ve kaynak doğrulaması |
| Tema/görünüm | 6 kontrol geçti | Elle seçim; Linux sistem teması takibi eksik |
| Library birleştirme ve bağımlılık çözümü | 4 + 9 geçti | Yerel fixture |
| Mod kurma/güncelleme/devre dışı bırakma/geri alma | 70 geçti | Yerel HTTP ve dosya sistemi |
| Mrpack içe aktarma | 71 geçti | Sentetik güvenlik/işlem senaryoları |
| Skin servis ve HTTP akışı | 35 + 18 geçti | Sahte hesap ve HTTP; canlı yükleme yapılmadı |
| Skin Studio arayüzü | 52 geçti | Gerçek JavaFX önizleme; sentetik profil/uygulama |
| Özellik kontrol arayüzü | 63 geçti | Düğme/durum/yerleşim; tüm efektlerin oyundaki görünümü değil |
| Discord tercihleri | 25 geçti | Sahte taşıyıcı; canlı Discord etkinliği gönderilmedi |
| Pencere/mahremiyet tercihleri | 67 geçti | Hyprland'de gerçek test penceresi |
| Linux/native/anahtarlık | 40 + library seçimi geçti | İzole D-Bus + GNOME Keyring; gerçek KWallet denenmedi |
| Microsoft doğrulama zinciri | 131 geçti | Sentetik servis; gerçek OAuth/lisans girişi denenmedi |

Önceki gerçek Linux oyun doğrulaması da geçerli: Minecraft 26.3 dünyasında C/G zoom, tek başına 19 ve tam FO paketiyle 20 kontrol geçti ([ZOOM.md](ZOOM.md)). Hazır FO paketinin içeriği için 38 backend + 9 UI kontrolü ([FABULOUSLY-OPTIMIZED.md](FABULOUSLY-OPTIMIZED.md)); Hyprland hover ipuçları için 15 gerçek fare kontrolü ([LINUX.md](LINUX.md)). Bütün Minecraft sürümleri ve bütün oyun içi görsel efektler fiziksel olarak denenmiş değildir.

### Bulunan ve düzeltilen pencere sorunu

Hyprland testinde oyun çıkışını taklit eden geri getirme çağrısı sonrası `Stage.isIconified()` açık kalıyordu; pencere zaman aşımına uğradı. `isShowing()` zaten true idi; yalnız görünürlük koşulunu kaldırmak çözmedi. Linux'ta küçültülmüş pencere geri getirilirken `hide()` / `show()` ile tekrar eşlenmesi düzeltmeyi sağladı. Diğer platformların mevcut yolu korundu. Geri getirme ayarı kapalıyken pencere küçültülmüş kalıyor; kayıtlı boyut ve ayarlar da 67 kontrol içinde doğrulandı.

Düzeltme son Linux paketine dahil; `start-linux.sh` ve masaüstü kısayolu en yeni paketi seçer. Son launcher JAR SHA-256: `56fdaf2f3af32a3ee726a6b7cee2adae7aa75dc7d3483a9a2d90536f58e4adcd`.

Eski Windows testindeki `NOSHARE_DELETE` Linux'ta desteklenmediğinden mod işlemi testi Linux'a uygun, commit sonrası dosya/dizin çakışmasıyla geri alma sınamasına uyarlandı. Atomik ayar yazımı testi de Windows dosya kilidi yerine Linux dizin yazma izni kaldırılarak yapıldı. JavaFX boyut testleri için yalnız testin kendi Hyprland penceresi floating yapıldı. Test kapsamındaki bu uyarlamalar uygulama hatası olarak sayılmadı. Bazı boyut değişimlerinde GTK `height > 0` uyarısı verdi; süreç ve boyut/geri yükleme kontrolleri tamamlandı.

## Tekrar ölçmek

Açık grafik oturumu gerekir. Önce Linux paketini derle; her çalıştırmada yeni çıktı klasörü ver. Testler kendi geçici pencerelerini açar ve sadece kendi proseslerini kapatır. Kullanıcının gerçek hesabıyla giriş yapmaz.

```bash
./tools/build-linux.sh
python3 verification/linux-timing/measure-launcher.py /tmp/centuria-native-new 5
python3 verification/linux-timing/run-operations.py /tmp/centuria-operations-new 5
```

`JAVA_HOME` yoksa arayüz betiği proje `.tools/jdk-21*` JDK'sını kullanır. Ham verilerdeki ms değerleri yuvarlanmadan saklandı; rapordaki saniyeler üç basamağa yuvarlandı.

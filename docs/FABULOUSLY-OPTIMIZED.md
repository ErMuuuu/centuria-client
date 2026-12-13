# Hazır Centuria Performance paketi

Hazır performans önerisi, resmi Fabulously Optimized **15.0.0-beta.6** paketinin istemci içeriğinin tamamını kurar. Mevcut Minecraft 26.3 sürümü korunmuştur; bu sürümdeki resmi FO yayını beta olarak işaretlidir. Fabric Loader sürümü 0.20.1'dir.

Kaynak: [resmi Modrinth sürümü](https://modrinth.com/modpack/fabulously-optimized/version/2th14sUv). Proje: [Fabulously Optimized](https://modrinth.com/modpack/fabulously-optimized). Centuria bağımsızdır; FO ekibine ait bir launcher değildir.

## İçerik

- 48 orijinal mod JAR'ı; Sodium, Lithium, Iris, FerriteCore, Fabric API, Zoomify ve resmi paketin diğer bütün modları.
- İndeks üzerinden indirilen Chat Reporting Helper ve Sodium Translations kaynak paketleri.
- 50 orijinal override dosyası: Mod Menu Helper kaynak paketi, varsayılan oyun/mod ayarları, menü açıklamaları, Crash Assistant yapılandırması ve diğer upstream dosyaları.

Sürümler tek tek en yenisine değiştirilmez; resmi paketin birlikte yayımladığı sürümler korunur. Örneğin upstream Lithium 0.26.4 kullanır; eski Centuria önerisindeki 0.26.6 dosyası tam yükseltmede aynı anda bırakılmaz.

## Kurulum ve mevcut paketin yükseltilmesi

Client'i yeniden açıp **Modpacks → Centuria Performance** kartına gir. Paket ilk kez açılınca indirilir; açılmamış öneri Play seçicisine gelmez. Uygulama başlangıcında mod indirme yapılmaz. İlk açılıştaki internet/indirme tamamlanınca içerik hazır olur.

Eski tek-Lithium önerileri, `presetRevision` üzerinden yeni içerik için tekrar hazırlanır. Yalnız eski Centuria manifestinde sabitlenmiş ve SHA-512'si doğrulanmış Lithium dosyası otomatik değiştirilir. Kullanıcının devre dışı bıraktığı Lithium, yükseltilmiş sürümüyle de devre dışı kalır. Hazır paket tekrar tekrar kurulmaz; daha sonra kapatılan modlar açılmaz.

Dünyalar ve alakasız kullanıcı dosyaları korunur. Aynı hedefte farklı bir kullanıcı ayarı/mod sürümü varsa dosya sessizce ezilmez; çakışma gösterilir. Önce bütün upstream dosyaları geçici dizinde hazırlanır. Başarısız indirme, doğrulama veya kayıt işleminde yeni dosyalar geri alınır; eski paket ve hazır/sürüm bilgisi korunur.

Manifest `launcher/src/main/resources/presets/performance.json` içindedir. Üçüncü taraf modlar launcher JAR'ına gömülmez; resmi arşiv Modrinth CDN'den alınır. Arşivin SHA-512'si, her indirilen dosyanın boyutu ile SHA-1/SHA-512'si doğrulanır. Orijinal ayar/kaynak dosyaları arşivden değiştirilmeden çıkarılır.

## Doğrulama

`verification/fabulously-optimized/download-fixtures.py` resmi sürümün dosyalarını test önbelleğine indirip SHA-512 ile doğrular. JAR'lar Git'e dahil edilmez. `verification/keybinds-presets/VerifyPresets.java` ayrı test kökleri kullanır.

12 Aralık 2026: Tam kurulum, her bir dosyanın birebir karşılaştırılması, eski paketin yükseltilmesi, devre dışı modun korunması, çakışma/bozuk indirme ve kayıt hatasında geri alma dahil **38 kontrol geçti**. Gerçek Microsoft hesabıyla oyun oturumu veya FPS ölçümü yapılmadı.


Hazır paket Play/grid akışındaki 9 JavaFX kontrolü de geçti. Önbellek hazırlandıktan sonra backend kontrollerini tekrar çalıştırmak için `./verification/fabulously-optimized/check.sh` kullanılabilir.

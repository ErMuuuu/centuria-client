# Yükleyici simgeleri ve başlatma yolları — geliştirme sürümü

Modrinth'in istemci yükleyicisi kimlikleri tek katalogda tutulur. Kartlarda, paket ayrıntılarında, indirme onayında, hedef paket seçiminde, aktarım ekranında ve yeni paket seçiminde renkli vektör simgeleri kullanılır. Mod aramasında yükleyici filtresi vardır; farklı bir yükleyiciye bakmak, seçili paketin onun modlarını kurabileceği anlamına gelmez. İndirmede hedef paketin Minecraft/yükleyici uyumluluğu yeniden çözülür.

| Yükleyici | Kurulum / başlatma yolu |
| --- | --- |
| Fabric | Resmi Fabric metadata; mevcut 1.8.9 Legacy Fabric yönlendirmesi korunur |
| Forge / NeoForge | SHA-1 doğrulanan resmi installer ve izole işlemci kurulumu |
| Quilt | Resmi Quilt metadata |
| Legacy Fabric | Resmi Legacy Fabric metadata veya tam yerel Prism profili |
| Babric | Resmi Babric metadata veya tam yerel Prism profili; Beta 1.7.3 |
| Ornithe | Resmi Ornithe gen2 Fabric metadata veya tam yerel Prism profili |
| BTA (Babric) | Çıkarılmış resmi BTA Prism paketindeki `mmc-pack.json`; özel loader, Java gereksinimi, kütüphaneler ve değiştirilmiş oyun JAR'ı korunur |
| LiteLoader | Kurulu Mojang sürüm JSON'u veya tüm yamaları bulunan Prism profili; LaunchWrapper/tweaker korunur |
| Rift | Kurulu sürüm JSON'u veya tam Prism profili; Rift client tweaker korunur |
| Java Agent / NilLoader | `Premain-Class` içeren, bağımlılıkları içinde bulunan yerel JAR; doğrulanmış pakete özel `-javaagent` |
| Risugami’s ModLoader | Eşleşen yerel ZIP/JAR yaması; orijinal oyun JAR'ı değiştirilmeden ayrı birleştirilmiş JAR |
| Vanilla | Yükleyicisiz Minecraft |

Sürüm listesi canlı Mojang manifestinden gelir; çevrimdışı liste 1.8.9–26.3 aralığını ve tarihsel yükleyiciler için eski sürümleri içerir. Bu aralık bütün yükleyicilerin bütün sürümlerde çalıştığı anlamına gelmez. Babric/BTA Beta 1.7.3, Rift 1.13/1.13.2, LiteLoader 1.12.2 ve öncesi, Risugami ModLoader 1.5.2 ve öncesi içindir. Kesin sürüm çifti ilgili yükleyicinin resmi metadatası veya seçilen kurulu profil ile belirlenir. Ornithe varsayılanı gen2'dir; gen1 paketleri aynı varsayılmamalıdır.

Eski yükleyiciler için rastgele aynadan yürütülebilir dosya indirilmez. Kullanıcı kurulu profil/JAR/ZIP seçer. Profil ve kütüphaneler arka plan işçisinde hazırlanır; eksik yerel dosya varsa paket oluşturulmaz. Tam olmayan Prism metadata önbelleği yeterli değildir: `patches/*.json` ve yerel kütüphaneler gerekir. Agent manifestinde harici `Class-Path` bağımlılığı olan JAR'lar şu an reddedilir.

Yerel dosyalar `.centuria-loader` altında bağımsız kopyalanır. Profil, agent, yama ve özel oyun JAR'ı SHA-256 ile kontrol edilir; yerel kütüphanelerin de paket içindeki hash listesi doğrulanır. İçe aktarılan JSON'daki JVM komutları sınırlandırılır; agent/classpath değiştirme komutları kabul edilmez. Hesap/UUID/token ve oyun klasörü argümanları mevcut Centuria oturumundan yeniden yazılır. Kaynak launcher hesapları ve başlatma komutları aktarılmaz. Yama ZIP'lerinde yol aşımı ve boyut sınırı kontrol edilir. Resmi BTA uzaktaki oyun/yama dosyaları HTTPS ve profil SHA-1'iyle doğrulanır.

Bu çalışma yeni dağıtım arşivi üretmez. `:launcher:installDist` geliştirme kurulumu güncellenir. Centuria'nın mevcut oyun içi özellik runtime'ı Fabric yoluna bağlı kalır; bu iş diğer yükleyicilere ESC/HUD/zoom özelliklerini portlamaz.

## Doğrulama

- `verification/loader-badges/local-results.txt`: 37 yerel yükleyici/başlatma ve kötü profil kontrolleri; sentetik oyun ana sınıfından önce iki agent yolunun gerçekten çalışması.
- `verification/loader-badges/ui-results.txt`: 18 JavaFX kontrolü; tüm seçimler, yerel dosya zorunluluğu, koyu/açık tema vektörleri ve kart sayacı. Ekran görüntüleri aynı klasörde.
- `verification/loader-badges/import-results.txt`: 8 BTA/Rift aktarım kontrolü; kaynak hesap/komut dışlama, özel runtime ve bağımsız kopyalar.
- `verification/loader-badges/{babric,legacy,ornithe,bta}-results.txt`: resmi dosyalarla hazırlama/çözümleme. Babric 0.20.1/Beta 1.7.3, Legacy Fabric 0.16.10/1.8.9, Ornithe 0.20.1/1.8.9 ve BTA 8.0.1.
- `verification/loader-badges/bta-libraries-results.txt`: hazırlanan BTA profilinde 17 uygulanabilir kütüphane ve Linux GLFW native dosyası doğrulandı.
- `verification/loader-badges/asset-results.txt`: önbellekten eski kaynak ağacı ve yol aşımı kontrolü.
- Önceki yükleyici, mrpack, çoklu launcher, Modrinth ve token güvenliği regresyonları `verification/loaders/*-results.txt` altında.

Bu kontroller gerçek Microsoft hesabıyla tüm 13 yükleyicide oyun içi oturum açıldığı anlamına gelmez. Resmi dosya hazırlama, sentetik başlatma, kopyalama ve arayüz doğrulanmıştır; tarihsel yükleyicilerin bütün mod/sürüm birleşimleri henüz oyun içinde test edilmemiştir.

Kaynaklar: [Modrinth loader listesi](https://docs.modrinth.com/api/operations/loaderlist/), [Babric metadata](https://meta.babric.glass-launcher.net/), [Ornithe metadata](https://meta.ornithemc.net/), [Legacy Fabric metadata](https://meta.legacyfabric.net/), [BTA kurulum rehberi](https://www.betterthanadventure.net/installation-guide/), [resmi BTA Prism paketi](https://github.com/Turnip-Labs/bta-fabric-instance-repo/releases).

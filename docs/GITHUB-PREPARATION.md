# GitHub için kaynak düzeni

Oyun dosyaları, indirilen loader/mod JAR'ları, test kaynakları ve çıktıları (`verification/` ve launcher smoke testleri), dağıtım paketleri (`release/`), yerel JDK/Gradle araçları ve önbellekler `.gitignore` ile dışarıda tutulur. Hesap, token, anahtarlık, kostüm geçmişi ve makineye özel ayar dosyaları da dışlanır. Hiçbir oyun, test veya kullanıcı verisi bu işlemde silinmez.

Derlenmiş mod JAR'ları kaynak deposuna eklenmez. Gradle wrapper JAR'ı istisnadır; derlemeyi başlatmak için gereklidir. Centuria modları kaynak koddan derlenir ve `:launcher:processResources` bağımlılıkları üzerinden launcher'a kopyalanır. Fabric API de sabitlenmiş Gradle bağımlılığından alınır. Yeni klonda JDK 21 ve ilk bağımlılık indirmeleri için ağ erişimi gerekir. Geliştirme derlemesi:

```sh
./gradlew :launcher:installDist
./start-dev.sh
```

Birinci taraf modül, paket, sınıf, iş parçacığı, çeviri kaynağı, config, kaynak JAR ve uygulama adları Centuria olarak kullanılır. Java üçüncü taraf/organizasyon namespace'i değiştirilmez. Eski birinci taraf runtime'lar manifest adlarıyla tanınır ve silinmeden `disabled_mods/` içine alınır. Özellik ayarları şemasıyla tanınır; `config/centuriafeatures.json` dosyasına kopyalanır, orijinal dosya korunur. Yeni dosya varsa üstüne eski ayar kopyalanmaz. Belirsiz birden fazla config varsa rastgele biri seçilmez.

Yeni kurulumun veri klasörü Linux/Windows'ta `.centuria`, macOS'ta `Library/Application Support/centuria` olur. Daha önce oluşturulmuş tek bir kurulum veri düzeninden tanınırsa mevcut klasör yerinde kullanılır. Oyun dünyaları, paketler ve hesap kayıtları taşınmaz/silinmez; yol bazında oluşturulan güvenli oturum deposunun kimliği korunur. Yeni `.centuria` klasörü varsa önceliklidir. Özel veri dizini `-Dcenturia.dataRoot=/tam/yol` ile belirtilebilir. Bu uyumluluk incelemesi klasör ve dosya varlıklarına bakar; hesap token'ı okumaz.

Önceki kaynak/kaynak JAR snapshot'ı ve yeniden oluşturulması gereken eski derleme çıktıları `.local-backups/centuria-branding/` altında korunur. Tarihsel arşivler ve test verilerinin içerikleri yeniden yazılmaz; Git'e dahil edilmezler. `gitignore` zaten takip edilen dosyaları otomatik olarak takipten çıkarmaz; ileride gerçek bir Git deposuna aktarırken `git status` ile eklenecek dosyalar ayrıca gözden geçirilmelidir. Bu çalışma GitHub'a yükleme yapmaz ve dağıtım paketi oluşturmaz.

Yerel doğrulama kayıtları `verification/branding/` altındadır: ignore kuralları, derlenmiş kaynaklarda marka taraması, ayar/veri yolu uyumluluğu, eski runtime/skin paketi koruma ve boş profilde geliştirme açılışı. Önceki loader, paket aktarımı, token, menü içi Shift/zoom, kostüm geçmişi ve animasyon kontrolleri de yeniden çalıştırılmıştır.

## Yayın bilgileri ve korunan dosyalar

Kök `LICENSE`, özgün Centuria kodu ve görselleri için mevcut MIT lisans bildirimini tamamlar. Üçüncü taraf lisansları `launcher/src/legal/` altında ayrı tutulur. Gizlilik ve kullanım koşulları `docs/legal/` içindedir; destek adresi `erimu5460@gmail.com` olarak eklenmiştir. Bu belgeler uygulamada çevrimdışı okunabilir; alt çubukta resmi olmayan ürün bildirimi bulunur.

Eski Steve dokusu ve panorama silinmeden `.local-backups/legal-preparation/original-assets/` içine taşınmıştır. Yerlerine kaynak koddan üretilebilen özgün Centuria mankeni ve soyut arka planı konulmuştur. Eski kaynak snapshot'ı ve derleme kaynakları aynı yedek dizininde korunur. Bunlar ve önceden oluşturulan `release/` arşivleri **GitHub'a yüklenmemelidir**; eski arşivler bu düzeltmeleri içermez.

Yerel hazırlık Microsoft uygulama kaydının sahipliğini veya API onayını doğrulayamaz. Herkese açık belge URL'leri, kendi uygulama kaydınız ve paket dağıtımındaki lisans yükümlülükleri için [yayıncı işlemlerini](PUBLISHING.md) tamamlayın. Bu kaynak ağacı gerçek bir Git deposu olarak başlatılmamıştır; `.gitignore` denetimi ayrı geçici depoda yapılır.

# Centuria oyun içi Esc menüsü

Güncel 1.6.0 sürümü tüm Esc alt ekranlarına da genişletildi: [yeni tasarım ve görüntüler](ESC-UI.md), [Shift düzeltmesi](INVENTORY-INPUT.md). Aşağıdaki kayıtlar ilk 1.4.0 menü sürümüne aittir.

Centuria Features runtime 1.4.0 modern Minecraft'ın kendi duraklatma ekranını koyu/altın renkli Centuria tasarımıyla çizer. Oyuna dön, ayarlar, modlar, Centuria özellikleri ve kayıt ederek çıkış düğmeleri vardır. Gelişimler, istatistikler, dünya seçenekleri gibi Minecraft'ın diğer düğmeleri de menüde tutulur. Başka ekranlara geçildikten sonra aynı duraklatma ekranına geri dönülür.

Düğmeler Minecraft'ın gerçek widget'larıdır: kayıt/bağlantıdan ayrılma kodu yeniden yazılmadı. Fare hit alanları çizimle aynı `PauseMenuLayout` geometrisini kullanır; klavye odağı, devre dışı düğmeler ve native anlatım korunur. Eklenen düğmeler de native widget'tır. Dünya üzerinde yalnızca menü çizilir; ayrı bir Linux penceresi açılmaz.

Mod Menu kuruluysa mevcut Modlar düğmesi ve modun kendi ekranı kullanılır. Mod Menu olmadan Centuria, Fabric Loader'dan alınan kurulu mod adı/sürüm listesini sayfalayarak gösterir. Oyun açıkken dosya silme, mod yükleme veya kaldırma yapmaz. Centuria özellikleri mevcut özellik/tuş atama ekranını açar.

Türkçe ve İngilizce Centuria etiketleri oyun diline göre seçilir. Vanilla düğmeler kendi çevirilerini kullanır. Modern render API'si uygun değilse standart menü ve Centuria Features düğmesine dönülür; eski 1.8.9 runtime yolu önceki menü düğmesini kullanır. Yenilenen tasarımın gerçek oyun doğrulaması Minecraft 26.3 içindir; tüm sürümlerde fiziksel oyun testi yapılmış değildir.

## Kurulum

`./tools/build-linux.sh` yeni runtime'ı launcher'a ve Linux paketine dahil eder. Masaüstü kısayolu en yeni paketi seçer. Önceden açık launcher ve Minecraft kapatılıp yeni launcher ile Minecraft tekrar açılmalı; launcher başlatma sırasında kendi `centuria-features.jar` dosyasını günceller. Oyun içindeyken Esc ile görünür.

## Doğrulama

- `verification/pause-menu/check.sh`: 320×240–1920×1080 GUI boyutlarında 5–14 düğme için panel sığması, çakışmayan native hit alanları; 26.3 extraction hook bytecode doğrulaması ve arayüzden kalıtılan metin yöntemi çözümü. 3303 kontrol geçti.
- `verification/zoom/check.sh`: 23 binding/projection, 9 Zoomify/SDL, 184 runtime menü, 8 GLFW ve 8 legacy input kontrolü geçti. Metin adaptörü değişimi mevcut tuş/zoom yolunu bozmadı.
- `verification/pause-menu/check-game.sh standalone`: gerçek Minecraft 26.3, yalnız Centuria runtime, sentetik dünya. 28 kontrol geçti: menü çizimi/yerleşimi, ayarlar, mod listesi, özellikler, geri dönüşler, Esc, oyuna dön ve native kayıt ederek çıkış.
- `verification/pause-menu/check-game.sh full`: tam Fabulously Optimized paketi, Türkçe oyun dili; native fare/Enter olayları, Mod Menu ve aynı çıkış akışı ayrıca sınanır. 32 kontrol geçti; FastQuit arka plan kaydı bittikten sonra sunucu thread’inin kapandığı ve `level.dat` kaydının bulunduğu da doğrulandı. Sonuç `verification/pause-menu/full-results.txt` içindedir.

Testler geçici kendi oyun dizinlerini, sentetik kimliği ve yeni dünyayı kullanır; mevcut hesap/dünya veya sunucu bağlantısı kullanılmadı. Gerçek çok oyunculu sunucuda çıkış ayrıca denenmedi; düğme Minecraft'ın kendi callback'ini korur. Oyun testleri açık grafik oturumu, Java 25 ve `verification/ux-game-data` içindeki kamuya açık test önbelleğini; tam paket testi ayrıca FO fixture indirmelerini gerektirir.

Modern Minecraft'taki `Component.getString()` bir interface default yöntemi olduğundan runtime yöntem çözümüne kalıtılan public arayüz yöntemleri eklendi. Duraklatma tasarımı init sonunda hazırlanır, diğer modların eklediği düğmeler de tamamlandıktan sonra ilk render'da yerleştirilir. Ekran/buton kayıtlarında weak referanslar kullanılır; her Esc açılışında eski ekranlar statik bir koleksiyonda tutulmaz.

## Önizleme

![Türkçe Centuria Esc menüsü](../verification/pause-menu/preview.png)

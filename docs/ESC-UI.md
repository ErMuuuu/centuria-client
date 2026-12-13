# Centuria Esc ve alt ekran tasarımı

Centuria Features 1.6.0, Minecraft 26.3 üzerinde. Koyu/altın tema ana Esc menüsüyle sınırlı değildir: ayarlar, Mod Menu, Centuria özellikleri, gelişimler, istatistikler, dünya seçenekleri ve bağlantı/arkadaş listesi onayları ortak görünüme alındı. Native seçenekler, callback'ler, oyun verileri, devre dışı durumlar ve klavye/fare hedefleri korunur. Gelişim ağacı, mod ikonları, bağlantı renkleri gibi içerik görselleri kendi anlamlarını korur.

Ayarlar ana ekranı native widget'larla iki sütunlu Centuria düzenindedir. Alt ayarlarda ses, kontroller, fare, tuş atamaları, dil, sohbet, kaynak paketleri, erişilebilirlik, çevrim içi ayarlar ve katkıda bulunanlar için ortak yüzey/düğme/liste/arama/kaydırıcı görünümü kullanılır. Sodium/Reese çizim yardımcıları da aynı vurgu paletine uyar. Kaydırıcının uzun metin kaydırması, tooltip'i ve gerçek değer yönetimi native bırakılır.

Root screen çiziminde tema, ekranın kendi arka planından sonra ve kontrollerden önce uygulanır. Böylece eski onay paneli dokusu yeni panelin üzerine çıkmaz. Gelişim çerçevesi vanilla ve hazır paketteki Paginated Advancements için ayrı uyarlanır; ağaç, sekmeler ve pin işlemleri native kalır. Sadece Esc ailesi ve onun alt ekranları seçilir; envanter, sandık ve ana başlık ekranı bu temaya dahil edilmez.

## Kontroller

- 1.5.0 ayarlar uygulamasında tam FO/Türkçe 47, vanilla/İngilizce 48 gerçek oyun kontrolü geçti; kategori geçişleri, geri dönüşler, FOV girdisi, arama ve kaydırma yer aldı. Ham kayıtlar `verification/settings-theme/game-{full-AHpWBQyh,standalone-pbpNj5xV}/result.txt` altındadır.
- 1.6.0 Esc hedefleri son doğrulaması: [sonuçlar](../verification/esc-theme/full-results.txt). Erişilebilir bütün native Esc eylemleri açıldı; dış bağlantı onaylarında tarayıcı açılmadan geri dönüldü. Oyuncu bildirme tek oyunculu testte kapalı kaldı; zorla etkinleştirilmedi. Gerçek Microsoft arkadaş listesi/rapor gönderme servisi denenmedi.
- Ayar yerleşimi/durum kontrolü: [unit sonuçları](../verification/settings-theme/unit-results.txt). Zoom ve hareket kontrolleri: [input sonuçları](../verification/menu-movement/input-regression-results.txt), [Shift düzeltmesi](INVENTORY-INPUT.md).
- Test penceresi Hyprland'de yalnız kendi PID'siyle floating/1280×800 yapılır. Minecraft'ın native iki sütunlu alt ekranları için en az 320 GUI pikseli gerekir; çok dar döşemede GUI ölçeği azaltılmalıdır. Global Hyprland ayarı değiştirilmez.
- Gerçek oyun test kapsamı 26.3'tür. Eski/uyumsuz çizim API'lerinde mevcut native görünüm kullanılır; bütün Minecraft sürümlerinde fiziksel oyun testi yapılmış değildir.

## Görüntüler

![Esc menüsü](../verification/esc-theme/previews/pause.png)

![Ayarlar](../verification/esc-theme/previews/page-1-OptionsScreen.png)

![Modlar](../verification/esc-theme/previews/page-2-ModsScreen.png)

![Gelişimler](../verification/esc-theme/previews/page-4-PaginatedAdvancementScreen.png)

![İstatistikler](../verification/esc-theme/previews/page-5-StatsScreen.png)

![Arkadaş listesi onayı](../verification/esc-theme/previews/page-8-FriendsListConfirmScreen.png)

```bash
./tools/build-linux.sh
./verification/settings-theme/check.sh
./verification/esc-theme/check-game.sh full
```

Yeni runtime için launcher ve Minecraft yeniden açılmalı. Masaüstü kısayolu son Linux paketini seçer. Paket runtime/hash bilgisi: `verification/esc-theme/build.json`.

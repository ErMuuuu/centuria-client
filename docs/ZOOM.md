# Zoom — 26.3 / Linux doğrulaması

Güncel runtime **1.6.1**: Sol Alt zoom bağlantısı kaldırıldı; varsayılan zoom tuşu **C**. Alt+Tab yakınlaştırma tetiklemez. Eski `KEY_LALT` zoom kayıtları yüklenirken C'ye döner; oyun içinden zoom'a yeniden Sol Alt atanması engellenir. Diğer özelliklerin tuş atamaları korunur. Eski CenturiaInput kaynağının zoom varsayılanı da C olarak güncellendi.

[Son kontroller](../verification/zoom/c-only-results.txt): 29 binding/projection, 9 Zoomify/SDL, 184 menü/input, 10 GLFW ve 10 legacy kontrolü geçti. Default Sol Alt/Alt+Tab, eski Alt kaydı, C'nin çalışması ve özel tuş atamaları kapsanır. Linux paketi yeniden oluşturuldu; yeni runtime için launcher ve Minecraft yeniden açılmalıdır.

Aşağıdaki gerçek dünya/kamera ölçümleri ilk 1.3.1 doğrulamasına aittir.

## Kullanım

Fabulously Optimized hazır paketinde Zoomify'nin varsayılan tuşu **C**'dir: oyundayken basılı tutup bırak. Centuria'nın kendi zoom'u kullanılıyorsa Features içindeki Zoom açık olmalı; varsayılan tuş C, özel atama varsa seçilen tuş kullanılır. Oyun içi Features → Keybinds ekranı tuş atamasını kaydeder. Menüler/sohbet ve oyuncu bulunmayan ekranlar Centuria zoom'unu engeller.

## Değişiklik ve teşhis

- Zoomify etkin yakınlaştırma yaparken Centuria FOV'u ikinci kez çarpmaz. Zoomify etkin değilse Centuria'nın kendi C/özel tuş davranışı çalışır; Zoomify zorunlu bağımlılık değildir.
- SDL `KEY_RETURN`, taşınabilir `KEY_ENTER` kaydıyla eşleştirildi.
- 26.3 fiziksel tuş kodları oyun sınıflarından alınır. Eski gerçek oyun testinin G=103, Esc=27, Backspace=8 değerleri SDL scancode değildi. Test sabitleri düzeltildi: G=10, C=6, Esc=41, Backspace=42. Üretimde sembolik `KEY_G`/`KEY_C` saklama biçimi korunur.
- 26.3'te `Camera.calculateFov(float)` sonucu gerçek projeksiyona giden `fov` alanına yazılır. Bu yol ve getter'da ikinci kez çarpan uygulanmaması gerçek oyun üzerinde doğrulandı.

API geçiş başvurusu: [NeoForged 26.3 input değişiklikleri](https://docs.neoforged.net/primer/docs/26.3/).

## Doğrulama

`./verification/zoom/check.sh`: 23 binding/projection, 9 Zoomify/SDL uyumluluk, 184 menü/input yerleşimi, 8 GLFW ve 8 legacy input kontrolü geçti.

Gerçek Minecraft 26.3 + Fabric 0.20.1 + Linux Java 25, ayrı test dizinleri ve sentetik test hesabıyla çalıştırıldı. Test ajanı üretim dağıtımına dahil edilmez; launcher'ın Microsoft giriş denetimi kullanılmadan test süreci doğrudan başlatılır. Gerçek kullanıcı hesabı, token, dünya veya sunucu kullanılmadı.

- Yalnız Centuria runtime: **19 kontrol geçti**. Oyun içi gerçek KeyEvent ile G atama/iptal/temizleme/reset; gerçek kamera hesabı; geçici düz dünyada fiziksel C: **70 → 24,5**, bırakınca **70**. Yeniden atanan fiziksel G: **70 → 24,5 → 70**.
- Tam Fabulously Optimized (48 mod + Centuria runtime): **20 kontrol geçti**. Fiziksel C: **70 → yaklaşık 17,55 → 70**; ölçülen değer Zoomify'nin kendi çarpanıyla eşleşti, ikinci çarpan uygulanmadı. Centuria'ya atanan fiziksel G: **70 → 24,5 → 70**.

Sonuçlar `verification/zoom/standalone-results.txt`, `full-pack-results.txt` ve `unit-results.txt` içindedir. FPS artışı veya bütün donanımlarda oyun testi iddiası yoktur.

Gerçek testleri tekrar çalıştırmak için kamuya açık `verification/ux-game-data` önbelleği, Java 25 ve açık Linux masaüstü oturumu gerekir:

```bash
./verification/zoom/check-game.sh standalone
# Resmi FO dosyaları test önbelleğinde hazır olmalı:
python3 verification/fabulously-optimized/download-fixtures.py
./verification/zoom/check-game.sh full
```

Bu test, geçici bir oyun penceresine gerçek tuş basma/bırakma olayları gönderir. Sonuç/oyun verileri Git dışında tutulan `verification/zoom/game-*` dizininde kalır. Anahtarlık/hesap dosyaları okunmaz.

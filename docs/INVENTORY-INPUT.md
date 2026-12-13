# Envanter ve sandıkta Shift hareket düzeltmesi

Centuria Features 1.6.0. Aktif ortak runtime, menü açıkken fiziksel Shift/Ctrl durumunu karakterin sneak/sprint binding'ine tekrar yazıyordu. Bu, Toggle Sneak kapalıyken bile oluşabiliyordu. Artık oyuncu ve oyun ekranı dışında bu iki hareket girdisi serbest bırakılır. Fiziksel tuş/modifier ve envanter fare olayları değiştirilmez; Shift ile hızlı eşya taşıma native Minecraft akışında kalır.

Menü açılınca Centuria'nın toggle latch'leri temizlenir. Menüde fiziksel basma kenarları izlenmeye devam ettiği için tuş basılıyken ekranı kapatmak yeni bir toggle basışı sayılmaz. Centuria özelliği kapalıyken dünyadaki binding yönetimi vanilla'ya bırakılır; özellik kapatılırken daha önce client'ın açtığı latch bir kez serbest bırakılır. Minecraft'ın `ToggleKeyMapping.setDown(true)` yöntemi atama yerine toggle yaptığı için client'ın hesaplanmış durumu native boolean alana atanır; her tick yeniden toggle edilmez.

## Doğrulama

- [Önceki runtime regresyonu](../verification/menu-movement/regression-before.txt): aynı kontrol 1.5.0 paketinde `inventory never injects sneak or sprint` hatasını yakaladı.
- [Birim sonuçları](../verification/menu-movement/unit-results.txt): SDL, GLFW ve LWJGL ailelerinin her birinde 44; toplam 132 kontrol geçti. Envanter/sandık/sohbet/Esc, Shift/Ctrl, özel tuş ataması, ekran kapanırken basılı tuş, vanilla toggle, Centuria toggle açık/kapalı ve özelliği kapatma kapsanır.
- [Gerçek oyun sonuçları](../verification/menu-movement/full-results.txt): Minecraft 26.3, Fabric 0.20.1, FO paketi ve yeni hayatta kalma dünyasında 31 kontrol geçti. Hem toggle açık hem kapalıyken client ve entegre sunucu oyuncusunda sneak=false; gerçek envanterde 6 eşyanın hotbar'a, gerçek sunucu sandığından 8 eşyanın oyuncuya Shift-click ile aktarılması doğrulandı. İmleçte taşınan eşya kalmadı, dünya kaydı tamamlandı.
- Gerçek oyun testi, yalnız test JVM'sindeki `InputConstants.isKeyDown(225)` kaynağına agent ile kontrollü SDL Shift durumu sağlar. Masaüstüne tuş göndermez. GUI fare olayı gerçek Minecraft `MouseButtonEvent`, aktarım da gerçek sunucu container protokolüdür. Üretim runtime'ında test property’si veya agent yoktur. Fiziksel klavye otomasyonu Hyprland'de güvenilir doğrulanamadığı için bu test fiziksel donanım/harici sunucu anti-cheat testi olarak sunulmaz.
- Zoom/bindings, GLFW ve legacy input regresyonları da geçti: [sonuçlar](../verification/menu-movement/input-regression-results.txt).

Gerçek kullanıcı hesabı, dünyası veya harici sunucu kullanılmadı. Testler kendi dizin ve sentetik dünyasını kullanır. FO'nun Crash Assistant modu, başarısız testte masaüstünde rapor penceresi açmaması için yalnız verification başlatıcısında `fabric.debug.disableModIds=crash_assistant` ile ayrıldı. Gerçek launcher paketi bu bayrağı almaz; mod paketi ve hata raporlama özelliği korunur.

```bash
./tools/build-linux.sh
./verification/menu-movement/check.sh
./verification/menu-movement/check-game.sh full
```

Yeni paketin yüklenmesi için launcher ve Minecraft yeniden açılmalıdır. Masaüstü kısayolu en yeni Linux paketini seçer; runtime, oyun başlatılırken launcher tarafından güncellenir.

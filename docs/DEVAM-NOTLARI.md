# Centuria — devam notları

Tarih: 12 Aralık 2026 (kullanıcının İstanbul tarih bağlamı).

## Esas klasörler

01-GUNCEL-KAYNAK: Son geliştirme kaynağı. Tuş/zoom/preset işi YARIM. Buradan devam et.
02-SON-CALISAN-FINAL: Masaüstüne en son teslim edilen ayrı EXE/runtime ve kaynak kopyası. Yeni iş buraya HENÜZ aktarılmadı. Bu sürümde 26.3 zoom hatası biliniyor.
03-DEVAM-NOTLARI: Durum ve ortam bilgileri.
04-DERLENMIS-CHECKPOINT: Son geliştirme JAR'ları; onaylı dağıtım değil, kaynak/bytecode karşılaştırması için.

Proje önce Centuria Client idi, sonra Centuria adını aldı. centuria/freebuff paket adları geçmişten gelir, başka projeler değildir. Orijinal OneDrive Kaynak-Kod ve Desktop Centuria Client korunmuştur. Eski rastgele çalışma kopyaları bu yedeğe karıştırılmadı.

## En son istek / tamamlanmayan hedef

Oyun içinden özelliklerin tuşları değiştirilsin; hâlâ çalışmayan zoom düzelsin. Üç sabitlenmiş hazır paket fikri var; kullanıcı yalnızca performans paketinin amacını belirledi, diğer ikisi henüz seçilmedi. Şimdilik tek öneri üzerinde çalışıldı; üç hazır paket tamamlandı denmemeli. Hazır paket kullanıcı kartını açıp incelemeden Play seçicisine/ana kartına gelmesin; açılınca görünürlük kalıcı olsun. Testlerden sonra masaüstü final güncellenecek.

Kullanıcı bu iş tamamlanmadan taşınabilir yedek istedi. O noktada çalışma durdurulup durum kaydedildi. Bu geliştirme için final aktarımı yapılmadı.

## Mevcut kod değişiklikleri

features-runtime sürümü 1.3.0. RuntimeBindings.java, per-pack config/centuriafeatures.json içindeki keybinds nesnesine KEY_G gibi taşınabilir isimler yazar; SDL/GLFW/LWJGL sayıları kayda taşınmaz. Zoom/Freelook basılı tutma; hareket latch tuşları; Fullbright/Night Vision/No Hurt Cam için isteğe bağlı tuşlar; conflict, reset ve kaldırma eklendi.

RuntimeUi.java: Tuşlar modu, tuşa basarak atama, Esc iptal, Backspace/Delete kaldırma ve Reset. Ancak gerçek KeyEvent akışı hâlâ başarısız (aşağıya bak).

Zoom kök nedeni bulundu: 26.3 Camera.extractRenderState, calculateFov(F)F sonucunu fov alanına yazar ve projeksiyonda doğrudan alanı kullanır. Eski getFov accessor hook'u gerçek görüntüyü değiştirmiyordu. RuntimePlugin calculateFov varsa onu değiştirir ve getter'a ikinci çarpan eklemez; eski sürümler getter fallback'ini korur.

RuntimeHooks yeniden atanmış tuşları kullanır; menü/sohbet/oyuncu-yokluğu koruması sürer. Launcher togglesprint/togglesneak küçük harfli alanları ile oyun içi camelCase alanlar senkronlandı. RuntimeBindings symbolic tuşlarını okur.

Modpack: presetId/presetVisited/presetReady eklendi. BundledPacks.java, LauncherApp.start sırasında tek Centuria Performance önerisi ekler (pinned, unvisited, unselected). Başlangıçta ağ isteği/mod indirmesi yok. bundled-packs.json işareti, silinen önerinin her açılışta geri gelmesini önler. Aynı isimli kullanıcı paketine yazılmaz.

PlayView/ModpackPicker, görünmemiş öneriyi yalnız Play'den filtreler. Modpacks detayının açılması manager.visit ile kalıcı görünürlük sağlar, mevcut preferred paketi çalmaz. Detayı ilk açarken worker'da hazırlık; LaunchService'de başlatmadan önce gerekiyorsa hazırlık var. Sabitlenmiş orijinal Modrinth CDN dosyaları SHA-512 ile doğrulanır, staging/rollback kullanılır. Mod binary'leri launcher JAR'ına gömülmez. Hazır paket daha sonra kullanıcının kapattığı modları tekrar açmaz.

presets/performance.json SON DURUM: Minecraft 26.3, Fabric 0.20.1, SADECE Lithium mc26.3-0.26.6-fabric (W9og9eYF). Diğer iki hazır paket tasarlanmadı. Ölçülmüş FPS artışı iddiası yok.

## ÖNEMLİ: kalan gerçek oyun hatası

verification/keybinds-presets/real-26.3.txt: FAIL actual KeyEvent assigns G to zoom.
Zoom kartını Tuşlar modunda seçip G olayı gönderince RuntimeBindings.key(zoom) KEY_G olmuyor. Screen'in interface'den devraldığı keyPressed metodu başlangıçta declared-method taramasında kaçıyordu; üretici base.getMethods() ile genişletildi. Buna rağmen son Lithium-only gerçek oyun testinde aynı assertion kaldı. Birim testlerin geçmesi tamamlandığı anlamına gelmez.

Sonraki inceleme adımları:
1. Üretilen FeaturesScreen keyPressed(KeyEvent) override'ı gerçekten var mı / doğru imza mı?
2. Keybinds ve Zoom düğmelerinden sonra MenuState.bindings=true ve waiting=zoom oluyor mu? clearWidgets/rebuild uyarısı var mı?
3. eventKey gerçek KeyEvent.key() değerini ne okuyor? fromRaw ne döndürüyor? Testteki 103 ile SDL InputConstants.KEY_G gerçekten aynı mı?
4. config yazma hatası var mı, MenuState.message ne?
5. Native olay zinciri geçince gerçek Camera.calculateFov testi tamamlanmalı. Şu an canlı kamera testi erken G assertion'ı nedeniyle sonuna kadar GEÇMEDİ.

## Native kapanma karşılaştırmaları

Sodium 0.9.4 ve 0.9.2 ile, ayrıca Lithium+FerriteCore birleşiminde bu test makinesinde -1073741819 (0xC0000005) yerel kapanma görüldü. Sodium'lu ajansız karşılaştırma da kapandı. Intel UHD / OpenGL 3.3 bilgisi logda var. Kesin sürücü kök nedeni kanıtlanmadı; modlar her bilgisayarda bozuk denmemeli.
Lithium-only süreç menüye ulaşıp G assertion'ına kadar çalışabiliyor. Manifest bu yüzden yalnız Lithium'a indirildi. Sodium/FerriteCore JAR'ları yalnız test-fixture yedeğinde olabilir; hazır manifestte değiller.

## Mevcut turda geçenler / yeniden yapılacaklar

VerifyBindings.java: 22 binding/projection kontrolü geçti (atama, eski tuşun devreden çıkması, conflict, JSON, held-edge, menü koruması, FOV alanı/projeksiyon).
VerifyRuntimeMenu.java: 184 input/yerleşim kontrolü geçti.
VerifyPresets.java: önceki iki modlu manifestte 19 kontrol geçti. Son Lithium-only manifest için beklentiler bir moda güncellendi, yeni fixture kökünde yeniden çalıştırılmalı.
VerifyPresetUi.java: 9 gerçek JavaFX Play/grid ilk-görüntüleme kontrolü geçti. Ağdan bağımsızlık için presetReady sentetik true kullanır.
Gradle :features-runtime:build :launcher:installDist son kez başarılı.
Yeni gerçek KeyEvent testi FAIL; son geniş regresyon, paketleme ve final EXE smoke yapılmadı. Önceki finalde geçen testler yeni kodun tamamlandığı anlamına gelmez.

Test kaynakları ve sonuçlar: verification/keybinds-presets/. before/ bu turdan önceki bazı dosyaları içerir. Eksik üretilen fixture klasörleri testlerce yeniden oluşturulabilir; eskilerini fixture testlerinde tekrar kullanmak çakışabilir, taze bir test dizini ver.

## Ortam / derleme

Java launcher 21, JavaFX 21.0.2; features-runtime Java 8 bytecode; 26.3 test oyunu Java 25. Gradle wrapper 9.5.1. MinecraftAuth 5.0.2 sabit; launcher/build.gradle auth checksum kontrolü içerir. Modüller: core, launcher, presence, features-runtime, fabric-1.21.1, fabric-1.8.9, centuriafeatures.
Kaynakta JDK 21 ile: ./gradlew.bat :features-runtime:build :launcher:installDist :launcher:jpackage --console=plain
İlk build internet isteyebilir. Global .gradle önbelleği / kullanıcı gradle.properties taşınmadı. Yeni bilgisayarda JDK 21 kurulmalı. Final EXE kendi runtime'ını içerir. Kamuya açık oyun assets/java/libraries/natives/versions önbelleği verification/ux-game-data altında yedeklendi; hesaplar/profiller taşınmadı.
Eski scriptlerde eski makinenin mutlak yolları var. JAVA_HOME ve test köklerini yeni konuma uyarla; HOME/USERPROFILE'ı yeniden amaçlandırma. Eski PID'leri kullanma, gerçek kullanıcı oyununa bağlanma.

## Güvenlik ve çalışma sınırları

Türkçe, sade UX, performans önceliği; orijinalleri koru, final aktarımını yedekli/hash kontrollü yap. Bu tuş/preset işi için skin ve Microsoft girişini değiştirme.
Microsoft: kendi ayarlı Client ID, consumers OAuth → Xbox → XSTS → Minecraft sahiplik/profil kontrolü. Şifre isteme, secret gömme veya başka uygulama ID'si kullanma. Token DPAPI/OS güvenli deposunda; log/Git/Drive'a koyma; yalnız resmi token hedeflerine HTTPS ile gönder. Offline hesabın oyunu başlatmasına izin verme. Testlerde gerçek token kullanma, canlı skin değişimini kullanıcı PNG/onay olmadan yapma.

Gerçek oyun testleri sentetik MenuTest + accessToken=0 + ayrı game dizini/Java süreci kullanır. Bunlar Microsoft giriş/sahiplik testleri değildir, üretimde offline kullanıcı akışı eklenmedi. Test ajanı üretime dahil değil.

Yedekte gerçek hesap/token deposu, .centuria/AppData, gerçek kullanıcı oyun dünyası/sohbeti, tarayıcı veya Google profili yok. Hesaplar yeni makinede yeniden Microsoft'tan eklenmeli.
Son finalin embedded oyun runtime'ı 1.2.1; kaynak checkpoint 1.3.0. Oyun-Modlari içindeki ayrı eski JAR daha eski olabilir; launcher'ın gömülü game/centuria-features.jar kaynağı esastır, elle karıştırma.


## Linux / CachyOS portu (12 Aralık 2026)

Linux build ve runtime paketi eklendi; `./tools/build-linux.sh` ile derle, `./start-linux.sh` ile aç. Ayrıntılar `LINUX.md` dosyasında. Launcher için JavaFX Linux kütüphaneleri, platforma uygun jlink/jpackage, PNG simgesi ve `bin/java` kontrolü kullanılır. Linux oturum deposu libsecret / Secret Service üzerinden çalışır; Windows DPAPI korunur. Linux tarayıcı/klasör açma xdg-open kullanır. Runtime kopyalama POSIX çalıştırma izinlerini korur. Testler sentetik hesaplarla ve geçici dizin/anahtarlıkla yapıldı; gerçek hesap/oyun testi yapılmadı. Yukarıdaki tuş/zoom/preset işi hâlâ ayrı, tamamlanmamış iştir.


## Hazır performans paketi — Fabulously Optimized içeriği

Kullanıcının yeni isteğiyle Lithium-only manifest yerine resmi Fabulously Optimized 15.0.0-beta.6 (26.3 / Fabric 0.20.1) mrpack arşivinin tamamı sabitlendi. Manifest SHA-512 kontrollü arşive işaret eder; 48 mod, iki indirilen kaynak paketi ve Mod Menu Helper dahil 50 override dosyası kurulur. Yukarıdaki Lithium-only sınırlaması artık güncel kaynak için geçerli değildir. `presetRevision=2` ve `needsPreparation` eski hazır önerileri de yükseltir. Eski sabit Lithium 0.26.6 doğrulanıp upstream 0.26.4 ile değiştirilir; kapalıysa yeni sürüm de kapalı tutulur. Kullanıcı dünyaları ve ek dosyaları korunur; çakışmalar sessizce ezilmez. İndirme/kayıt hatasında geri alma test edildi. Backend için 38, hazır paket Play/grid akışı için 9 kontrol geçti. Linux dağıtımı yeniden paketlendi. Ayrıntılar `FABULOUSLY-OPTIMIZED.md` dosyasındadır. Gerçek hesapla oyun/FPS testi yapılmadı. Tuş/zoom geliştirmesinin önceki durumu değişmedi.


## Zoom / C tuşu — 13 Aralık 2026

Kullanıcı C basılı tutunca yakınlaşmadığını belirtti. Runtime 1.3.1 paketlendi. Zoomify etkinse Centuria ikinci FOV çarpanı uygulamaz; aktif değilse built-in zoom çalışır. SDL Return/Enter eşleştirmesi eklendi. Eski G testindeki 103/Esc27/Backspace8 değerlerinin SDL scancode olmadığı doğrulandı; testler gerçek InputConstants değerlerini kullanır. Önceki `real-26.3.txt` G FAIL sonucu güncel durumu temsil etmez.

Gerçek Linux Minecraft 26.3 testinde geçici düz dünya, sentetik kullanıcı ve fiziksel C/G tuşları kullanıldı. Yalnız runtime ile 19, tam 48 modlu Fabulously Optimized ile 20 oyun kontrolü geçti. Yalnız runtime: C ve özel G ile FOV 70 → 24,5 → 70. FO + Zoomify: C ile 70 → yaklaşık 17,55 → 70, Zoomify çarpanı yalnız bir kez; özel G ile 70 → 24,5 → 70. Oyun içi atama/reset/iptal ve gerçek Camera.calculateFov yolu geçti. Ayrıntılar ve yeniden çalıştırma: `ZOOM.md`. Gerçek Microsoft hesabı, gerçek kullanıcı dünyası/sunucu ve FPS testi kullanılmadı. Microsoft/skin kodu değiştirilmedi.

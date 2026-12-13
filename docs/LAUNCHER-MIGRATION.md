# Diğer clientlerden paket aktarımı

Son geliştirme: [13 yükleyicinin simgeleri, kurulum yolları ve test sınırları](LOADER-CATALOG.md).

Geliştirme güncellemesi: Forge, NeoForge ve Quilt aktarımı/başlatması da eklendi. [Güncel loader ve skin hazırlığı kapsamı](LOADERS-AND-SKIN-WARMUP.md).

Centuria ilk açılışta bilinen launcher veri konumlarını tarar. Bulunan paketler kaynak uygulama adıyla listelenir; seçilenler bir kez kopyalanır ve Centuria’da bağımsız kalır. Sonradan **Modpaketler → Diğer clientlerden aktar** ile yeniden taranabilir. Kullanıcı dosyaları arka planda habersizce taşınmaz, silinmez veya eşitlenmez.

## Tanınan biçimler

| Kaynak | Okunan metadata / oyun dizini |
| --- | --- |
| Modrinth App | Eski `profile.json`, `app.db` içindeki `profiles` ve yeni `instances`/`instance_content_sets`; mevcut güvenli okuyucu korunur |
| Prism, MultiMC, PolyMC | `mmc-pack.json` bileşenleri, `instance.cfg` adı; `minecraft` veya `.minecraft` oyun dizini |
| CurseForge | `Instances/*/minecraftinstance.json`; ayrıca kurulu oyun dosyalarıyla beraber bulunan `manifest.json` |
| ATLauncher | `instances/*/instance.json`: `inheritsFrom`, `launcher.name`, `launcher.loaderVersion` |
| Lunar Client | `.lunarclient/db/profiles.db` profil metadatası, `profiles/<path>` ve yerel Minecraft sürüm tanımları; iç içe oyun dizinleri de tanınır |
| Badlion Client | Badlion’ın ortak Minecraft dizinindeki standart sürüm/profil verileri; `BLClient-Mod-Profiles` varsa kaynak adı Badlion olarak belirtilir |
| Minecraft / diğer launcher | `launcher_profiles.json` profil bölümü, `versions/<id>/<id>.json` ve açıkça ayarlanmış `gameDir`; aynı biçimi kullanan başka uygulamalar da tanınabilir |

Fabric ve Vanilla profilleri aktarılıp başlatılabilir. Forge, NeoForge ve Quilt de geliştirme sürümünde desteklenir; bilinmeyen yükleyiciler devre dışı gösterilir. Vanilla profili sessizce Fabric’e çevrilmez; Fabric yükleyici çözümlemesi, Fabric uyumluluk düzeltmeleri ve Centuria Fabric runtime kurulumu bu profillerde çalıştırılmaz. Centuria’nın oyun içi mod özellikleri Fabric gerektirir; Vanilla seçiminde bu bilgi gösterilir.

Bu, her istemcinin her sürümü için tam uyumluluk iddiası değildir. Özellikle Lunar/Badlion’ın kendi HUD, kozmetik ve kapalı client özellikleri Centuria’ya dönüştürülmez. Lunar Fabric profillerinde sürüm yerel Fabric kütüphane tanımından veya tanınan loader sütunundan belirlenir. Sürüm bilinmiyorsa tahmin edilmez. Badlion ortak oyun dizininde Minecraft sürüm metadatası yoksa otomatik aktarım yapılamayabilir.

## Keşif ve güvenlik

- Linux XDG, Windows APPDATA ve macOS Application Support konumları; Lunar/Badlion gizli kullanıcı dizinleri; Modrinth/Prism/PolyMC/ATLauncher/Minecraft Flatpak konumları aranır. Prism ailesinin `InstanceDir` ayarı da okunur.
- Diskin tamamı taranmaz. Bilinen dizinler ve doğrudan profil alt dizinleri incelenir. Taşınabilir/özel konum için launcher kökü, `instances`/`profiles` klasörü veya profil klasörü elle seçilebilir.
- SQLite salt okunur ve `query_only` bağlantıyla açılır. Lunar’da yalnız profil kimliği/yolu/adı/türü/oyun sürümü ve varsa loader sürümü sorgulanır; JVM argümanları, hesaplar ve tokenlar sorgulanmaz.
- Standart Minecraft profil dosyasında yalnız `profiles` bölümü tüketilir; `authenticationDatabase` dahil diğer bölümler JSON akışında atlanır. Kaynak JVM argümanı, wrapper veya başlatma komutu çalıştırılmaz.
- Modrinth için daha önce kaydedilmiş aktarım kimlikleri ve gösterim geçmişi korunur. Ortak oyun dizini/sürüm birden fazla launcher üzerinden bulunursa tarama listesinde tekilleştirilir.
- Genel kopyalama, [önceki aktarımın](MODRINTH-MIGRATION.md) izin verilen içerik listesini, kilitli dünya kontrolünü, SHA-256 doğrulamasını, kaynak değişikliği denetimini, staging temizliğini ve iptal davranışını kullanır. Launcher’a özgü hesap, veritabanı ve kapalı client ayarları pakete alınmaz. Modların normal `config` dosyaları olduğu gibi kopyalanır.
- Bozuk bir profil diğer sağlıklı kardeş profilleri gizlemez. Sembolik bağlantılı profiller otomatik izlenmez. Kaynak değiştirilmez; isim çakışmasında ayrı ad kullanılır.

## Doğrulama — 13 Aralık 2026

- `verification/launcher-migration/results.txt`: 38 çoklu launcher kontrolü ve 4 Vanilla yükleyici kontrolü geçti. Geçici Prism, MultiMC, CurseForge, ATLauncher, Lunar SQLite/Fabric ve Badlion ortak Minecraft profilleri kullanıldı. Dünya/mod/ayar kopyalama, bağımsızlık, kaynak DB baytlarının korunması, komut/hesap verilerinin dışlanması, profil yolu, tekilleştirme, bozuk profil izolasyonu ve yeniden başlatma kimlikleri kontrol edildi.
- Modrinth’in 34 regresyon kontrolü tekrar geçti: `modrinth-regression.txt`.
- Log güvenliğinin 49 maskeleme ve 39 sentetik kimlik doğrulama kontrolü tekrar geçti: `security-regression.txt`.
- 15 arayüz kontrolü Türkçe/koyu ve İngilizce/açık temada kaynak adlarını, Lunar/Badlion kapsam açıklamasını, Vanilla bilgisini, ilk gösterimi, aktarımı, iptali ve gerçek menü düğmesini kontrol eder: `ui-results.txt`. Ekran görüntüleri `verification/modrinth-migration/previews` altındadır.
- Bu cihazda Lunar, Badlion veya Prism kurulumu yoktu. Bunlarla gerçek Microsoft girişi veya gerçek oyun oturumu test edilmedi; tanınan metadata biçimleri ve kopyalama sentetik fixture’larla doğrulandı. Vanilla için oyun indirmeden, giriş yapmadan yükleyici seçimi kontrol edildi. Windows/macOS native çalıştırma testi yapılmadı.

Kaynaklar: [Prism veri konumları](https://prismlauncher.org/wiki/getting-started/data-location/), [Lunar profil oluşturma belgesi](https://support.lunarclient.com/solutions/how-to-create-a-lunar-client-profile), [Lunar profilleri için açık kaynak şema okuyucusu](https://github.com/slytess/hit-fix-minecraft-lunarclient/blob/main/src/Installer.cs), [ATLauncher instance metadatası](https://github.com/ATLauncher/ATLauncher/blob/master/src/main/java/com/atlauncher/data/InstanceLauncher.java), [Badlion profil açıklaması](https://www.badlion.net/wiki/how-to-convert-mod-profiles).

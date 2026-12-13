# Modrinth App’ten tek seferlik aktarım

Bu belge ilk Modrinth aktarımının kapsamını kaydeder. Güncel özellik diğer launcher’ları ve Vanilla profilleri de kapsar: [çoklu launcher aktarımı](LAUNCHER-MIGRATION.md).

Centuria açılırken Modrinth App’in standart veri klasörlerini arar. Yeni yerel paketleri seçme ekranında gösterir. Kullanıcının seçtiği paketlerin bağımsız kopyaları Centuria mod paketlerine eklenir; sonraki Modrinth değişiklikleri eşitlenmez. Kaynak paketler taşınmaz veya silinmez.

Daha sonra **Modpaketler → Modrinth’ten aktar** düğmesiyle tekrar taranabilir. Özel konumlar için **Klasör seç** ile `app.db` ve `profiles` içeren Modrinth uygulama klasörü seçilebilir. `profiles` klasörü seçilirse bir üst klasör kullanılır.

## Kapsam

- Fabric paketleri desteklenir; Minecraft ve Fabric sürümleri aynen alınır. Forge, NeoForge, Quilt ve vanilla profilleri listede açıklamayla devre dışı görünür. Launcher’ın mevcut çalıştırıcısı Fabric içindir; yükleyici sessizce dönüştürülmez.
- Modrinth’in eski `profile.json` biçimi, SQLite `profiles` tablosu ve yeni `instances` / `instance_content_sets` biçimi okunur. Yeni şemada profilin uygulanan içerik seti seçilir.
- Linux XDG, eski Theseus klasörü, Flatpak, Windows APPDATA ve macOS Application Support konumları aranır. Standart klasörler [Modrinth’in resmi klasör belgesine](https://support.modrinth.com/en/articles/8797641-modrinth-app-storage-folder-location) dayanır. Özel veri konumu otomatik çözümlenemiyorsa klasör elle seçilir.
- Bu cihazdaki Modrinth veritabanı metadata sorgusuyla okunabildi; kontrol sırasında kurulu profil yoktu. Gerçek bir kullanıcının paketini veya dünyasını aktararak değiştirmedik. Paket kopyalama doğrulaması geçici sentetik profillerle yapıldı.

## Kopyalanan içerik

Dizinler: `mods`, `config`, `defaultconfigs`, `saves`, `resourcepacks`, `shaderpacks`, `screenshots`, `datapacks`, `schematics`, `kubejs`, `scripts`, `patchouli_books`, `journeymap`, `xaerominimap`, `xaeroworldmap`, `voxelmap`.

Kök dosyalar: `options.txt`, `optionsof.txt`, `optionsshaders.txt`, `servers.dat`, `servers.dat_old`, `hotbar.nbt`, `icon.png`, `instance.png`.

Bu liste dışındaki özel paket dosyaları aktarılmaz. Mod yapılandırmaları içerikleri değiştirilmeden kopyalanır. Modrinth hesap tabloları, uygulama veritabanı, başlatma komutları/JVM argümanları, özel ortam değişkenleri, Java yolu, profil metadatası ve kök hesap/log dosyaları aktarılmaz. Ortak Minecraft/Java kütüphaneleri Centuria tarafından normal başlatma sırasında hazırlanır.

## Veri koruma

- SQLite bağlantısı `mode=ro` ve `query_only=ON` kullanır. Yalnız açıkça listelenen profil metadatası sorgulanır; hesap/token tabloları okunmaz. WAL içindeki güncel veriler görünür.
- Tamamlanmamış veya sürümü eksik profiller aktarılmaz. Dizin dışına çıkan profil yolları ve sürüm yerine `..` gibi değerler reddedilir.
- Kaynak sembolik bağlantılar ve özel dosyalar reddedilir. Mevcut dünya `session.lock` dosyalarına salt okunur paylaşımlı kilit alınır; açık dünya kilidi varsa aktarım durur. Kullanıcı Minecraft’ı kapatmalıdır.
- Dosyalar önce Centuria’nın `.staging` dizinine gerçek bayt kopyası olarak yazılır. Dosya kimliği/boyutu/değişiklik zamanı, SHA-256 içeriği, son dosya listesi ve profil sürümleri kontrol edilir. Kaynak değişirse paket kaydedilmez. Bu kontroller, aynı kullanıcı yetkisine sahip kötü amaçlı süreçlere karşı tam izolasyon sağlamaz.
- İsim çakışmaları son ekle çözülür; mevcut paket üzerine yazılmaz. Aynı kaynak profilin yolundan türetilen SHA-256 `importSourceId` ile tekrar aktarım engellenir. Bu alan gizli veri içermez.
- Kopyalama arka planda, kayıt ve arayüz yenileme FX iş parçacığında yapılır. Kayıt başarısız olursa kopya temizlenir. İptal yarım kopyayı temizler; önceden tamamlanan paketleri korur.
- İlk otomatik gösterimin kimlikleri `modrinth-migration-seen.txt` içinde tutulur; reddedilen paketler her açılışta yeniden sorulmaz. Elle tarama bunları tekrar gösterebilir. Paket Centuria’dan silinirse elle yeniden aktarılabilir.
- Sınır: 100 GiB içerik ve 250.000 dosya.

## Doğrulama — 13 Aralık 2026

- `verification/modrinth-migration/results.txt`: 34 kontrol; üç metadata biçimi, açık WAL, veritabanı/WAL baytlarının değişmemesi, dünya/ayar/mod kopyaları, bağımsızlık, tekrar aktarım, isim çakışması, kilitli dünya, sembolik bağlantı, eşzamanlı dosya değişikliği, bozuk kaynak, sürüm yolu ve iptal temizliği.
- `verification/modrinth-migration/ui-results.txt`: 12 JavaFX kontrolü; varsayılan seçim, desteklenmeyen yükleyici, özel klasör, aktarım sonucu, ilk gösterim, tekrar aktarım filtresi, iptal ve gerçek Modpaketler düğmesi. Türkçe koyu / İngilizce açık tema görüntüleri `verification/modrinth-migration/previews` altında. Hyprland üzerinde test penceresi yeniden boyutlandırılırken GTK bir `height > 0` uyarısı verdi; JavaFX istisnası oluşmadı ve kontroller tamamlandı.
- Token log maskeleme regresyonları da tekrar çalıştırıldı; sentetik testlerde 49 maskeleme ve 39 kimlik doğrulama kontrolü geçti.
- Linux native SQLite sürücüsü çalıştırıldı. Windows/macOS yerel çalıştırma testi bu cihazda yapılmadı; varsayılan klasör yolları koddan incelendi.

Şema kaynakları: [eski profil SQL şeması](https://github.com/modrinth/code/blob/main/packages/app-lib/migrations/20240711194701_init.sql), [yeni instance/içerik seti SQL şeması](https://github.com/modrinth/code/blob/main/packages/app-lib/migrations/20260611120000_instances-content-foundation.sql). SQLite JDBC `3.51.3.0` bağımlılığı Gradle kilit dosyasında sabittir.

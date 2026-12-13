# Mod yükleyicileri ve sessiz skin ön hazırlığı — geliştirme

Son geliştirme: [13 yükleyicinin simgeleri, kurulum yolları ve test sınırları](LOADER-CATALOG.md).

Bu değişiklik için paylaşım arşivi veya yeni jpackage görüntüsü üretilmedi. `:launcher:installDist` geliştirme çıktısı güncellendi. `start-linux.sh`, bu JAR paketlenmiş sürümden yeniyse `start-dev.sh` üzerinden onu çalıştırır; mevcut masaüstü kısayolu böylece yeni geliştirme kodunu açar. Eski `release/*.tar.gz` dosyaları güncellenmedi.

## Forge, NeoForge ve Quilt

- Diğer launcher’lardan aktarım, `.mrpack` içe aktarma ve yeni paket oluşturma ekranı Fabric / Forge / NeoForge / Quilt / Vanilla türlerini korur. Yeni paket ekranında Fabric dışındaki loader sürümü tam olarak girilir; başka loader’a sessizce dönüştürme yapılmaz.
- Quilt, resmi v3 profil API’si üzerinden çözülür. Forge ve NeoForge, resmi Maven deposundaki sürüme ait kurucu ile hazırlanır; indirilen kurucunun yayımlanmış SHA-1 değeri kontrol edilir.
- Forge ailesinin resmi kurucusu yalnız Centuria’nın `loader-installs/<loader-mc-version>` dizininde, sahte boş launcher profili ve ayrı `user.home` ile headless çalışır. Kullanıcının `.minecraft` profiline, Modrinth dosyalarına veya hesabına kurulum yapmaz. Kurucuya token, hesap, özel JVM ayarı veya kullanıcı başlatma komutu verilmez.
- Kurucu istemci işlemcilerini/yamalarını tamamlar; üretilen kütüphaneler Centuria’nın kütüphane dizinine alınır. Aynı sürüm için dosya kilidi kullanılır. Eksik/bozuk profil veya eksik kütüphaneler tamamlanmış kurulum sayılmaz. Kurucu için 768 MiB heap ve 12 dakika zaman aşımı uygulanır; iptalde sahibi olunan kurucu ve alt süreçleri sonlandırılır.
- Loader’ın `arguments.game` ve `arguments.jvm` değerleri vanilla profille birleştirilir. Forge/NeoForge’un `--launchTarget`, FML, module-path ve Java modül izinleri korunur. Eskiden yalnız vanilla argümanlarının kullanılması bu loader’ları başlatmaya yetmiyordu.
- Kütüphane yolları dizin içinde sınırlandırılır. Sağlanan hash değerleri korunur; eski HTTP repo adresleri HTTPS’e yükseltilir.
- Vanilla başlatma yolu ve mevcut Fabric/Legacy Fabric yolu korunur. Bilinmeyen loader ve geçersiz sürüm yolları reddedilir.

**Kapsam sınırı:** Loader/mod paketi başlatma desteği, Centuria’nın özel oyun içi runtime’ının her loader’a port edildiği anlamına gelmez. Özel Centuria runtime’ı hâlâ Fabric içindir; Forge, NeoForge ve Quilt paketleri kendi modlarıyla çalışır. Bu sınır aktarım ekranında da belirtilir. Bütün Minecraft/loader sürümleri ve mod kombinasyonları test edilmedi.

## Skin ön hazırlığı

- Aktif kayıtlı hesap varsa açılıştan 750 ms sonra tek daemon işçisiyle çalışır. İşçinin Java önceliği `MIN_PRIORITY`; kuyrukta yalnız en yeni hesap işi kalır. Hesap yoksa ağ işi yapılmaz. Periyodik sorgu veya arka planda animasyon yoktur.
- Yalnız resmi `sessionserver.mojang.com/session/minecraft/profile/<uuid>` ve `textures.minecraft.net` adresleri anonim HTTPS GET ile okunur. Yönlendirmeler kapalı, cevap boyutları sınırlıdır. Skin değişikliği/yükleme/reset hâlâ normal sahiplik ve doğrulanmış oturum kontrollerini kullanır.
- Arka plan okuması token yenilemez, anahtarlık içeriğini okumaz ve kilit açma/giriş penceresi açmaz. UUID kimliği ve doku adresi doğrulanır. Çıkış sonrası geç gelen cevapların cache’i veya arayüzü tekrar doldurması generation kontrolüyle engellenir.
- 64×64 doku, 24px/48px kafa görselleri ve 320×380 ilk 3D kare UI iş parçacığı dışında hazırlanır. Yazılımsal rasterizer mevcut önizlemenin model ve UV hesabını kullanır; her sekiz yüz grubundan sonra kısa bekleyerek işbirlikli biçimde CPU’yu bırakır. Ekrana bağlı bir Canvas arka planda oluşturulmaz.
- En fazla dört skin için bellek cache’i tutulur; token veya skin ön hazırlığı diske yazılmaz. Başlık kafa görseli ve skin stüdyosu aynı hazırlanan varlıkları kullanır. Görünmeyen/minimize pencerede animasyon çalışmaz. Yerel skin taslağı geç gelen hazırlık tarafından değiştirilmez.
- [Kostüm geçmişi](SKIN-HISTORY.md) ayrı bir disk kitaplığıdır: dosya yolları, doğrulanmış PNG kurtarma kopyaları ve küçük thumbnail dosyaları tutulur. Geçmiş görselleri bu ön hazırlık cache’ine eklenmez.
- Ağ hatası sessiz fallback ile sonuçlanır; hesap/skin sayfasındaki normal yeniden deneme korunur. Bu yöntem bütün cihazlarda sıfır gecikme garantisi değildir.

## Doğrulama

Gerçek resmi loader dosyalarıyla, ayrı test dizinlerinde ve hiçbir hesap/oyun oturumu açmadan:

- Forge 1.20.1 / 47.4.0: resmi işlemciler tamamlandı, 29 loader kütüphanesi çözüldü.
- Forge 1.12.2 / 14.23.5.2860: resmi kurulum tamamlandı, LaunchWrapper profili ve 22 loader kütüphanesi çözüldü.
- NeoForge 1.21.1 / 21.1.219: resmi işlemciler tamamlandı, 47 loader kütüphanesi çözüldü.
- Quilt 1.21.1 / 0.30.2: Knot profili ve 11 loader kütüphanesi çözüldü.

Sonuçlar `verification/loaders/*-install-results.txt` içindedir. İlk Quilt denemesinde var olmayan örnek sürüm kullanılmıştı; resmi sürüm listesindeki 0.30.2 ile doğrulandı. Tam, Microsoft hesabıyla açılmış oyun oturumları bu kontrolde test edilmedi.

Sentetik kontroller:

- 16 loader komut kontrolü: gerçek Forge/NeoForge kurucularındaki profil argümanlarının komuta taşınması ve şablonların çözülmesi.
- 71 mrpack kontrolü: yeni loader türleri dahil hash, yol, rollback ve var olan dünya koruması.
- 38 çoklu launcher aktarımı + 4 Vanilla seçimi + 34 Modrinth regresyon kontrolü.
- 9 yeni paket arayüz kontrolü: Forge/NeoForge/Quilt/Vanilla oluşturma ve yeniden açılınca türün korunması.
- 16 skin warmup kontrolü: token deposu boşken anonim okuma, gecikmeli başlama, düşük thread önceliği, kafa/3D cache paylaşımı, ağ beklerken UI etkileşimi, çıkış ve sessiz hata. Arka plan ilk kare pikselleri interaktif renderer ile birebir eşleşti. Testte boşta işçi 450 ms içinde 2 ms’den az CPU kullandı; tüm donanımlar için performans vaadi değildir.
- 52 skin stüdyosu, 35 skin servisi ve 23 HTTP wire kontrolü: taslak koruma, model/hesap değişimi, gizli/minimize animasyon durdurma, anonim uç noktaya bearer gönderilmemesi ve endpoint sınırları.
- 49 log maskeleme ve 39 sentetik kimlik doğrulama kontrolü tekrar geçti.
- `verification/loaders/dev-start-results.json`: temiz profille gerçek geliştirme başlatıcısı açıldı; başlık ve WM_CLASS Centuria olarak doğrulandı. Kullanıcının hesabı veya açık client’ı kullanılmadı.

Hazır kurulumların yeniden kullanımı dört örnekte ağsız loader cache kontrolüyle geçti. Kurucu iptalinde yalnız testin kendi üst/alt süreçlerinin durduğu da doğrulandı. 131 sentetik Microsoft auth regresyon kontrolü tekrar geçti.

Windows/macOS üzerinde native kurucu veya arayüz çalıştırma testi yapılmadı.

Referanslar: [Quilt Meta](https://meta.quiltmc.org/), [NeoForge istemci kurulumu](https://docs.neoforged.net/user/docs/client/). Forge/NeoForge kurucuları resmi Maven depolarından alındı; kaynak hesap dosyaları veya tokenlar testlere dahil edilmedi.

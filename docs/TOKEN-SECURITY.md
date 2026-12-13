# Token güvenliği kontrolü — 13 Aralık 2026

Bu kontrol yerel kaynak kodu incelemesi, sentetik kimlik doğrulama testleri ve kullanıcı dosyalarının salt okunur taramasını kapsar. Gerçek tokenlar veya masaüstü anahtarlığının içeriği okunmadı, ekrana yazdırılmadı. Bağımsız sızma testi veya güvenlik garantisi değildir.

## Bulgular ve düzeltme

`SecretRedactor` içindeki genel maskeleme Xbox `Token` / `RpsTicket`, `id_token`, bazı Authorization başlıkları ve eski `--session` argümanını kapsamıyordu. Kaçış karakteri içeren tırnaklı değerler de eksik maskelenebiliyordu. Bu alanların kapsamı genişletildi. Uzun tırnaklı değerlerde regex yığın taşması ve parçalı log yazımı da sentetik testlerle kontrol edildi. Bu bulgu geçmişte gerçek bir token sızdığının kanıtı değildir.

## Saklama, ağ ve çıkış

- Linux kimlik bilgileri libsecret / Secret Service üzerinden işletim sistemi anahtarlığında tutulur. Anahtarlık kullanılamadığında düz metin dosyaya geçiş yoktur. Hesap ve launcher dizini kapsamları ayrıdır.
- `microsoft-accounts.json` hesap metadatasıdır; token içermez. Taranan gerçek dosyanın izni `0600`, anahtarlık dizininin izni `0700` idi.
- Kimlik doğrulama istekleri kaynak koddaki izin verilen resmi HTTPS adresleri ve HTTP yöntemleriyle sınırlıdır. Yönlendirme, geçersiz TLS sertifikası kabulü ve çerez saklama kapalıdır.
- Çıkış, yerel kimlik bilgilerini siler; eşzamanlı giriş/yenilemenin bunları tekrar kaydetmesini ve eski oturumla yeni oyun başlatılmasını engelleyen kontroller test edildi. Microsoft hesabındaki bütün oturumları küresel olarak iptal etmez ve zaten çalışan oyunun tokenını geri alamaz.
- Windows DPAPI yolu kaynak kodundan incelendi; bu Linux kontrolünde Windows native testi yapılmadı.

## Doğrulama

- `verification/security-review/logging-results.txt`: 49 log maskeleme ve 39 sentetik kimlik doğrulama kontrolü geçti.
- `verification/security-review/keyring-auth-results.txt`: 40 Linux/anahtarlık kontrolü, Linux kütüphane seçimi ve 131 sentetik kimlik doğrulama regresyon kontrolü geçti. Native test ayrı DBus oturumunda, geçici GNOME Keyring üzerinde çalıştı; gerçek masaüstü KWallet sağlayıcısı test edilmedi.
- `verification/security-review/owned-files-results.json`: hesap metadatası, loglar ve mod paketi yapılandırmalarından 87 dosya tarandı; kullanılan algılayıcılarla olası token konumu bulunmadı. Bu tarama bütün diski veya her olası gizli veri biçimini kapsamaz. Uzun Java sınıf adları JWT başlığı kontrolüyle elendi.
- Oyun argümanı testinin eski sürüm JSON fixture dosyaları çalışma alanında bulunmadığından bu kontrolde o bölüm tamamlanmadı. Oyun başlatma kodunda yalnız Minecraft erişim tokenının oyuna verildiği kaynak kodundan incelendi; refresh token oyuna aktarılmıyor.

## Kalan güven sınırları

Minecraft erişim tokenı oyunun komut satırı argümanına ve log maskeleme için alt süreç ortamına konuyor; oyun belleğinde de bulunur. Aynı kullanıcı yetkisiyle çalışan süreçler ve yüklenen modlar bu tokena erişebilir. Anahtarlık kullanımı bu sınırı kaldırmaz. Güvenilmeyen modlara karşı koruma iddiası yoktur.

JVM String nesneleri güvenilir biçimde sıfırlanamaz; byte tamponlarını temizlemek bütün bellek kopyalarının yok edildiğini kanıtlamaz. Kontrol gerçek Microsoft girişini veya canlı hizmetlerin davranışını test etmedi.

Yeni log maskelemesinin kullanılması için launcher ve Minecraft yeniden başlatılmalıdır.

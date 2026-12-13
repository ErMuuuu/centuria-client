# Disk tabanlı kostüm geçmişi

Hesaplar sayfasındaki 3D önizlemenin altında, küçük statik kostüm kartları ve sağ/sol sayfa düğmeleri bulunur. Kartın **Seç** düğmesi yerel bir taslak açar; hesaba uygulama, mevcut **Uygula** ve hesap adını gösteren onay penceresi üzerinden devam eder. Geçmişten seçim kendi başına yükleme veya hesap değişikliği yapmaz.

Mevcut bilinen özel kostüm ve bundan sonra seçilen PNG'ler kaydedilir. Bu özellik Mojang'dan geçmişteki bütün kostümleri getirmez. Her hesap için son 24 farklı görsel tutulur; aynı görsel tekrar seçildiğinde model ve son kullanım bilgisi güncellenir. Classic/Slim seçimi korunur; eski 64×32 görseller Classic olarak kullanılır.

Veri düzeni: launcher veri kökü altında `skin-history/<uuid>/index.json`, doğrulanmış PNG kopyaları ve küçük önizleme PNG'leri. JSON yalnızca dosya yolu, SHA-256 parmak izi, ad, model ve zaman içerir; hesap token'ı veya görselin base64 verisi bulunmaz. Kaynak kullanıcının PNG dosyası silinmez/değiştirilmez. PNG disk kopyası SkinFile doğrulamasından ve metadata temizliğinden geçer.

Seçimde önce kayıtlı asıl dosya okunur ve görsel kimliği doğrulanır. Dosya yoksa yalnızca önceki kaynak klasörü ve diğer kayıtlı kaynak klasörlerinde, en fazla 128 girdi ve yaklaşık 100 ms bütçeyle ad değişikliği aranır. Eşleşen yol bulunursa JSON güncellenir. Bulunamazsa SHA-256 doğrulanan disk kopyası kullanılır. Tüm ev dizini/disk taranmaz. Eski yola farklı bir kostüm konulmuşsa eski kostümün yerine sessizce geçirilmez.

Geçmiş servisi görselleri veya PNG baytlarını bir RAM önbelleğinde tutmaz. Yalnızca görünür sayfa için en fazla üç statik thumbnail yüklenir; dar alanda iki kart gösterilir. Hesap sayfası gizlenince bu ImageView'lar bırakılır. Thumbnail'lar diskte saklanır; tekrar açılışta yeniden 3D render gerektirmez. Okuma, doğrulama, kurtarma ve ilk thumbnail üretimi UI iş parçacığında çalışmaz. Aktif büyük önizlemenin ve seçili taslağın mevcut render belleği çalışmaya devam eder.

**Ayarlar → Gizlilik** bölümünden yeni geçmiş kaydı kapatılabilir; mevcut kayıtlar kendiliğinden silinmez. Geçmişin yanındaki temizleme düğmesi hesap adını gösteren bir onay ister. Onay verilirse yalnızca o hesaba ait launcher geçmişi, disk kopyaları ve thumbnail'lar kaldırılır; kullanıcının asıl PNG dosyası ve oyundaki kostümü korunur. Açık oturumda arka planda tamamlanan işler geçmişi hemen yeniden oluşturamaz; yeni bir PNG'nin açıkça seçilmesi kaydı yeniden mümkün kılar. Kayıt ayarı kapalıysa yeni seçim de arşivlenmez.

Normal çıkış geçmişi korur. Hesap menüsündeki ayrı **hesabı ve yerel kostüm verilerini kaldır** işlemi onaydan sonra ilgili hesabın yerel oturumunu, hesap kaydını ve geçmişini kaldırır. Diğer hesaplar, asıl PNG'ler, dünyalar ve mod paketleri korunur. Bu işlemler bu hazırlık sırasında gerçek kullanıcı verileri üzerinde çalıştırılmamıştır.

Doğrulama:

- `verification/skin-history/results.txt`: 20 dosya/geçmiş kontrolü; yeniden adlandırma, silinmiş/değiştirilmiş kaynak, bozuk kopya, hesap ayrımı, sınırlar ve yol aşımı.
- `verification/skin-history/ui-results.txt`: 15 arayüz kontrolü; sayfalama, diskten geri seçim, upload onayı, model, görünür görsel sınırı ve sayfa kapanınca temizleme.
- `verification/skin-history/studio-results.txt`: mevcut stüdyonun 52 kontrolü.
- `verification/skin-history/service-results.txt` ve `wire-results.txt`: 35 skin servisi ve 23 HTTP/session güvenliği kontrolü.

Testler geçici dosyalar ve sentetik hesaplarla çalışır; gerçek hesaba kostüm yüklenmez. Yerel testte silinmiş dosyadan taslağa dönüş yaklaşık 0,13 saniyeydi; disk ve makine hızına bağlıdır. Paylaşım arşivi üretilmez; geliştirme `installDist` kurulumu güncellenir.

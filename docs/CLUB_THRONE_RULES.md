# Kulüp Tahtı — karar ve geçiş (28 Aralık 2026)

- Ana Taht yalnız kulübe aittir. Bireysel Son Harf / Kuşatma / Atölye üçlü seri korunur, adı Üçlü Düello olur. Özel kişisel XP ve Eve künyesi/liderlik listesi ayrı ligde devam eder.
- Haftalık Taht yarışı: İstanbul pazartesi 00:00. Yalnız sunucunun ödüllendirdiği tamamlanmış 5'e 5 savaş galibiyetleri sayılır. Her rakip kulüp ile haftada en çok bir ödüllü savaş, iki takımın da 5 ayrı geçerli katkısı. İlk ölçüt galibiyet, ikinci haftanın sonundaki kontrol edilen bölge sayısı. Tam eşitlik veya galibiyetsiz hafta boş taht. İlk sezon yeni sistemin etkinleştiği haftadır.
- Bir önceki haftanın sonucu yeni haftanın sahibi olur; açık haftanın sıralaması ayrı gösterilir. Kapanan haftalar mühürlenir; kulüp isim değişikliği önceki kaydı değiştirmez. Kulüp silinirse yeni sahibi yoktur; tarihsel isim kalır.
- Yeni bireysel taht ödülü verilmez. Geçiş sırasında gerçekten kazanılmış süreli bireysel çerçeve/ödül eski bitiş tarihine kadar sürer. Bireysel XP, Eve parçaları, tüm önceki kayıtlar, envanter ve satın alımlar yeniden yazılmaz.
- RPC: `tahti_club_throne_v1()` yalnız authenticated; iç fonksiyonlar ve tablolar istemciye kapalı. Şampiyonluk yalnız kulüp kimliğinden hesaplanır; client bir sahip veya skor belirleyemez.
- Canlı sunucu uyumluluk migration'ları uygulandı; APK dalı ve yayınlama ayrı kabul kapılarıdır. Kullanıcıya ara APK verilmez, Google Play yayınlanmaz.

- Kulüp arması: 36 ücretsiz şekil/renk seçeneği; aktif yarış ve harita güncel armayı, taç geçmişi taçlandırma anındaki armayı gösterir. Arma puana veya ödüllere etki etmez.

- Dört haftalık kulüp ligi: haftalık tahttan bağımsız, ilk hafta taht politikasının başlangıcına sabitlenir. Ödüllü 5'e 5 galibiyetleri ve dört haftanın son harita bölgeleri sayılır. Eşit galibiyet ve bölgede ortak sıra, tek şampiyon yok. Kapanmış sezonun adı/arması snapshot olarak saklanır; profil, hesap, envanter, bakiye ve geçmiş sonuçlarda değişiklik yok. Yeni sezon prestiji para/buff vermez. RPC `tahti_club_season_v1()` authenticated, ilk 30 ve kendi kulüp sırası, son 12 mühürlü sezon. Bu kurallar izole sunucu kabulünde doğrulandı.

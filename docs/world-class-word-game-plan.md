# Kelime Tahtı — rekabet ve ürün geliştirme planı

Tarih: 26 Aralık 2026, Europe/Istanbul.
İncelenen kaynak: aktif dal 0cf1317aa503b98ee2267fd25edc0ced8cc20deb; uygulama kaynak sürümü v1.0.27 / 64.
Bu belge araştırma ve uygulanacak iş listesidir; aşağıdaki yeni öneriler oyuna eklenmiş değildir.

## Karar

Kelime Tahtı'nın ürün vaadi: **Aynı rakiple üç kelime oyununda yarış, tahtı kazan, kulübünü yükselt.**
Taht Savaşı bunun mevcut temelidir. Başarı için önce mevcut mücadeleleri güvenilir, kolay anlaşılır ve tekrar oynanabilir hale getir.
Yeni modlar ekleyerek eşleşme nüfusunu daha fazla bölme. Klasik modları, hesapları ve satın alınmış hakları koru.
“Dünyanın en iyi üçü” nesnel bir kalite sıralaması değildir. Üç tamamlayıcı referans seçildi; canlı rakip uygulamalarda satın alma veya performans testi yapılmadı. İnceleme resmi yardım sayfaları ve mağaza sunumlarına dayanır. Aşağıdaki ürün etkileri tasarım çıkarımıdır; rakiplerin gelir/dönüşüm/retention verilerine erişilmedi.

## Üç referans ve alınacak ders

| Referans | Doğrulanan sistem | Ürün açısından ders |
| --- | --- | --- |
| Wordscapes | Sade harf birleştirme ve aşamalı bulmacalar; manzara sunumu; profil koleksiyonları; bireysel ve takım turnuvalarına aynı oyundan katkı | Gündelik rahat oyun, koleksiyon hedefi ve haftalık takım hedefi birbirini beslemeli. Heyecan her an görsel gürültü gerektirmez. |
| Words With Friends 2 | Kulüp sohbeti, üyeler arası maçlar, haftalık ligler; günlük/haftalık/sezonluk görevlerden aynı ödül yoluna ilerleme; önizlemeli animasyonlu taş stilleri | Oyuncunun arkadaşlarıyla bağı, görünür ilerlemesi ve kişisel tarzı kalıcı değer oluşturur. Ücretli rekabet avantajını örnek alma. |
| Wordle / NYT Games bağlamı | Ücretsiz günlük Wordle; istatistik ve seriler; uygulamada arkadaş karşılaştırması; abonelikte Wordle arşivi ve analiz araçları | Her gün anlaşılır bir neden sun; ustalığı ve sonucu görünür kıl. Ek içerik ve maç sonrası öğrenme ücretli değer olabilir. |

## Bizde zaten olanlar — yeniden icat edilmeyecek

- Günlük Son Harf ve Şifre mücadeleleri, sonuç paylaşımı; günlük mini etkinlikler.
- Görevler, XP, ustalık, başarımlar, galibiyet/günlük serileri, sezon ilerlemesi.
- Puan, lig, eşleşme, rakip geçmişi, rövanş, arkadaş/sosyal ekranları.
- Kulüp listesi, kurma/katılma, üyelik, sohbet, görevler ve mücadeleler; v64 ana menü girişi.
- Beş kişilik kulüp savaşı ve haftalık harita; Taht Savaşı ve diğer arena kuralları.
- Kozmetik katalog, PRO ve sezon bileti altyapısı.
- Sunucu sözlüğü/kelime doğrulama, olay kayıtları, CrashReporter ve Android uygulama çıkış nedeni raporları; Kuşatma öğreticisi.

Kaynakta bulunması, gerçek kullanıcılarla bütün akışın doğrulandığı anlamına gelmez. Gerçek hesaplarla kulübe katılım/kurma, on oyunculu savaş ve fiziksel telefondaki tüm donmalar henüz doğrulanmış değildir.
v64'ün 513 testi ve Android emülatör kontrolü önceki teknik doğrulamadır; bu araştırma yeni Android testi değildir. Hareketli tahta ölçümü geçersiz örnek verdiğinden akıcılık kanıtı sayılmayacak.

## Eksik veya geliştirilmesi gerekenler

| Öncelik | İş | Mevcut temel ve somut fark | Kabul ölçütü |
| --- | --- | --- | --- |
| P0 | Cihazlarda güvenilir maç | Mevcut crash/ANR kayıtlarını sürüm, cihaz, mod ve maç aşamasına bağla; sürükleme/zoom/hamle/Obi efektlerini gerçek telefonda profille. Sunucudan geç gelen yanıt, ağ kesilmesi, arka plan ve çift gönderimi doğrula. | Düşük/orta/üst sınıf cihaz raporu; geçerli hareket örnekleri; aynı hamle yalnız bir kez işlenir; yeniden bağlanınca skor/süre tutarlı; hesap/satın alma kaybı yok. |
| P0 | Ölçülebilir ürün kalitesi | log_app_event ve CrashReporter var. Bunları yok saymadan eksik olay sözleşmesini ve kohort panosunu tamamla. Reklam gösterim/tıklama kancaları NonGameBannerAd.kt içinde halen boş. | İlk açılış → öğretici → ilk biten maç → ertesi gün dönüş; D1/D7/D30, eşleşme bekleme, maç bitirme, ANR, satın alma/teslim oranı tanımlı. Test/admin/bot etkinliği gerçek PvP'den ayrılır. Ham özel sohbet/kelime girdileri gereksiz analitiğe yazılmaz. |
| P1 | İlk dakikada netlik ve tek ilerleme | Kuşatma öğreticisi ve görev ekranı var. Diğer modların ilk deneyimini kısa oynanabilir örneklerle tamamla; ana menüde tek önerilen maç ve bir sonraki kazanımı göster. Mevcut görev/sezon ekranlarını tutarlı hale getir. | Yeni kullanıcı yardım almadan hamle yapıp maç bitirebilir; tek ödül iki kere yazılmaz; arayüz bir sonraki hedefi açıklar. |
| P1 | İçerik ve kelime güveni | DailyWordEvents.kt dil başına 30 sabit ipuculu sözcükten günlük beşli seçiyor; bu bütün oyun sözlüğü değildir. Daha geniş editörlü içerik takvimi, zorluk ayarı ve tekrar denetimi gerekir. Ortak günlük mücadeleler ve paylaşım zaten var. | Türkçe/İngilizce ayrı editör kontrolü, sürümlü içerik, tekrar sıklığı raporu; tüm rekabet modlarında aynı kelime kararı; reddedilen sözcük için anlaşılır gerekçe ve inceleme yolu. Rakibin özel sözlük verisini kopyalama. |
| P1 | Canlı rakip ve adil lig | Mevcut puan/eşleşme sistemini koru; yoğun saatlerde öne çıkan arena ve bekleme süresi görünürlüğü tasarla. Klasik oyunlar erişilebilir kalsın. Bot varsa açıkça etiketle. | Gerçek oyuncu nüfusunda bekleme/puan farkı/maç tamamlama ölçülür; yeni oyuncu ve uzman deneyimi karşılaştırılır; rövanş ve kopma cezaları çift uygulanmaz. |
| P1 | Kulübü günlük hayatın parçası yap | Kulüp altyapısını yeniden yazma. Menüde üyelik, son ortak hedef, aktif arkadaş ve savaş durumunu anlaşılır göster; üye yoksa kulüp keşfine yönlendir. | Gerçek iki kulüp ve on ayrı hesapla katılım → kadro → maç → harita → ödül uçtan uca doğrulanır; yetki, engelleme ve bildirim tercihleri çalışır. Düşük nüfusta mevcut ortak görevler sosyal değer üretir. |
| P1 | Özgün ve tutarlı premium sunum | Açık ahşap Kuşatma tahtası, dik duran okunaklı taşlar, yumuşak gri derz; tüm modlarda aynı malzeme/ışık/gölge dili. Orijinal Obi görünümünü koru, maskot kapatılabilir kalsın. | 360dp genişlik, büyük yazı, düşük efekt ve azaltılmış hareket seçenekleriyle oynanabilirlik; efekt tahtayı/harfi/süreyi örtmez. Güçlü hamle ve final efektleri kısa, farklı ve duruma bağlıdır; her hamlede aynı patlama oynatılmaz. |
| P2 | Satın almaya değer koleksiyon | Mevcut ürün/hakları koru. Birbirine uyumlu tahta + taş + Obi aksesuarı + profil koleksiyonları, koleksiyon tamamlama yolu ve gerçek oyun içi önizleme tasarla. Reklamsız PRO'nun yararını açık göster. | Gerçek varlık ve teslim yolu olmadan ürün sunulmaz; fiyat Play ürün detayından gelir; satın alma/geri yükleme doğrulanır. Sahte indirim/sayaç, ücretli skor ve ücretli rekabet ipucu yok. Fiyat, elde tutma ve memnuniyetle birlikte küçük kontrollü denemelerde ölçülür. |
| P2 | Ustalık ve organik paylaşım | Mevcut metin paylaşımını özgün görsel sonuç kartıyla geliştir; maç sonrası somut bir öğretici not ekle. İsteğe bağlı özel bulmaca/davet bağlantısını ve ek bulmaca arşivini ayrı değerlendir. | Kart cevabı/spoileri sızdırmaz; davet doğru ekrana gider; analiz maç bittikten sonra çalışır; temel adil rekabet ücretsiz kalır. |

## Uygulama sırası ve heyecan

1. **Kalite kapısı:** veri bütünlüğü ve geçerli gerçek cihaz profili; mevcut oyun akışlarının canlı doğrulaması.
2. **Tek oyuncu yolculuğu:** kısa öğretici → tamamlanan maç → sıradaki ustalık ödülü; aynı ilerlemeye hizmet eden günlük/haftalık/sezon hedefleri.
3. **Amiral gemisi:** Taht Savaşı'nı öne çıkar; aynı iki rakip, üç oyun, net seri skoru ve kısa özgün taç töreni. Son saniyeler ve kritik hamleler kademeli ses/haptik/görselle güçlensin; kalan süre okunur kalsın.
4. **Sosyal bağ:** gerçek kulüp testleri, görünür ortak hedef, haftalık etkinlik planı, seçilebilir bildirimler.
5. **Ticari kalite:** önce gerçek ve beğenilen görsel koleksiyon, sonra fiyat/teklif denemesi. Dönüşüm yükselirken maç adaleti ve memnuniyeti düşüyorsa denemeyi durdur.
6. **Büyüme:** paylaşılabilir sonuç ve arkadaş daveti; İngilizce içerik/kelime kuralları editör kontrolünden geçtikten sonra farklı pazarlarda küçük testler.

Başarı göstergeleri birer başlangıç hipotezidir; rakip kıyas verisi değildir.
İlk pilotta sürüm/mod/cihaz kırılımında mevcut durum ölçülsün. D1 ertesi gün, D7 yedinci gün, D30 otuzuncu gün geri gelen ilk açılış kohortu oranıdır.
Maç bitirme = sunucuda sonuçlanmış maç / gerçekten başlamış maç; eşleşme bekleme medyan ve p95 ile raporlansın.
Başlangıç kalite hedefi: çökmesiz oturum en az %99,8; pilotta maçı bitirme en az %95. Cihaz kare süresi hedefleri 60/30 fps seçeneğine göre ayrı belirlensin ve ölçüm geçerliliği raporlansın. Bunlar bugün sağlanmış sonuçlar değildir.
Yalnız gelir artışına göre karar verme; oyuncu dönüşü, tamamlanan maç, iade/şikâyet ve adalet göstergelerini birlikte değerlendir.

## Kapsam sınırları

Bu araştırma APK'yı, canlı veritabanını, satın alma ürünlerini veya Google Play yayınını değiştirmez. Google girişi görevi iptal edildiği için bu plana uygulama işi olarak alınmadı.
Hesaplar, puanlar, mevcut modlar ve haklar korunacak. Otomatik başarı veya dünya birinciliği garantisi yok; hedef gerçek kullanıcı sonuçlarıyla ilerleyen özgün ve güvenilir bir kelime oyunu.

## Resmi kaynaklar

- Wordscapes mağaza sunumu: https://play.google.com/store/apps/details?id=com.peoplefun.wordcross&hl=en&gl=us
- Wordscapes takım turnuvası: https://peoplefun.helpshift.com/hc/en/6-wordscapes/faq/287-what-is-the-team-tournament-and-how-is-it-different-from-the-regular-wordscapes-tournaments/
- Wordscapes koleksiyonları: https://peoplefun.helpshift.com/hc/en/6-wordscapes/faq/299-where-can-i-see-my-portraits-and-butterflies/
- Words With Friends 2 kulüpler: https://www.zynga.com/blog/zyngas-words-with-friends-2-introduces-clubs-social-feature/
- Words With Friends 2 Rewards Pass: https://zyngasupport.helpshift.com/hc/en/63-words-with-friends-2/faq/16921-rewards-pass/
- Words With Friends 2 taş stilleri ve önizleme: https://zyngasupport.helpshift.com/hc/en/63-words-with-friends-2/faq/13585-what-are-tile-styles/
- NYT Games arkadaşlar ve istatistikler: https://thenewyorktimeshelpcenter.helpjuice.com/360052273251-The-New-York-Times-Games-app
- NYT Games abonelik, ücretsiz günlük Wordle ve arşiv: https://thenewyorktimeshelpcenter.helpjuice.com/360011158491-New-York-Times-Games/360052272251-New-York-Times-Games-Subscription

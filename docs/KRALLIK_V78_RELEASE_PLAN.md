# Kelime Tahtı — Krallığın başlangıcı

2 Ocak 2027 • v77 kaynak tabanı: `40c7d50e23cb02af9fa194bb6174ab6a5b7b8291`.
Aday sürüm: 1.0.41 / 78, ayrı geliştirme dalı. Bu belge yayına çıkıldığı anlamına gelmez.

## Kanıt ve koruma

- `main` sürüm kodu 31; eski Claude dalı 68; gerçek v77 dalı `codex/kt77-oyunlar-gorevler`, sürüm kodu 77.
- [v77 yükleme testi](https://github.com/makalega68-source/son-harf/actions/runs/53213215618): GitHub emülatörde v76 → v77 yerinde yükseltme, imza ve dosya geri indirme kontrolü başarılı. Fiziksel Android telefonu veya canlı PvP nüfusunu kanıtlamaz.
- v78 ayrı dalda; paket adı, imza sözleşmesi, hesaplar, sözlük, mevcut oyun kuralları, mevcut satın alma hakları ve canlı DB korunur. Üretim mağazası yayımlanmaz.
- `kt78-candidate.yml`: testler, imza, ABI, sürüm, 100 MB sınırı, dosya bütünlüğü, v77→v78 yerinde yükseltme, ham APK indirip byte karşılaştırma. Ancak bütün adımlar başarılı olursa imzalı test dosyası dağıtılır.

## Yapılanlar (kod düzeyinde)
- Orijinal ceviz/altın/ivory taç markası; mevcut logonun kaynak yolu korunur. Yapay zekâ ile 2 Ocak 2027'de üretilen özgün tasarım; oyunun adı doğru yazılır.
- Ana sayfada Köyüm ve Dünya sohbeti, gerçek rotalar; Maçlarım, Taht, Arkadaşlar, Mağaza ve oyunlar korunur.
- Kulüp ve oyuncu ilk üçü (bu sırayla); sunucu verisi, sıfır puanlı sahte şampiyon yok, bağlantı koptuğunda son alınan sonuç etiketi ve yenileme.
- Köyüm bağımsız kulüp sekmesi; üyelik bulunmadığında açıklama ve mevcut kulüp keşfi. Canlı servis şimdilik üyelik istiyor.
- Köy düzenleme: taslak görünüm, vazgeç, onayla, sunucu revizyonu ve gerçek mühür; zaman aşımından sonra tekrar ücret harcamadan yenile. Hesap verisine yeni şema yazılmaz.
- Eski kulüp kalesi ve haftalık görev akışı yerinde. Yeni UI ve küçük saf model testleri eklendi.

## Ürün hedefi
Kelime ustalığı → adil maç → kazanılan mühür ve kulüp katkısı → fantastik ev/meydan → arkadaşlar, ziyaret, kulüp savaşı → ertesi gün isteğe bağlı yeni görev. Oyuncu istediğinde ara verebilir; ilerleme kaybedilmez. Sade ana menüde birincil hareket oyun veya bekleyen maç; diğer destinasyonlar doğrudan ve anlaşılır.

## Referanslar ve çıkarımlar
- Words With Friends 2, [kulüpler ve haftalık yarışlar](https://www.zynga.com/blog/zyngas-words-with-friends-2-introduces-clubs-social-feature/): arkadaşlar, topluluk, ortak hedefler ve haftalık ligler aynı çekirdekte. Kendi kelime oyunlarımızın üstüne özgün kulüp yolculuğu kur; kaynak, marka veya arayüz kopyalama.
- Clash of Clans, [Clan Games](https://support.supercell.com/clash-of-clans/en/articles/clan-games.html): bireysel görevler ortak ödül ve takım anlamı yaratır. Bizde gerçek maç katkısı ve kulüp kalelerinin gelişimi.
- Hay Day, [dekorasyonlar](https://support.supercell.com/hay-day/en/articles/decorations-3.html): görsel kişiselleştirme oynanışı değiştirmez. Bizde ahşap çatılar, sancak, iç mekân, bahçe, sezonluk koleksiyon ve şeffaf ön izleme.
- Önceki [dünya sınıfı araştırması](world-class-word-game-plan.md) Wordscapes ve Wordle derslerini de kapsıyor. Ticari başarı garantisi veya rakip gelir/retention ölçümü yok; resmi dokümanlarda görülen özellikler ve ürün kararları.

## Sıradaki kabul kapıları
| Aşama | İş | Bitti sayılma koşulu |
|---|---|---|
| 0 | v78 güvenliği | Yeni aday geçerli imzalı APK, v77 üstüne veri kaybı olmadan güncellenir; fiziksel düşük/orta sınıf cihaz ölçümü ayrıca. |
| 1 | Oynanış | Son Harf 3. raund/geri sayım, Kuşatma sürükleme/değişim, Atölye presi ve Kale Meydanı animasyonları; gerçek cihazlarda tekrar, engelleme, ağ kesintisi ve düşük efekt. |
| 2 | Sosyal | Dünya, kulüp ve karşılıklı kabul edilmiş arkadaş özel sohbeti, engelleme/şikâyet/gizlilik, reddedilen bağlantı, spam sınırı ve iki gerçek hesap testi. Özel sohbet altyapısına geçmeden doğrudan mesaj güvenlik politikaları ve sunucu erişimi doğrulanmalı. |
| 3 | Kelime Köyü | 20–40 ev, ayrı PNG/WebP katmanlar, büyük dokunma alanları, kaydırma/yakınlaştırma/arama, gerçek çevrim içi durum, izinli ziyaret. Önce yalnız yerel/debug prototip; hesap ve ekonomi yazmayacak. Sonra eklemeli sunucu verisi ve RLS testleri; eski köy görünümünü koru. |
| 4 | Ev ve atölye | Oynayarak mühür kazan; sabit iç eşya yuvaları, bahçe dekoru, koleksiyonlar. Kaydetmeden/alışverişten önce doğru varlık ön izlemesi, geri alma ve idempotent sunucu işlemi. |
| 5 | Sezon ve mağaza | Açık fiyat, onay, geri yükleme, satın alınan içerik her zaman erişilebilir; lig puanı, harf dağılımı ve rekabet gücü parayla artmaz. Kutu/ödül olasılığına dayalı zorlayıcı harcama yok. |
| 6 | Canlı pilot | İlk başarılı maç, eşleşme süresi, çökmesiz oturum, günlük/haftalık dönüş, gönüllü sosyal etkileşim, iade/şikâyet ve harcama memnuniyeti; hedefler gerçek ölçümle güncellenir. |

Yeni veya değişmiş sunucu özelliği canlıya alınmadan önce izole SQL testleri, iki hesapla yetki testi ve geri dönüş planı şart. Test verileri, botlar ve gerçek oyuncuların sıralaması hiçbir aşamada karışmaz.

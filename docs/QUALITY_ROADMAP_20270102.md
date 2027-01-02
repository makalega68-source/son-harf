# Kelime Tahtı — Dünya kalitesi çalışma kaydı (02.01.2027)

Durum: geliştirme devam ediyor. Bu belge bitmiş oyun veya yayın onayı değildir.
V77 kullanıcı APK'sı SHA-256: `f40539a49e34bcbeb5db7ea29438f35f5a07bbf08b134b66eab478f97599b527`.
APK içindeki derleme commit'i `2338c38be94601668020b3be98922a504ed62a2d`; verilen kaynak ZIP `40c7d50e23cb02af9fa194bb6174ab6a5b7b8291`. GitHub karşılaştırması aradaki üç commit'in yalnız QA iş akışları ve doğrulama scriptlerini değiştirdiğini gösterdi. Paketlenmiş TR/EN sözlük dosyaları kaynakla birebir aynı. V77'nin kullanıcı cihazında açılması yeniden doğrulanmalıdır.

## Kullanıcının kapsamı ve çalışma kuralı
- Tam yaratıcı yetki: mevcut oyun modlarını değerlendirme, gerektiğinde özgün yeni oyun yaratma, başarısız modu revize etme/çıkarma, maskot animasyonu/görseli değiştirme. Mevcut satın alma/ilerleme haklarını koru; ana dal ve çalışan V77 APK'sını değiştirme.
- Üç güçlü kelime oyunu ve oyuncu yorumlarını incele; tutma, geri dönüş, rekabet, sosyallik, kulüp, içerik, görsel ve ses kalitesi. Başka oyunların sanatını, ekranını, düzeyini veya özgün kimliğini kopyalama.
- Türkçe/İngilizce ayrı kanonik sözlük; geçerli ve bol kelime üreten harfler; eşit rekabet; aynı harf multisetinin art arda dönmemesi; sözlük ve oyun kuralı testleri. Sırf daha fazla kelime için sözlüğe doğrulanmamış giriş ekleme.
- Köy, ev, saray, kulüp, komşu ziyaretleri, eşya yerleştirme, oyun içi animasyonlar, aksiyonlar, sesler ve sunucu güvenliği eksiksiz kapsamda. Asker yürüyüşü ve mevcut maçlar bozulmadan ilerle.
- Her değişiklik ayrı dalda, tekrar üretilebilir test/kanıt kaydıyla. Gerçek veriler yoksa sahte sıralama veya gerçek oyuncu gösterme. Yeni test APK'sını doğrulamadan teslim etme. Gereksiz onay soruları yok; platform erişim engellerini açıkça bildir.

## Rakip analizi — ilk araştırma, kesin aktif kullanıcı sıralaması değildir
[AppWinners dünya Android kelime kategorisi gelir sıralaması](https://appwinners.eu/charts/android/ww/grossing/game-word) taranan tabloda Solitaire Associations Journey, NYT Games ve Wordscapes ilk üçte yer aldı. Bu, kullanım sayısı/oyuncu memnuniyeti sıralaması değil; tek platform ve gelir ölçütüdür. Kategori karışımı nedeniyle ek olarak Türkçe ve sosyal kelime oyununa doğrudan yakın iki örnek incelendi.

| Oyun | Gözlenen güçlü mekanik | Örnek yorumların işaret ettiği risk | Kelime Tahtı için özgün karar |
|---|---|---|---|
| [Solitaire Associations Journey](https://play.google.com/store/apps/details?hl=tr&id=com.hitappsgames.wordsolitaire) | Kısa, anlam ilişkisine dayalı karar zincirleri, ilerleme | Türkçe mağaza yorumlarında oyun içi reklam bölünmesi ve tıkanan ilerleme şikâyeti | Maç içinde zorunlu reklam yok; dil başına çözümü kanıtlanmış özgün görevler. Anlam ilişkisi modu ancak editoryal doğrulamadan sonra. |
| [NYT Games](https://play.google.com/store/apps/details?id=com.nytimes.crossword) | Günlük taze bulmacalar, farklı zorluklar, arkadaş skorları ve seri takibi | Eşitlik için günlük yarış planı ve skor doğrulaması şart; bu oturumda yorum örnekleri yeterli değil | Mevcut günlük yarış/turnuva korunur; aynı gün aynı kanıtlanmış plan; kişisel rekor + arkadaş karşılaştırması. |
| [Wordscapes](https://play.google.com/store/apps/details?id=com.peoplefun.wordcross) | 100M+ Play indirme bandı; hızlı anlaşılır kelime kurma, sakin görsel ortam, uzun ilerleme | Mağaza örnekleri: doğru kelimenin reddi, reklam sıklığı ve reklam ödülünün kaybolması | Kanonik sözlük, bol çözüm, kayıp ödül/girdi riski için güvenli idempotent kaydetme; maç dışı isteğe bağlı reklam prensibi. |
| [Words of Wonders](https://play.google.com/store/apps/details?id=com.fugo.wow) | Kelime kurma ile tematik keşif ve ilerleme | Örnek yorumlar çok sık reklamdan yakınıyor | Köy/ev/saray özgün keşif ve kişisel ilerleme; oyun akışı kesilmez. |
| [Words With Friends](https://play.google.com/store/apps/details?id=com.zynga.words3) | Arkadaş/ailenin davet edilmesi, eşleşme ve bot antrenmanı | Sosyal etkileşim gerçek kullanıcı ve güvenilir eşleşme gerektirir; geniş yorum örneklemi henüz yok | Gerçek rakip, açıkça etiketli AI, kulüp görevleri, rakip tekrar maçı, eşit başlangıç; engelleme/şikâyet, gizlilik. |

Gözlemler ürün hipotezleridir; kullanıcı tutma etkisi gerçek oyuncu verisiyle ölçülmeden nedensel sonuç iddia edilemez. "En çok oynanan" hedef, garanti değildir. Başarı ölçümü: maç tamamlama, ilk kelimeye süre, geçersiz kelime itirazı, tekrar maç ve 1/7/30 gün geri dönüş, kulüp katılımı, gönüllü ziyaret, düşük donanım FPS/ANR. Ölçüm kişisel veri ve içerik toplamadan, gerekli izinlerle uygulanır.

## Tamamlanma sırası / kabul kapıları
1. V77 başlatma/soğuk başlangıç, önceki sürümden imzalı geçiş ve veri koruma; devir paketi ve sözlük kaynaklarını karşılaştır.
2. Önceki ayrı geliştirme dalındaki haftalık gerçek üç kulüp + üç oyuncu, logo ve Android derleme/test sonuçları; Obi görsel/animasyon ve asker yürüyüşü regresyonu.
3. Kelime motorları: yerel Akıl Savaşı ve Atölye başlangıç havuzu zenginlik/tekrar testi; Atölye harf yenilemelerinde aynı kalite kapıları (bu değişiklik); Son Harf zincir çıkmazı ve Kuşatma harf dağıtımı; lisanslı kanonik TR/EN sözlük editoryal kontrolü; istemci/sunucu/AI paritesi. Günlük ve eşli sıralamalı maçlar yalnız sunucu otoritesiyle.
4. Mod bazında öğrenilebilirlik, tekrar süresi, rekabet, zorluk, ses ve hata analizi; yetersiz mod ancak güvenli göç ve testten sonra değiştirilir. Yepyeni oyun fikri: işbirlikli Kelime Kervanı (kulüp üyeleri tekil, doğrulanmış görevlerle ortak yolculuğa katkı sağlar), prototip ve test olmadan yayınlanmaz.
5. Ana menü, logo, Obi/diğer maskotlar, özgün görsel kimlik, okunurluk, erişilebilirlik, ses ve azaltılmış hareket tercihi; mevcut asker yürüyüşü korunur.
6. Köy/ev/saray: ayrı gezilebilir harita, kamera, arama, gerçek oyuncu ve gizlilik kontrollü ziyaret; eşya envanteri, yerleştirme/taşıma/kaldırma, katmanlar ve sahiplik; gerçek ilerleme ve ekonomi. Kullanıcının görsellerini tasarım referansı al; prototipteki temsili veriyi canlı sürümde kullanma.
7. Kulüp: ortak amaç, davet, karşılıklı işbirliği, sıralama ve gerçek ziyaret; kötüye kullanım ve engelleme; günlük/haftalık taze içerik. Kozmetik ilerleme rekabet gücü satın aldırmamalı.
8. TR/EN cihaz testleri (telefon/tablet, küçük ekran, düşük donanım, çevrimdışı, yavaş ağ), ses/animasyon, tüm oyun regresyonları, sunucu güvenliği ve veri göçü. Onaylanmış imzalı test APK'sı; mağaza yayını ayrı süreç.

## Bu değişiklik
- Yerel iki modun ilk 7 taşı: >=20 eşsiz kanonik 3–7 harfli kelime; >=8 kısa (3–4); >=5 uzun (5–7); >=1 yedi harfli kelime. 2–4 sesli, >=5 ayrı harf türü, en fazla 2 kez tekrarlanan tekil harf. Bu eşikler tasarım hipotezidir; gerçek kullanıcı ve zorluk ölçümüyle değerlendirilecek.
- Son 64 gösterilen harf kümesi dil/mod bazında cihazda saklanır; anagram tekrar sayılır. Yetersiz sözlüğe kolayca yanlış/uydurma kelime eklemek yerine güvenli başlatma hatası.
- Günlük ve sıralamalı algoritma, puanlama, economy, sunucu ve V77 APK değişmedi. Yerel antrenmanda sonraki görev setleri ve harf yenilemeleri de bu kalite eşiğine yönlendirilir; önce tutulmuş taşları korumayı dener, gerekirse görevleri çözülebilir tutan farklı tam havuza geçer. Seyrek istisnalarda çözülebilirlik öncelikli geri dönüş yolu kalır.
- Android/Kotlin birim testleri CI'da doğrulanacak. Python bağımsız denetimi paketlenmiş sözlüğün kombinasyon kalitesini ölçer fakat Android testi yerine geçmez. Kullanılan sözcüklerin her birinin editoryal doğruluğu bu denetimle kanıtlanmaz.

### Bağımsız denetim sonucu
`python scripts/audit_workshop_rack_quality.py` başarıyla çalıştı.
| Dil | Dengeli aday | Kalite eşiğine uygun aday | Deneme | Min–maks kelime | Ortalama | Son 64 içinde tekrar |
|---|---:|---:|---:|---:|---:|---:|
| Türkçe | 5.923 | 4.112 | 300 | 20–114 | 42,7 | 0 |
| İngilizce | 9.482 | 7.351 | 300 | 20–132 | 52,6 | 0 |
Aynı dengeli aday havuzunda kalite filtresi öncesi Türkçe minimum 2, İngilizce minimum 4. Bu sayılar yalnız paketlenmiş sözlük ve simülasyon içindir; canlı sunucu sözlüğü, gerçek Android ve sözcüklerin tek tek editoryal doğruluğu ayrıca doğrulanmalıdır.
Önceki geliştirme dalı commit'i `a3d7502d49bf9cec26688f7a0d8ed869ad942cac` için GitHub workflow `53291775020` başarılı bulundu (yeni harf değişikliğinin testi değildir).

### İkinci denetim ve devam engeli
- `python scripts/audit_server_word_racks.py`: kaynak migrasyonundaki Arena seçimleri yalnızca **6 TR / 4 EN** farklı harf kümesinden oluşuyor. Kelime seçenekleri yüksek (TR 66–119; EN 104–131) ama tekrar riski ciddi. Ranked Atölye bankasında TR `papatya` 12, EN `seekers` ve `quality` 16 seçenek veriyor. Canlı veritabanındaki durum bu kaynak gözleminden çıkarılamaz. Bankaları sunucuda genişletmeden önce kanonik sözlük ve eski maç planı paritesiyle izole SQL testleri gerekli.
- Mevcut bot sözlük sunum filtresi yerel Akıl Savaşı'na bağlandı; oyuncunun kabul edilen sözcük listesi bundan etkilenmez. Bunun için ayrı Kotlin regresyon testi eklendi.
- Mevcut 6 Python sözlük denetim testi geçti. Mevcut 18 oyun ses efekti, 8 savaş ses efekti ve 8 kaynak çerçeve görseli doğrulama kapıları geçti. Bunlar Android ekran ve audio playback testleri değildir.
- Android derleme komutu çalıştırıldı; ortamda Android SDK/Gradle dağıtımı mevcut değil ve Gradle indirmesi "Network is unreachable" ile durdu. Yeni Kotlin testleri henüz çalıştırılamadı.
- Önceden var olan ayrı GitHub dalı `codex/kt77-native-restoration-20270102` değişmeden bırakıldı. Yeni kaynak kodu aktarımı güvenlik onayıyla engellendi. GitHub'a yazmak için hedef repo için açık aktarım izni gerekir. Canlı Supabase ayarları ve ana dal değiştirilmedi. Bu noktada yerel yama, kaynak belgeleri ve denetim sonuçları korunmuştur.
- İlk sıradaki sonraki adım: yamayı doğrulanmış restorasyon dalı üzerine uygulayıp `:app:testDebugUnitTest :app:compileDebugKotlin` çalıştır; sonra uygun Android cihaz testini tamamla. Sonraki set/refill, çevrim içi bankalar, Son Harf/Kuşatma, köy, sosyal sistemler, dekorasyon, maskotlar ve APK tamamlanmadı. Bunları ROADMAP kabul sırasına göre tamamla; eski harf planlarını ve kayıtları bozma.

### Doğrulanmış restorasyon dalına entegrasyon
- Önceki kayıtlar tarihsel durumdur. Yama V77 tabanlı ayrı restorasyon dalına 02.01.2027 tarihinde uygulandı. Ana V77 dalının HEAD'i tekrar `40c7d50e23cb02af9fa194bb6174ab6a5b7b8291` olarak kontrol edildi.
- 300 TR + 300 EN başlangıç havuzu bağımsız Python denetimi tekrar çalıştırıldı ve aynı sonuçları verdi. Sunucu kaynak denetimi de tekrar geçti; canlı Supabase doğrulanmadı veya değiştirilmedi.
- Oynanan sözleri hariç tutan yenileme eşiği ve görev çözülebilirliği, gün içi görev setlerinin değişimi ve 144 simüle Kotlin oyun hamlesi için regresyon testi eklendi; CI sonucu bu kayıt oluşturulurken bekleniyor.
- Bu değişiklik üretim yayını, telefon testi, sözlükteki her kelimenin editoryal doğruluğu veya APK açılma sorununun çözümü değildir.

### Atölye ve Akıl Savaşı Android derleme kapısı
- GitHub restorasyon dalı commit'i `141a159e6509809b6554986a508fbf8c5b7cdc53`: [53295110597](https://github.com/makalega68-source/son-harf/actions/runs/53295110597) **başarılı**. Derleme ve tüm debug birim testleri (yeni 600 başlangıç denemesi ve 144 antrenman hamlesi dahil), bağımsız Python sözlük denetimleri, ses ve varlık denetimleri geçti. APK yayınlanmadı.

### Kuşatma yerel açılış kalitesi
- Önceki açılışın bağımsız 1000 torba simülasyonunda 2000 raftan TR 55, EN 28 raf 3+ harfli dört kelimeye ulaşamadı. TR 97, EN 64 raf en az 4 harfli tek bir kelime bile kuramıyordu. Yalnız yerel simülasyon; sunucudaki gerçek dağılım değildir.
- Yeni yerel Kuşatma açılışında oyuncu ve AI için aynı kurallar uygulanır: iki ayrı 7 taş grubundan her biri en az 12 kanonik kelime, en az 4 tane 3+ ve 1 tane 4+ harfli kelime; 2–4 sesli, en az 5 farklı harf, harf başına en çok 2 tekrar. İki tarafın seçenek sayısı oranı en çok 3. Son 64 oyuncu açılışı tekrar kullanılmaz. 98 gerçek taşın tamamı korunur; sonraki çekilişler, mevcut maçlar, çevrim içi plan ve puanlama değiştirilmez.
- Sözlük yoksa veya 128 denemede koşullar karşılanmazsa yeni maç başlatılmaz; gerçek hata ve tekrar deneme sunulur. Açılış hazırlanırken kullanıcı bekleme durumunu görür. Bu değişiklik yerel antrenman ve açıkça etiketlenen yerel AI yedek maçı için geçerlidir.
- Bağımsız 1000 TR + 1000 EN torba denetimi: TR 2000 raf min 12, ortalama 35,9; EN 2000 raf min 12, ortalama 40,5. Her iki dilde tekrar ve taş kaybı 0; en yüksek 13/15 deneme. Kotlin ve fiziksel telefon testi ayrıca doğrulanmalıdır.
- V77 APK'daki altı ARM64 ELF kütüphanesinin PT_LOAD hizalaması 16384 bayttır. ZIP içinde sıkıştırılmış ve kaynak legacy packaging ile çıkarılır. Bu statik ölçüm fiziksel cihazda 16 KB çalışma kabul testi veya açılmama nedeni değildir.

### Kuşatma ikinci Android kapısı
- Commit `30dbbed54d23785330453e462833b6a527d0205d`: [53295974247](https://github.com/makalega68-source/son-harf/actions/runs/53295974247) **başarılı**. Önceki bütün debug testlerine ek olarak yeni Kuşatma açılış denetimi, Kotlin torba/sözlük/eşitlik testleri ve derleme geçti. Fiziksel telefon testi değildir.

### Son Harf ipucu güvenliği ve Obi arşiv dönüşü
- Son Harf'te eski kod yerel cevabı bulmadan özgür ipucu hakkını, video ile kazanılmış ipucunu veya 25 Son Coin'i tüketebiliyordu. Yeni kod önce kanonik, kullanılmamış ve sunucunun geçerli saydığı cevabı bulur; sıra değiştiyse veya doğrulama yoksa harcama çağrısı yapmaz. Ücretsiz/ücretli hakların mevcut RPC'leri ve fiyat değişmedi. Satın alma RPC'siyle doğrulamanın tek sunucu işlemi olması henüz sağlanmadı; canlı uçtan uca eşzamanlılık testi gerekli.
- Paketli TR sözlüğünde Ğ ile başlayan kelime 0, Ğ ile biten kelime 45; İngilizcede X ile başlayan 38. Bu çıkmazlar gerçek Son Harf kuralları için stratejik; AI başlangıç zorluğunda aşırı kullanımı ayrı kaynak/sunucu testi gerektirir. Canlı algoritma değiştirilmedi.
- Kullanıcının eski Obi isteği için kaynak arşivindeki `4d3fa0c` dalı seçildi: 768px saydam cam gövde ve saç tutamı Git blobları orijinaliyle birebir aynı. Yalnız ORB maskotunda kullanılır; mevcut dinamik göz, el, duygu, dokunma, orbit ve şapka animasyonları korunur; diğer satın alınmış maskotlar ve sahiplik verileri değiştirilmedi. Görsel seçim mevcut arşivdeki doğrulanmış eski dal esas alınarak yapıldı; kullanıcının kastettiği tam görsel olduğunun gerçek Android ekranından kontrol edilmesi gerekir.
- CI'ya iç kullanım için debug emulator açılış/yeniden açılış, Obi GPU/yazılım görselleri, ana sayfa ve yerel oyun UI testleri eklendi. Yalnız ekran görüntüleri ve test kayıtları saklanır; release imzası kullanılmaz, APK yayınlanmaz. Yeni testlerin sonucu bu commit oluşturulurken bekleniyor.

### Son Harf ve Obi derleme kapısı
- Commit `38ccb5a44bad597f2bc2d62174bfa76584e3d3a7`: [53297022338](https://github.com/makalega68-source/son-harf/actions/runs/53297022338) **verify** işi başarıyla tamamlandı; Kotlin derlemesi ve tüm birim testleri geçti. Ayrı `runtime` işi hâlâ devam ediyor; gerçek Android görüntüsü bu kayıt oluşturulurken görülmedi.

### Oyun kataloğu ve anlaşılır ödüller
- 14 modun hiçbiri silinmedi, mevcut rotalar korundu. Filtrelenmemiş listede Ana oyunlar, Arena ve kulüp savaşları, Günlük kısa oyunlar ayrımı var. Arama ve mevcut tek kişi/düello/takım/hızlı filtreleri çalışmaya devam eder.
- Karta ilgili oyunun tamamlanmamış gerçek günlük/haftalık görevi eklenir: sunucunun verdiği görev adı, mevcut ilerleme, hedef ve tamamlanınca alınacak Son Coin. Ödül maç başına garanti değildir. Tamamlanmış, alınmış, sıfır ödüllü, başka oyuna ait veya tanımsız rota görevi kartta gösterilmez. Bağlantı hatasında rakam uydurulmaz; güncel yeniden deneme çağrısı var.
- Supabase yönetim bağlantısı 02.01.2027 tarihinde bağlı bulunmadı; canlı iki hesap/sıralama/ödül testi henüz yapılamadı. Kaynak kodda kullanılan mevcut RPC dışında üretim erişimi, veri değişikliği, fiyat veya imza değişikliği yapılmadı.
- Yeni katalog bölümleme/ödül seçimi için regresyon testleri ve debug Android gerçek menü/takım filtre testi eklendi. Yeni CI sonuçları bekleniyor; önceki test işinin iptal edilmemesi için CI eşzamanlılık anahtarı kaynak commit'ine göre ayrıldı.

### Çevrim içi harf bankası hazırlığı (henüz devrede değil)
- `python3 supabase/reports/kt77_candidate_rack_bank_audit.py` çalıştırıldı; bağımsız multiset karşılaştırmasıyla 256 TR + 256 EN aday seçildi, rapor dosyası `supabase/reports/kt77_candidate_rack_bank_audit.json`. TR 2214 uygun aday, seçilenlerin min/ortalama/maks kelime sayısı 30/51,7/119; EN 5079 uygun aday, 30/63,0/164. Her iki dilde 3–7 harf aralığının her uzunluğu mevcut, yinelenen multiset 0. Sözlük dosyası ve aday bankanın SHA-256 özeti raporda.
- Bunlar üretim bankası değildir. Gelecekteki gizli maç planları / tanık kelimeler doğrudan istemciye veya rapora eklenmedi. Canlı sunucunun sözlük izinleri ve değişiklikleri görülmeden migration uygulanmayacak.
- Supabase bağlantısı sağlanınca ilk güvenli sıra: salt okunur olarak mevcut RPC tanımlarını, sözlük ve haftalık sıralama/kulüp verisi yetkilerini denetle; izole PostgreSQL'de mevcut fixture'ları ve yeni private aday bankayı test et; Arena yeni raundları için aynı iki taraf rafı ve yinelenmeme, ranked turnuva için mevcut cohort planının değişmemesi, eski transcript/puan ve kullanıcı haklarının korunması. Ardından yalnız onaylı sunucu ortamında uygulama. Canlı veri değişikliği bu aşamada yok.
- Menü commit'i `e541ff8feef0d0f6c57f1bbce6df2d057513c58e` için QA [53297643865](https://github.com/makalega68-source/son-harf/actions/runs/53297643865) başlatıldı. Asıl V77 kaydı `40c7d50e23cb02af9fa194bb6174ab6a5b7b8291` tekrar uzak dalda doğrulandı.

### Emülatör ilk sonuç ve test düzeltmesi
- [53297022338 runtime](https://github.com/makalega68-source/son-harf/actions/runs/53297022338): debug APK derlendi/kuruldu, gerçek launcher ilk açılış (13,8 sn gözlem; ardından kontroller) ve force-stop sonrası soğuk yeniden açılış (13,2 sn gözlem; ardından kontroller) **başarılı**; logda her iki PASS mevcut. Godot Kale Meydanı testleri (asker ayrışması, ok/taş atışı, köprü geçişi, zafer dahil) da debug derlemede başarılı. Fiziksel telefon sonucu değildir.
- Runtime işi daha sonra **başarısız**: test Obi için review_stage=obi-materials göndermiş, gerçekte o debug sahnesi game_stage ile açılır. Yanlış mağaza fixture'ının metinleri geldi; Obi görünümü test edilmedi. Eski geniş test paketi de V77'nin yeni ana menüsü öncesindeki "Yeni Oyun/Oyunlarım" etiketlerine dayanıyor. Testi gerçek V77 "Oyunlar" navigasyonu ve doğru Obi sahnesine göre düzelttim; gerçek yerel AI, Kuşatma, Son Harf debug tuş/3. raund kontrolü bağımsız çalışır ve başarısız testler görünür kalır. Canlı maç veya fiziksel telefon testi olarak sunulmaz.
- [53297643865 verify](https://github.com/makalega68-source/son-harf/actions/runs/53297643865) katalog dahil bütün derleme/birim testleri **başarılı**; önceki yanlış test yönlendirmesini içeren runtime ayrı, düzeltilmiş script yeni QA gerektirir.

### Ayrı sunucu regresyon kapıları
- Restorasyon dalında dokuz mevcut GitHub iş akışını etkinleştirdim: Arena/haftalık kişisel rapor ve kulüp ligleri, ayrı HTTP/JWT kulüp ve sohbet testi, Atölye ranked/daily transcript/puan aritmetiği, Kuşatma açılış/taş koleksiyonları, Son Harf eşzamanlı final/timeout. Mevcut fixture'lar, SQL migration'lar, test koşulları ve üretim dalı değiştirilmedi. Arena'nın canlı Supabase işi yalnız eski açıkça tanımlanan dallarda çalışabilir; restorasyon dalında atlanır. Diğer işler geçici PostgreSQL, kulüp HTTP testi loopback PostgREST kullanır. Bu çalışma canlı hesaplara erişmez.
- Yeni Android rota düzeltmesi uzak commit `2ef597c4ef2c288709eecca090c22edfab52dd68`, [53298786531](https://github.com/makalega68-source/son-harf/actions/runs/53298786531): yeni CI başlatıldı; sonucunu görmeden başarı ilan edilmeyecek.

### Açılış dayanıklılığı
- V77'de kozmetik/taş/rozet ve profil önbelleği tek koruma bloğundaydı; bir adım hata verince diğerleri atlanabiliyordu. StableV1App ikinci yüklemesinde de bu koruma yoktu. Adımlar birbirinden ayrıldı. Bozuk önbellek verisini silen ya da satın alımı değiştiren yeni yazma işlemi yok.
- Okunamayan "oturumu hatırla" tercihi artık otomatik oturum kapatma izni kabul edilmiyor. Var olan misafir/üyelik oturumu korunuyor. Otomatik oturum geri yükleme 9 sn ile sınırlı, başarısız/ağ kesintisinde mevcut geçerli oturum yeniden kontrol ediliyor; yoksa mevcut giriş ekranı açılıyor. Dış yaşam döngüsü iptali yeniden fırlatılıyor. Yeni hesap oluşturma, imza, parola, oturum kapatma politikası veya sunucu işlemi eklenmedi.
- Beş davranış birim testi ve okunamayan tercih regresyon kontrolü eklendi. Bu geliştirme fiziksel telefondaki V77 sorununun kesin nedeni olarak gösterilemez. Yerel Android SDK/Kotlin derleyicisi bulunmadığından yeni GitHub derleme ve emülatör başarısı bekleniyor.

### Doğrulanan izole sunucu testleri
- Dokuz işin tamamı başarılı: [Arena/haftalık/lar](https://github.com/makalega68-source/son-harf/actions/runs/53299059191), [kulüp REST ağı](https://github.com/makalega68-source/son-harf/actions/runs/53299059091), [Atölye puan](https://github.com/makalega68-source/son-harf/actions/runs/53299059110), [Atölye ranked](https://github.com/makalega68-source/son-harf/actions/runs/53299059082), [Atölye günlük](https://github.com/makalega68-source/son-harf/actions/runs/53299059178), [Kuşatma açılış](https://github.com/makalega68-source/son-harf/actions/runs/53299059138), [Kuşatma koleksiyon](https://github.com/makalega68-source/son-harf/actions/runs/53299059087), [Son Harf final](https://github.com/makalega68-source/son-harf/actions/runs/53299059081), [Son Harf zaman aşımı](https://github.com/makalega68-source/son-harf/actions/runs/53299059078).
- Arena işinde SQL ve eşzamanlı eşleştirme başarılı, canlı Supabase adımı atlandı. Logda NFC/TR karakterleri, kulüp haftalık sıralaması ve eşitlik, kulüp sahibi/emblem izinleri, beş Arena modu, 5v5 ve ödül tekrarı, mevcut bakiyelerin değişmemesi başarılı. Ayrı REST işi 11 izole dünya sohbeti oturumu (tekrar, paralel gönderim, çift yönlü engel) ve 10 izole kimlikle 5+5 kulüp savaşı, 10 eşzamanlı benzersiz hamle, puan/tekrar, yabancı erişimi, kale/taht verisi kontrolünü geçti.
- Son yeni ana ekran sıralamasının tam RPC'leri `weekly_top(3)`, `my_weekly_rp()` ve `get_club_directory_v1(3)` için ayrı geçici PostgreSQL fixture/test eklendi. Orijinal migration/view/fonksiyonları kullanır: ilk 3, puan aritmetiği, önceki hafta, yarım maç, beraber puan, avatar gizliliği, sıfır aktivite ve erişim izinlerini denetler. Üretim verisi değil, programatik oluşturulmuş test kayıtları. Kaynakta oyuncu RP'si klasik Son Harf maçlarından ve DB hafta başlangıcından; kulüp puanı İstanbul hafta başlangıcından hesaplanıyor. Canlı sistem ve ödül kuralları doğrulanmadan bu farklılık değiştirilmedi. Yeni test sonucu bekleniyor.
- Açılış iyileştirmesinin uzak commit'i `523053849fd8386e5addaf4ad09a11d6bd15f382`, [53299437401](https://github.com/makalega68-source/son-harf/actions/runs/53299437401). Önceki düzeltilmiş test rotasının derleme/birim işi başarıyla bitti; Android runtime ayrı sürüyor.

### Ana ekran RPC ve gerçek Android ekranı sonuçları
- [53299904611](https://github.com/makalega68-source/son-harf/actions/runs/53299904611) **başarılı**: tam V77 ana sayfa RPC'leri, RP/puan, ilk 3, önceki hafta/durum, tie, avatar gizliliği, kendi RP'si ve yetki kontrolleri. Canlı Supabase bağlantısı değil.
- [53299437401 verify](https://github.com/makalega68-source/son-harf/actions/runs/53299437401) **başarılı**: açılış korumaları ve yeni birim testleri derlendi/geçti. Ayrı runtime işinin tamamlanması bekleniyor.
- [53298786531 runtime](https://github.com/makalega68-source/son-harf/actions/runs/53298786531) **kısmi geçiş, toplam başarısız**. Gerçek launcher ve force-stop açılış, Obi GPU/uyumlu çizim, ana katalog ve Takım filtresi, yerel Kuşatma'da sözlük kelimesiyle merkez hamlesi, 3. raund gerçek 10→0 hazırlık ve 15→14 hamle sayacı PASS. Crash log sıfır bayt. Ekran görüntüsü arşivi GitHub Actions artifact'inde görüldü. Godot sahne/asker/atış/köprü denetimleri geçti. Kullanıcının fiziksel cihazı değildir.
- Atölye testi eski “KELİMENİ KUR/GÖNDER” kontrolünü arıyordu; gerçek ekranda mekanik pres ve “KELİMEYİ BAS” var. Son Harf testi eski sabit koordinatından A yerine Q tuşuna fiziksel dokundu; gerçek görüntüde “MQ / Geçersiz karakter var” gösterildi. Bu uygulamanın klavye harf eşleşmesinin yanlış olduğuna değil, testin yanlış koordinatına kanıt. İkisi de henüz başarılı olarak sayılmıyor.
- Atölye testini gerçek pres düğmesine uyarladım; Son Harf debug fixture'ında mevcut Compose klavye ölçüm geri çağrısını kullanarak her tuşun güncel fiziksel koordinatını kaydettim. Test sadece gerçek ADB dokunuşları ve her harften sonra gerçek fixture durumunu doğrular; release çağrıları bu ölçüm parametresini kullanmaz. Yeni düzeltme yeniden derlenip çalıştırılacak.

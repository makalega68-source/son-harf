# Kelime Tahtı • Görsel üretim standardı 01

Bu belge üretim öncesi tasarım kararıdır. Son Harf kabul testleri tamamlanana kadar uygulamada yeni rota, sunucu kaydı veya mağaza ürünü açılmaz.

## Dünyanın imzası

Sıcacık Kelime Mahallesi çizimindeki açık kitap ve tüy kalem, meydandaki çeşmenin üstünde durur. İlk görüşte yön bulmayı bu siluet sağlar. İki yanda üçer ev, sol altta çizgili tenteli dükkân, sağ altta haftalık sıralama, köprü başında etkinlik panosu vardır. Çevre yolları diğer evlere ve parka uzanır. Taş döşeme, çeşmede daireler, evlere giderken iki kişinin yan yana yürüyebileceği patikalar oluşturur. Çit kapıları patikayla buluşur. Ev önünü kapatan ağaç veya pano kullanılmaz.

Sıcak ve Renkli Kelime Atölyesi çiziminde ahşap çalışma masası merkezde, arkada gün ışığı alan pencere, sol duvarda kitaplar, sağda ödül vitrini, aşağıda dinlenme köşesi vardır. Şömineye ve Obi'nin yatağına giden yollar açık kalır. Dışarıdaki meşe kapı, pirinç kulp ve yaprak motifi içeride tekrar eder. Ana oyun adı Kelime Tahtı, kişisel mekân Atölyem, maç modu Kelime Atölyesi olarak ayrılır.

## Kamera ve malzeme

- Dikey telefonda 1080 × 1920 tasarım alanı. Sistem çubukları ve mevcut alt menü dışındaki alanı kullan. Haritayı esnetme. Dar cihazda kenarlara kaydır. Konseptteki ikinci alt menüyü kopyalama.
- Dışarıda sabit, ufuktan yaklaşık 35° aşağı bakan paralel kamera. Düşey duvarlar dik kalır. Kapılar izleyiciye dönüktür. İç mekânda masa yüzeyini okumak için ayrı bir 50° kamera kullan. Bir sahnenin tüm parçaları aynı kameradan çıkar.
- Sol üstten sıcak gün ışığı, sağ alta yumuşak gölge. Saçak altında ve zemine temas eden kenarda dar koyu bant. Gece aynı geometri, soğuk ortam ve bağımsız pencere ışığı maskesi. Koyu temada metin bir plaka üstünde kalır.
- Ana tonlar kiremit #B95142, kireç sıva #F1DAB9, ceviz #68422D, yaprak #486446, gölet #387B90, pirinç #C99243. Taş kenarı kırık, ahşap damarı lif yönünde, kumaş kıvrımları ağırlığa uygun olmalı. Kristalin kenarları ışığı kırar, altın oyma yansımaları taşır.
- İlk evde tek kat, iki pencere, kiremit çatı, alçak ahşap çit, iki çiçeklik. Ödül kaidesi, kule ve arma yok. Tüm yeni oyuncular aynı başlangıç setini alır.

## Modüler teslim

| Parça | Önerilen kaynak alanı | Bağlama noktası | Kural |
|---|---|---|---|
| Ev gövdesi, çatı, pencere ışığı, sancak | 768 × 768 | kapı eşiği (384,640) | Tüm katmanlarda aynı kılavuz ve boşluk |
| Bahçe ve çit | 768 × 768 | kapı eşiği (384,640) | Ön ve arka çit ayrılır |
| Çeşme ve kitap | 768 × 896 | taban merkezi (384,752) | Su animasyonu ayrı maske |
| Masa ve varyantları | 640 × 448 | ön ayaklar ortası (320,384) | Sandalye arka katmanda, yüzey eşyaları ayrı |

Şeffaf WebP veya PNG. Dışa aktarım kırpılırsa kırpma ofsetini sakla. Grafiklere kullanıcı adı, fiyat, puan, yazı veya düğme gömme. Varlık kaydında kalıcı kimlik, sürüm, kategori, katman, çizim sırası, boyut, bağlantı noktası, dokunma çokgeni, uyumlu yuvalar, nadirlik, hak kaynağı ve isteğe bağlı animasyon yer alır. Satın alma yetkisini sunucu verir.

Zemin → yol → temas gölgesi → arka bahçe → gövde → çatı → ışık → sancak → ön bahçe → ad etiketi. Komşu nesneleri taban yüksekliğiyle sırala. Dokunmayı ters çizim sırasında, kamera dönüşümünü geri alarak çöz. Saydam kenar boşlukları komşu evin seçimini engellemez. Hareket veya iki parmakla yakınlaştırma sonunda ziyaret başlatma. Küçük ölçekte en az 48 dp hedef için etiketleri seyrekleştir. Çevrim içi durumun metin karşılığını ekle.

## v69 uyumu ve kabul ölçütleri

- house 0 başlangıç evi, 1 dağ evi, 2 konak, 3 sancaklı köşk. Mevcut ilerleme ve mühür bakiyesi korunur. İlk girişte tekrar ücret alma. Yeni kozmetik seçimleri ilerlemeden ayrı tutulur.
- roof 0/1/2 kiremit, petrol, mor. banner 0/1/2 mavi, kırmızı, mor. night mevcut gece tercihi. Kulüp seçimini kişisel mülkiyetle karıştırma. Çakışan yerel kayıtları sessizce ezme. Ağ yoksa eldeki son doğrulanmış görünümü koru. Hakları ilk açılışta sıfırlama.
- Mahalle görünümünde yalnızca ziyaret için izin verilen dekorasyonlar ve herkese açık bilgiler okunur. Engellenmiş oyuncuyu arama, ziyaret ve düelloda gizle. Çevrim dışı evi ziyaret etmek çevrim içi durumunu değiştirmez.
- Örnek mahalle çevrim dışı ayrı veri kümesinde çalışır. Gerçek hesap, ödül, para ve satın alma çağrısı yapmaz. Ön izlemeyi iptal etmek tüm seçimleri geri alır. Evler oyun puanını değiştirmez.
- İlk görsel kontrolde aynı gövde üzerinde üç çatıyı açık ve koyu fonda değiştir. Saçak kayması, beyaz hale, kesik gölge ve üst üste binmiş etiket kabul edilmez. Üç farklı ekran oranında tüm girişleri tek tek seç.
- 20 ve 40 evde aynı dokuyu paylaş, görüş alanı dışındaki hareketi durdur. Azaltılmış harekette ateş, su ve parıltı sabit kareye geçer. Fiziksel telefonda 60 saniye kaydırma ve yakınlaştırma sırasında p50, p95, p99 kare sürelerini ve en yüksek belleği kaydet. 60 Hz için kare bütçesi 16,67 ms. Emülatör raporunu telefon ölçümünden ayrı tut.

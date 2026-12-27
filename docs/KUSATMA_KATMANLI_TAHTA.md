# Kuşatma tahtası ve harf taşları — 1.0.25 (62)

Varsayılan ücretsiz tahta, koyu zümrüt/petrol lake üst yüzey, kalın bir alt şasi, pirinç şeritler ve gölgeli iç hazne kullanır. Boş kareler yükseltilmiş taşlar yerine yuva olarak çizilir; bonuslar aynı konum ve değerlerde renkli yuvalardır.

Harf taşının arka gövdesi, ön çerçevesi, emaye yüzeyi, harfi ve puanı aynı üç boyutlu perspektif dönüşümünü paylaşır. Bu çizim Son Harf'in mevcut perspektif matematiğini kullanır. Raftaki taşlar ve tahtaya yerleştirilen yeşil/kırmızı taşlar aynı materyal ailesindedir. Seçme, basma ve yerleşme hareketleri korunur. Taşların görünen gövdeleri mevcut dokunma sınırlarına sığar; hücre sayısı, koordinatlar, puanlama ve sürükleme değiştirilmez.

Birleştirilmiş sahne ışığı yavaşça hareket eder. Her hücre için ayrı animatör veya ayrı 3B motor açılmaz. Taşların çizim araçları ve dönüşüm matrisleri tekrar kullanılır. Düşük bellekli cihazlarda veya sistem animasyonları kapalıyken ışık sabittir; ekran arka plana geçince animasyon durur. Oyuncunun satın aldığı tahta dokuları ve Ceviz/Siyah tema görünümleri korunur. Maskot aç/kapat tercihi aynı şekilde çalışır.

Doğrulama: `SiegeTileProjectionTest` taşların farklı ölçeklerde dokunma sınırları içinde kaldığını ve ön/arka yüzlerinin gerçekten ayrı yansıtıldığını denetler. `verify_siege_sculpted.py` üretim çizicilerini Android'de açar; hareket kapalıyken sabit, açıkken değişen yüzey ışığını gerçek piksellerden kontrol eder. Mevcut hamle yerleştirme, geri alma, maskot kalıcılığı ve klasik mod kontrolleri de çalışır.

İnceleme ekranı yalnız debug yapısındadır; örnek kelimeler içerir ve gerçek rakipli karşılaşma iddiası taşımaz. İmzalı APK için aynı ana uygulama kaynakları kullanılır. Google girişinde ve veritabanı hesap/puan/satın alma kayıtlarında değişiklik yoktur; Google Play yayını yapılmaz.

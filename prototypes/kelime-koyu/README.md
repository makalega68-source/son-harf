# Kelime Köyü (bağımsız web prototipi)

Bu klasör Android uygulamasına dahil edilmez. Yerel örnek ekonomi ve 30 örnek ev kullanır; gerçek oyuncu, satın alma veya sunucu bağlantısı yoktur. Kaynakları web sunucusundan veya index.html açarak inceleyin. Yerel kayıt tarayıcıya bağlıdır.

Test: `node --check village.js`, `node --check test.cjs`. Playwright ve Chromium kuruluysa `node test.cjs` (gerekirse PLAYWRIGHT_CHROMIUM_EXECUTABLE). Otomatik Chromium çalıştırması bu çalışma ortamında ikili dosya eksikliğinden tamamlanmadı. Chrome ön izlemesinde ev arama/ziyaret, KALE ve ELMA, mühür kazancı, dekor ön izlemesi/iptal/onay ve yenileme sonrası kayıt doğrulandı. Fiziksel telefon ölçümü ve iki gerçek kullanıcı testi yapılmadı.

Varlıklar: logo, standart ev, ağaç, kitap anıtı/çeşme, bank, fener, çiçek. Ayrı saydam WebP; ev çatı/cephe katmanları ve profesyonel iç mekan görselleri sonraki aşama. Kaynak Android dalı veya üretim hesapları değiştirilmez.

## Premium görsel güncelleme (2 Ocak 2027)

Özgün yüksek ayrıntılı 3D görünümlü ev ve iç mekân, çiçekli ağaç, kitap anıtı/çeşme, işlemeli bank, antik fener, çiçeklik, bahçe, zemin dokuları ve kitap kupası. Oda sabit bir 1440×960 WebP kompozisyonu; satın alınabilir üç dekor ve ustalık kupası ayrı katmanlardır. Ev çatısı ve cephe henüz ayrı değiştirilebilir değildir. Harita görüntüsü tekrar kullanılan şeffaf sprite ve önbelleğe alınmış zemin katmanı ile çizilir; tek bir büyük harita resmi değildir. 30 ev, yerel kayıt anahtarı, katalog kimliği ve mühür ekonomisi aynı kalmıştır.

Chrome ön izlemesinde harita, arama/ziyaret, yakınlaştırma, ev içindeki daha önce sahip olunan dekor, ön izleme ve yetersiz mühür kontrolü doğrulandı. Fiziksel Android cihazda performans ölçülmedi; Android APK ve canlı oyuncu verileri değiştirilmedi.

## Gerçekçi Diyar görsel güncellemesi (2 Ocak 2027)

30 standart ev korunarak eski kareli dizilim daha geniş, 2650×1850 doğal yeşil yerleşime dönüştürüldü. Her ev yüksek bakış açılı, doğal malzemeli taş malikâne ve bağımsız bahçe, duvar, kapı ve avlu kompozisyonudur. Çimen, toprak patika, orman, meşe, göl, Bilgelik Kulesi, pazar ve kayalıklar özgün ayrı WebP görselleridir. Referans görselden yalnızca genel havadan bakış, geniş parseller ve yeşil yerleşim fikri alınmıştır; başka oyunun varlıkları veya arayüzü kullanılmamıştır. Temel ev içi fotografik kapıdan bakış sahnesidir; bank, lamba, saksı ve kupa bağımsız görsel katmanlardır. Yerel kayıt anahtarı ve sahiplik, fiyatlar, harfler, 30 ev kimlikleri korunmuştur. Zemin daha düşük çözünürlükte önbelleğe alınır, görünür nesneler çizilir. Canlı 3D model, serbest iç mekân gezintisi, gerçek çevrim içi oyuncular, fiziksel Android testi veya üretim sunucusu bağlantısı bu prototipte yoktur.

Chrome ön izlemesinde son harita ve ev içi görseli, ev numarası arama, ziyaret, yakınlaştırma ve önceki sahiplik kaydının korunması kontrol edildi. JavaScript sözdizimi ve 16 varlık yolu kontrol edildi. APK ve canlı oyuncu verileri değiştirilmedi.

## Diyar v4 (2 Ocak 2027)
Özel prototipin kaynak commit'i c2488ca7725a008942e9dfbb9b04b9ff8d29a8c7. Üç premium konak, üç premium iç eşya, ücretsiz yükseltilmiş konak ve 3 kale seviyesi bağımsız özgün WebP görselleriyle eklendi. TR/EN örnek oyunlar ve XP katkısı, kozmetik ön izleme, önceki yerel kayıtları koruyan geçiş. Fiyatlar örnektir; gerçek ödeme yok. Çalıştırılan yeni model testi: `node progression.test.cjs`. Tarayıcı doğrulamaları ve araştırma için DEVELOPMENT.md; fiziksel telefon testi ve Android entegrasyonu henüz yok.

## Diyar v5 (2 Ocak 2027)
Mobil geri bildirim sonrası doğal tek harita, gerçekçi ayrı yapı görselleri, yeni oyuncuya boş tam ekran ev ve sekiz XP eşyası; eşyalar eklenir, kaldırılır, sürüklenir, kayıt korunur. XP ile normal ev yükseltmesi, premium için yalnız sinematik kozmetik deneme (fiyatlar örnek, ödeme yok). Canlı Android veya veritabanı değişmedi; model testleri ve tarayıcı ön izlemesi yapıldı. Site kaynak commit: a2dc39f53b50ac0ab043255ae6192c2485545d94.

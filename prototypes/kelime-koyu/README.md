# Kelime Köyü (bağımsız web prototipi)

Bu klasör Android uygulamasına dahil edilmez. Yerel örnek ekonomi ve 30 örnek ev kullanır; gerçek oyuncu, satın alma veya sunucu bağlantısı yoktur. Kaynakları web sunucusundan veya index.html açarak inceleyin. Yerel kayıt tarayıcıya bağlıdır.

Test: `node --check village.js`, `node --check test.cjs`. Playwright ve Chromium kuruluysa `node test.cjs` (gerekirse PLAYWRIGHT_CHROMIUM_EXECUTABLE). Otomatik Chromium çalıştırması bu çalışma ortamında ikili dosya eksikliğinden tamamlanmadı. Chrome ön izlemesinde ev arama/ziyaret, KALE ve ELMA, mühür kazancı, dekor ön izlemesi/iptal/onay ve yenileme sonrası kayıt doğrulandı. Fiziksel telefon ölçümü ve iki gerçek kullanıcı testi yapılmadı.

Varlıklar: logo, standart ev, ağaç, kitap anıtı/çeşme, bank, fener, çiçek. Ayrı saydam WebP; ev çatı/cephe katmanları ve profesyonel iç mekan görselleri sonraki aşama. Kaynak Android dalı veya üretim hesapları değiştirilmez.

## Premium görsel güncelleme (2 Ocak 2027)

Özgün yüksek ayrıntılı 3D görünümlü ev ve iç mekân, çiçekli ağaç, kitap anıtı/çeşme, işlemeli bank, antik fener, çiçeklik, bahçe, zemin dokuları ve kitap kupası. Oda sabit bir 1440×960 WebP kompozisyonu; satın alınabilir üç dekor ve ustalık kupası ayrı katmanlardır. Ev çatısı ve cephe henüz ayrı değiştirilebilir değildir. Harita görüntüsü tekrar kullanılan şeffaf sprite ve önbelleğe alınmış zemin katmanı ile çizilir; tek bir büyük harita resmi değildir. 30 ev, yerel kayıt anahtarı, katalog kimliği ve mühür ekonomisi aynı kalmıştır.

Chrome ön izlemesinde harita, arama/ziyaret, yakınlaştırma, ev içindeki daha önce sahip olunan dekor, ön izleme ve yetersiz mühür kontrolü doğrulandı. Fiziksel Android cihazda performans ölçülmedi; Android APK ve canlı oyuncu verileri değiştirilmedi.

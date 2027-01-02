# Kelime Köyü (bağımsız web prototipi)

Bu klasör Android uygulamasına dahil edilmez. Yerel örnek ekonomi ve 30 örnek ev kullanır; gerçek oyuncu, satın alma veya sunucu bağlantısı yoktur. Kaynakları web sunucusundan veya index.html açarak inceleyin. Yerel kayıt tarayıcıya bağlıdır.

Test: `node --check village.js`, `node --check test.cjs`. Playwright ve Chromium kuruluysa `node test.cjs` (gerekirse PLAYWRIGHT_CHROMIUM_EXECUTABLE). Otomatik Chromium çalıştırması bu çalışma ortamında ikili dosya eksikliğinden tamamlanmadı. Chrome ön izlemesinde ev arama/ziyaret, KALE ve ELMA, mühür kazancı, dekor ön izlemesi/iptal/onay ve yenileme sonrası kayıt doğrulandı. Fiziksel telefon ölçümü ve iki gerçek kullanıcı testi yapılmadı.

Varlıklar: logo, standart ev, ağaç, kitap anıtı/çeşme, bank, fener, çiçek. Ayrı saydam WebP; ev çatı/cephe katmanları ve profesyonel iç mekan görselleri sonraki aşama. Kaynak Android dalı veya üretim hesapları değiştirilmez.

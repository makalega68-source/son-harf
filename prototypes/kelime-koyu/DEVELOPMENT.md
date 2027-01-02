# Kelime Tahtı · Diyar prototipi
2027-01-02 — site v3 (4d854b08) temel alınmıştır. Ayrı, çevrimdışı prototip.

- 30 ayrı parsel, kamera, arama ve ziyaret korunur. Ana kale 3 XP seviyesi; 10 ve 35 ortak XP. Oyunla kazanılan XP, bir kez yatırılabilir; kişisel ustalık XP'si düşmez. Üç premium konak ve üç iç mekân eşyası satın alma yerine geri alınabilir kozmetik deneme kullanır. Fiyatlar tasarım varsayımı, ödeme yok.
- Dört ücretsiz dekor (oyun mühürleri), 20 XP ücretsiz konak yükseltmesi. Her bir geçerli yeni kelime veya mini görev +1 mühür/+5 XP. Tekrarlanan ödül engellenir. Eski v1 yerel veri doğrulanarak v2'ye aktarılır; gerçek hesap yok.
- Türkçe/İngilizce Atölye, Son Harf (örnek tek kişilik kelime zinciri görevi), Kelime Avı (eksik harf). Örnek sözlük, çevrimiçi rakip veya prod sözlük değildir.
- Görsel atlaslar özgün üretim, bağımsız saydam WebP parçaları. Hafif ışık animasyonu; azaltılmış hareket tercihine saygı.
- Gerçek ödeme, Supabase yazımı, sosyal mesajlaşma, kulüp savaşları ve fiziksel Android performansı bu prototipte uygulanmış veya doğrulanmış değildir.

## Ürün araştırmasından özgün kararlar
- Words With Friends 2, kulüp içi sohbet ve haftalık ligler: https://www.zynga.com/corporate/clubs-101-the-essential-guide-to-words-with-friends-2s-newest-feature/ — Kelime Tahtı için adil ortak haftalık görevler, ücretli puan çarpanı yok.
- Wordscapes, bireysel ve takım puanlarının birlikte ilerlemesi: https://peoplefun.helpshift.com/hc/en/6-wordscapes/faq/287-what-is-the-team-tournament-and-how-is-it-different-from-the-regular-wordscapes-tournaments/ — aynı maçtan bireysel ustalık ve kulüp katkısı.
- Clash of Clans, üyelerin ortak yapı katkıları: https://support.supercell.com/clash-of-clans/en/articles/what-is-the-clan-capital-3.html — kelime oyunuyla kazanılan XP, sadece kozmetik/ortak prestij.
- Hay Day, oynanışı etkilemeyen dekorasyonlar: https://support.supercell.com/hay-day/en/articles/decorations-3.html — ücretsiz dekorlar ile açık fiyatlı premium görünümler, rastgele kutu yok.

## Test
node tests/progression.cjs; node --check dist/progression.js; node --check dist/village.js.
Tarayıcıda TR/EN geçişi, önceki yerel kayıt devamı, konak ön izlemesi, iç mekân ön izlemesi, kule XP katkısı, İngilizce Son Harf ve Kelime Avı ödülleri, harita görünümü gözlendi. Telefon fiziksel test yok.

## Diyar v5 — Gerçekçi boş ev, XP ekonomisi ve mağaza
Kullanıcının mobil ekran görüntüsü geri bildirimi doğrultusunda tekrar eden çimen/izole ağaçlar yerine tek özgün doğal arazi render'ı, yeniden ölçeklendirilmiş ve yumuşak temas gölgeli ayrı evler, 30 orijinal ev kimliğinin korunması. İç mekân hem portre hem yatay boş mimari kabuk, doğal fotoğraf hissinde tam kullanılabilir uygulama alanı. Hiçbir mobilya yeni oyuncuya otomatik yerleştirilmez; önceki sahiplikler korunur. Sekiz temel eşya XP ile alınır, kaldırılır/yeniden yerleştirilir, dokunup sürüklenebilir ve konumu yerel kayıtta saklanır. Taş Usta Konağı 40 harcanabilir XP; önceki otomatik kazanılmış yükseltme korunur. Kulüp katkı XP'si ayrı kazanılmış bakiye; rekabet avantajı satılmaz. Premium koleksiyon mağazasında sinematik çevre içi görseller, üç ev/üç iç dekor, azaltılmış hareket tercihini gözeten özgün ışık vurgusu; yalnız ön izleme, fiyatlar tasarım örnekleri, gerçek para alınmaz. Oda ve harita 2D katmanlıdır, fiziksel 3D motor değildir.
Test: önceki ve yeni progression model testlerinin tamamı, DOM/varlık kontrolü. Tarayıcıda önceki XP/sahiplik geçişi, oda, kaldır/yeniden yerleştir, ücretli koleksiyon vitrini görüldü. Mobil fiziksel cihaz testi, gerçek ödeme ve çevrimiçi senkronizasyon yapılmadı.

# Taht Arenası — kurallar ve doğrulama

Ana menüdeki **Taht Arenası** kartı beş ek rekabet biçimini açar. Klasik Son Harf, Kuşatma ve Atölye girişleri korunur.

| Biçim | Süre ve kazanma koşulu |
|---|---|
| Ölüm Kalım | İki raund kazanılır. Hamle 15 saniye; 8+ harfli kelime rakibin sonraki hamlesini 12 saniyeye indirir. Raund en fazla 60 saniye. 1–1 olunca aynı hedefle 10 saniyelik eşzamanlı final. Eşit final puanında beraberlik. |
| Akıl Savaşı | Aynı yedi harf ve 60 saniye. Ortak kelimeler sıfır; farklı kelimeler harf başına 10 puan. Harf sayıları aşılmaz ve kelime tekrar kullanılamaz. |
| Üç Kale | Aynı yedi harf, 90 saniye, üç kale. Saldırı harf başına 6 hasar; savunma harf başına 4 onarım. Sıfırlanan kale ele geçirilir ve 65 surla yeniden kurulur. Her kelime 10 × harf; sancak 100; elde tutulan kale 200 sonuç puanı. |
| Taht Savaşı | Aynı iki oyuncu Ölüm Kalım, Üç Kale ve Akıl Savaşı oynar. İki mücadeleyi kazanan şampiyondur. Berabere mücadele 10 saniyelik eşzamanlı ek finalde çözülür; üç sonuçsuz uzatma sonrası beraberlik. |
| Kulüp Savaşları | İki kulüpten beşer hesap gelmeden başlamaz. Üç kalede 120 saniyelik takım savaşı; haftalık dokuz bölgeden biri seçilir. Galibiyet üç, diğer sonuçlar bir kupa. İki takımın da en az beş kelimesi gerekir. Aynı kulüp çifti haftada bir ödül alır; rövanş kupa çoğaltmaz. İstanbul pazartesi 00.00 yeni harita başlar. |

Hızlı eşleşmede eşzamanlı gelen oyuncular aynı kuyruğa yerleştirilir. Kulüp kuyruğunda seçilen harita bölgesi korunur.

Bekleme odasında sahte rakip veya kendiliğinden başlayan bot yoktur. Oda koduyla arkadaş katılabilir. Rövanşta herkes onay verir; başlangıç tarafları değişir. Bire bir maçtan ayrılmak hükmen yenilgidir; kulüp maçında kalan takım devam eder.

## Hesaplar ve adalet

- Yeni kayıtlar kapalı tahti_competition şemasındadır. Ham tablolar istemciye açılmaz.
- Sözlük, harf adedi, hamle sırası, süre, üyelik ve tekrar gönderim sunucuda denetlenir.
- Eşzamanlı turlarda rakibin kelimeleri ve puanı tur sonuna kadar gizlidir. Ortak kelime kararı sunucudadır.
- Geciken hamle sonraki aşamaya taşınmaz. Ağ hatasında kelime korunur; aynı istek tekrar puan üretmez.
- Ücretli saldırı, süre, harf veya puan avantajı yoktur. Eski coin, rating, satın alma ve oyun kayıtları değiştirilmez. Arena serileri ayrı tutulur.
- Silinen hesapta karşı tarafın maçı sonraki durum sorgusunda kapanır. Mevcut hesap silme hizmeti değiştirilmez.

## Görseller ve performans

Özgün obi.glb, castles.glb ve press.glb toplam yaklaşık 200 KB. Üretici scripts/build_circuit_models.py dosyasıdır. Obi göz, ağız, el, gövde kliplerine ve dört duyguya sahiptir. Taç törende yukarıdan iner. Bayraklar yükselir, surlar hasara tepki verir, askerler yürür. Mekanik pres kabul edilen kelimeye tepki verir.

Tek seferde bir küçük 3B sahne; ağır gölge, bloom ve ortam örtme kapalıdır. Arka planda 3B görünüm kaldırılır. Düşük RAM veya OpenGL ES 3 desteği olmayan cihazlar uyumlu çizime geçer. Kurallar görsel kaliteye bağlı değildir. Ses/titreşim mevcut ayarları izler.

## Kabul kontrolleri

- CircuitRulesTest: Türkçe İ/I, harf tekrarları, ortak kelime ve saat sınırları.
- competition_circuit_regression.sql: üyelik, gizlilik, puan, geciken hamle, kale, rövanş ve eski bakiyeler.
- competition_circuit_clubs_ci.sql: ayrı PostgreSQL test konteynerinde 5v5 kadro, ödül tekrarı, boş maç ve hesap silinmesi.
- verify_circuit.py: üretim Compose/Filament sahnelerinin Android 35 emülatöründe gerçek ekran ve dokunma kontrolleri. Ekran verileri kontrollü test örnekleridir.
- competition_circuit_concurrency.py: izole PostgreSQL içinde iki eşzamanlı authenticated bağlantıyla gerçek oda yarışı ve kulüp bölgesi seçimi.
- verify_circuit_live.py: üç geçici oturumla gerçek Supabase HTTP/RPC; oyun biçimleri, eşzamanlı final ve karşılıklı rövanş. Kendi oluşturduğu hesapları mevcut silme hizmetiyle temizler. Tokenlar rapora/loga yazılmaz.
- Arena-Android-Provenance.json: görüntü kaynağı, Android sürümü ve gerçek birim testi sayısı. Canlı ağ raporu ayrıdır.

İmzalı test APK'sı aynı kalıcı sertifika ve test reklamlarıyla sunulur. Mağazaya yükleme yapılmaz.

# Kelime Tahtı

Android için Son Harf, Kelime Kuşatması ve Kelime Atölyesi oyunları.

## Doğrulanmış kaynak tabanı: v1.0.40 (77)

Yeni aday: v1.0.41 (78). [Krallık geliştirme planı ve kabul ölçütleri](docs/KRALLIK_V78_RELEASE_PLAN.md).
Bu aday henüz üretime yayımlanmadı.

### Önceki sabit test APK bağlantısı (62)

[Sabit imzalı test APK’sını indir](https://github.com/makalega68-source/son-harf/releases/download/branch-test/Kelime-Tahti-Imzali-Test.apk)

İndirme kaydı: [kaynak ve imza bilgileri](https://github.com/makalega68-source/son-harf/releases/download/branch-test/Kelime-Tahti-Test-Metadata.json). Ana menüde **Taht Arenası** üzerinden yeni mücadelelere ulaşılır. Bu APK test reklamları kullanır; Google Play’e yayın yapılmaz.

## Oyun ve sistemler
- Kotlin + Jetpack Compose
- İki kişilik oda / davet kodu ve gerçek zamanlı maç
- Son harfle kelime zinciri, normal ve uzman modlar
- Süreli turlar, sohbet, rövanş ve bot zorlukları
- Profil, kariyer, XP, seviye, lig ve başarımlar
- Günlük ödül, günlük görevler ve haftalık hedefler
- Arkadaş düellosu, hızlı tepkiler ve maç sonucu paylaşımı
- VIP abonelik ve uygulama içi ürün altyapısı
- Uygulama içinden kalıcı hesap silme
- Supabase Auth, Postgres, Realtime ve Edge Functions
- Google Play Billing ve sunucu taraflı satın alma doğrulama altyapısı

## Güvenlik
Kritik oyun kuralları, ekonomi ve Google Play satın alma hakları istemciye güvenmeden sunucu tarafında doğrulanır. Supabase RPC erişimleri RLS ve rol izinleriyle sınırlandırılır; anonim kullanıcılar `SECURITY DEFINER` oyun/ekonomi RPC'lerini çalıştıramaz.

## Yayın
CI her `main` değişikliğinde QA APK üretir. İmzalı release APK/AAB üretimi için upload-keystore ve production AdMob secret'ları gerekir. Ayrıntılar `docs/RELEASE_BUILD.md` dosyasındadır.

## Taht Arenası

Klasik modlara ek olarak Ölüm Kalım, Akıl Savaşı, Üç Kale, Taht Savaşı ve 5’e 5 Kulüp Savaşları bulunur. Eşzamanlı final, ortak kelime puanlaması, kale ele geçirme ve karşılıklı rövanş sunucuda doğrulanır. Obi kendi özgün cam gövdesi, mavi elleri ve hareketli gözleriyle görünür. Kaleler ve harf presi 3B sahneler kullanır; düşük donanım için uyumlu çizim korunur.

Ayrıntılı [kurallar ve test kapsamı](docs/TAHT_ARENA_RULES_AND_ACCEPTANCE.md). Yeni arena verileri ayrı tutulur; mevcut puan, coin ve satın alma haklarına ödül yazılmaz.

## Obi, Atölye AI ve Kuşatma sunumu

Atölye lobisindeki **AI İLE OYNA** düğmesi, üç zorlukta yerel Akıl Savaşı açar. İki tarafa aynı yedi harf verilir; 60 saniye sonunda ortak kelimeler sıfır, farklı kelimeler harf başına 10 puan getirir. AI seçimlerini oyuncu yazmadan önce yapar. Bu antrenman sıralamaya veya ekonomiye yazılmaz.

Kuşatma tahtasının üzerindeki **Maskot açık / kapalı** düğmesi Obi veya Eve’yi tahtadan kaldırır; tercih cihazda saklanır. Ücretsiz varsayılan tahta derin yuvalı, lake yüzeyli ve metal çerçeveli Taş Kale görünümünü kullanır. Seçilmiş kozmetik tahtalar ve Ceviz & Fildişi görünümü önceliğini korur. [Revizyon ve Android test kapsamı](docs/OBI_ATOLYE_KUSATMA_REVISION.md).

Kuşatma harfleri ve puanları, kalın gövdeli taşların yüzeyine birlikte perspektifle yansıtılır. Varsayılan tahtada derin hücre yuvaları, daha kalın şasi ve yavaş stüdyo ışığı yansımaları bulunur. Düşük bellekli veya hareketi kapatılmış cihazlarda ışık sabit kalır.

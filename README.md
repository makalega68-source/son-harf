# Kelime Tahtı

Android için Son Harf, Kelime Kuşatması ve Kelime Atölyesi oyunları.

## Güncel test sürümü: v1.0.23 (60)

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

Klasik modlara ek olarak Ölüm Kalım, Akıl Savaşı, Üç Kale, Taht Savaşı ve 5’e 5 Kulüp Savaşları bulunur. Eşzamanlı final, ortak kelime puanlaması, kale ele geçirme ve karşılıklı rövanş sunucuda doğrulanır. Obi, kaleler ve harf presi gerçek 3B sahneler kullanır; düşük donanım için uyumlu çizim korunur.

Ayrıntılı [kurallar ve test kapsamı](docs/TAHT_ARENA_RULES_AND_ACCEPTANCE.md). Yeni arena verileri ayrı tutulur; mevcut puan, coin ve satın alma haklarına ödül yazılmaz.

# V77 koruma ve iyileştirme kaydı — 2 Ocak 2027

## Başlangıç kanıtı

- Korunan kaynak: `40c7d50e23cb02af9fa194bb6174ab6a5b7b8291`; uzak V77 dalı aynı commit. Kullanıcının yüklediği kaynak ZIP'teki 1.309 dosyanın her birinin Git blob özeti ilgili commit ile aynıdır. Eksik/farklı/ekstra dosya yoktur.
- Kullanıcının yüklediği `Kelime-Tahti-v77-ARM64.apk`, 88.319.288 bayt, SHA-256 `f40539a49e34bcbeb5db7ea29438f35f5a07bbf08b134b66eab478f97599b527`. ZIP CRC kontrolü başarılı; yalnızca arm64-v8a native kitaplıkları ve 13.605.812 bayt Godot `meydan.pck` içeriyor. APK, [V77 CI](https://github.com/makalega68-source/son-harf/actions/runs/53213215618) indirme kontrolüyle eşleşiyor. CI V76→V77 yerinde yükseltme ve açılış testinin kaydıdır; kullanıcının fiziksel cihazındaki açılış probleminin çözüldüğü anlamına gelmez.
- Kaynak `app/build.gradle.kts`: `com.sonharf.game`, versionCode 77, versionName 1.0.40, minSdk 26, target/compileSdk 36. Mevcut uygulama kimliği, imza yapılandırması, varlıklar, Kale Meydanı asker yürüyüşü ve tüm oyun modları korunur. V77 `GameAvailability.kt` dosyasında Kuşatma/Atölye/günlük bulmacalar açıktır; eski devir notları bu konuda geçerli değildir.
- İki yüklenmiş dosya erişilebilir. Özellikle istenen `Kelime-Tahti-v77-Proje-Devri.txt` ve diğer yeni paket görselleri bu erişimde bulunamadı; varmış/okunmuş gibi kabul edilmedi. Repodaki eski `docs/DEVIR_GPT_GOOGLE_PLAY.md` ayrıdır ve eski sürüm/dal bilgisi içerir. Son kullanıcı talimatı öncelikli.

## İlk dar kapsamlı değişiklik

V77'nin `HomeLobby.kt` ana sayfasının yalnızca mevcut haftalık kürsü bölümü güncellendi. Önce kulüpler, ardından oyuncular. Mevcut gerçek `get_club_directory_v1` ve `weekly_top` RPC'leri kullanılıyor; sunucu/yetki şemaları değiştirilmedi. Pozitif puanlı gerçek satırlar, en fazla üç kişi/kulüp; boş sonuç, hata ve son alınan veri ayrı gösterilir. Yenileme gerçek çağrıyı tekrar başlatır. Sıralama rotaları korunur. V78'in yalnız ilgili kürsü kodundan yararlanıldı; başka ekran/oyun/mahalle değişikliği aktarılmadı. Canlı sunucu testi yapılmadı.

## Doğrulamalar

- Kaynak ZIP: bütünlük + 1.309 Git blob karşılaştırması — geçti.
- APK: ZIP bütünlüğü + tam SHA-256 + ABI ve meydan paketi — geçti.
- `python3 scripts/verify_game_audio.py` — 18 ana ve 8 meydan sesi geçti.
- `python3 scripts/verify_frame_provenance.py` — geçti, 8 varlık.
- `git diff --check` — geçti.
- Yeni CI yalnız derleme ve birim testleri yapar, APK teslim etmez ve imzalama sırrı kullanmaz. Android cihaz testi ayrıca gereklidir.

## Kalan kabul kapıları

1. Gerçek telefondaki açılmama nedeninin ayrıştırılması (dosya indirme, paket yükleme, mevcut uygulama imzası, ana ekran açılışı; fiziksel cihaz destekli `adb` tanılaması veya mevcut yönetici hata kayıtları). Uygulamayı kaldırma/veriyi silme yok.
2. Haftalık kürsü için canlı iki hesap, sunucu verisi, ağ kesintisi, erişilebilirlik ve iki dilde gerçek ekran kontrolü.
3. Orta çağ logosu, orijinal Obi görsel karşılaştırması, tüm oyunların görsel/performans/ses/animasyon/menü akışı değerlendirmesi. Kale Meydanı varlıkları ve yürüyüş kodu değiştirilmeden regresyon testi.
4. Gerçek Android testleri, imzalı güncelleme, aynı uygulama kimliği, kullanıcı verisinin korunması. Bu kapılar tamamlanmadan son APK teslim edilmez. Kelime Mahallesi kapsam dışıdır.

## İkinci kontrol

- V77 logosu kırmızı/yeşil harf taşlarından oluşuyordu. Orta çağ konsepti için özgün taç, ceviz, antik altın ve fildişi harfli `KELİME TAHTI` görseli üretildi; aynı drawable yolu korunarak yalnız ilgili varlık değiştirildi. Başlık/launcher/ana sayfa yerleşimi değiştirilmedi. Android ekranında okunabilirlik henüz ölçülmedi.
- Eski `codex/obi-realistic-2d-20261026` dalında mevcut V77'de bulunmayan `obi_realistic_orb.webp` ve `obi_realistic_tuft.webp` görselleri bulundu. Ortak orijinal yüz katmanları aynı. V77, farklı dinamik cam shader yolu kullanıyor. Kullanıcının istediği görünüşün bu dal olduğu kesinleşmediğinden satın alınan diğer maskotlar, ortak animasyon rig'i ve shader kodu henüz değiştirilmedi.
- İlk uzaktaki test (53291373200) ses kontrolünü geçti; çerçeve kontrolü CI ortamında Pillow kurulmadığından durdu, Android derlemesi çalışmadı. Pillow bağımlılığı açıkça eklendi; sonraki çalışma ayrıca kontrol edilmelidir.

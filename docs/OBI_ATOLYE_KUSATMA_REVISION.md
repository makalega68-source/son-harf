# Obi, Atölye AI ve Kuşatma revizyonu — 1.0.24 (61)

## Görsel kimlik

Arena ve sonuç ekranları, özgün Obi'nin cam gövdesini, camgöbeği/mor ışık halkasını, saç tutamını, mavi ellerini ve ayrı hareket eden yüz katmanlarını kullanır. Önceki plastik görünümlü GLB artık karakter olarak yüklenmez. Giriş, aynı özgün karakterin taçlı ve sihirli kitaplı ayrıntılı çizimini gösterir. Gözdeki ince iris dokusu Android 13+ GPU malzemesine eklenmiştir; eski cihazlar mevcut katmanlı uyumlu çizimi kullanır. Diğer maskotların karakterleri ve sahiplikleri korunur.

## Atölye AI

Atölye lobisinde ve Arena / Akıl Savaşı bölümünde açık bir AI düğmesi vardır. Yerel antrenman; aynı yedi harf, 60 saniye ve ortak kelime sıfırlama kurallarıyla oynanır. Rahat, Dengeli ve Usta seviyeleri farklı düşünme aralıklarına sahiptir. AI geçerli kelimelerini ve zamanlarını oyuncu yazmaya başlamadan önce belirler. Kelime havuzu paketli oyun sözlüğünden alınır. Oyuncunun hamleleri AI planını değiştirmez. Rakip kelimeler ve puanı finalde açılır. Süre monoton cihaz saatiyle ölçülür; arka plana geçmek ek süre kazandırmaz. Rövanş yeni harflerle başlar.

Bu bölüm hiçbir maç, sıralama, ödül, satın alma veya kullanıcı hesabı RPC'si çağırmaz. Klasik tek oyunculu Atölye, süre seçimleri, turnuva ve canlı Arena karşılaşmaları sürer.

## Kuşatma

Ücretsiz varsayılan tahta, mevcut Taş Kale dokusunu, katmanlı metal çerçevesini ve oyuk hücrelerini kullanır. Satın alınmış ve seçilmiş tahta görünümü ile Ceviz & Fildişi teması önceliklidir; ürün hakları değiştirilmez. Açık renk arayüzün renkleri sıcak fildişi, petrol ve şampanya tonlarıyla uyumlandırılmıştır. Hücre sayısı, bonuslar, puanlama, taşlar ve hareket geometrisi korunur.

Tahta dışındaki Maskot açık/kapalı düğmesi, hem antrenman hem canlı maç tahtasında bulunur ve yakınlaştırılan ızgarayla birlikte kaybolmaz. Kapalıyken bütün tahta refakatçisi (Obi, diğer karakterler veya Eve), konuşma ve dokunma alanıyla birlikte kompozisyondan çıkar. Tercih cihazda saklanır; sahiplik, ipucu sistemi ve diğer ekranlar etkilenmez.

## Doğrulama

`WorkshopAiDuelTest`: eşit harf sayıları, Türkçe harfler, geçerli AI sözlüğü, oyuncudan bağımsız plan, ortak/özgün kelime puanı, gizli skor, başlangıç ve son saniye sınırları, tekrar kelime reddi, arka plan süresi ve zorluk farkları.

`verify_premium_revision.py`: gerçek Atölye menüsünden AI maçına giriş, üç zorluk, geçerli kelime gönderme, tekrar reddi, gerçek 60 saniye sonunda sonuç ve rövanş; üretim Kuşatma tahtalarında maskotu gizleme/gösterme, uygulama yeniden başlatıldığında kalıcılık ve hücre yerleştirme/geri alma. Test profilleri ve yerel maskot hakkı yalnız debug ekranında üretilir. Kullanıcının telefon ekran görüntüleri yayımlanmaz.

Pan tahtasında maskot kontrolü, gerçek düğme dokunuşlarından sonra görünür pikseller ve cihazın kaydettiği tercih birlikte okunarak doğrulanır; hareketli tahtanın yavaş UiAutomator taramasına dayanmaz. Antrenmanda yerleştirme ve geri alma erişilebilirlik düğümleriyle kontrol edilir.

Mevcut birim testleri ve Android menü, mağaza, klasik oyun, sürükleme, GPU, kale ve pres kontrolleri de CI'da çalışır. Başarı yalnız ilgili kaynak commit'inin CI sonucu ve gerçek Android görüntüleri incelendikten sonra raporlanır. Google girişinde değişiklik veya Google Play yayını yapılmaz.

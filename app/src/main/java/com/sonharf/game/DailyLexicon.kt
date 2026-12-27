package com.sonharf.game

import java.time.LocalDate
import kotlin.random.Random

// Pairs are written separately for each language. They are clues for casual puzzles,
// never an authorization list for rated matches.
private val dailyPairs = """
AYNA|Yüzünü görebildiğin cam|MIRROR|Glass that shows your reflection
FENER|Işığıyla karanlıkta yol gösterir|LANTERN|A lamp with a carrying handle
KÖPRÜ|İki yakayı birbirine bağlar|BRIDGE|A road over water
TARAK|Saçları düzenleyen dişli araç|COMB|A row of teeth for your hair
YASTIK|Uyurken başını koyarsın|PILLOW|Rest your head on it in bed
ÇİLEK|Kırmızı, benekli yaz meyvesi|BERRY|A small juicy fruit
TÜNEL|Dağın içinden geçen yol|TUNNEL|A passage through a mountain
BAHÇE|Evin yanında çiçek yetişen alan|GARDEN|A place to grow flowers
KAYIK|Kürekle ilerleyen küçük tekne|BOAT|A small vessel on water
KUTUP|Dünya ekseninin iki ucundan biri|POLE|One end of the axis of Earth
MUM|Fitili yandıkça erir|CANDLE|Light made from wax and a wick
KUM|Sahildeki ince taneler|SAND|Fine grains on a beach
DÜĞME|İlikten geçirilir|BUTTON|It fastens a coat
KİRAZ|Çift saplı kırmızı meyve|CHERRY|Small fruit with a pit and stem
İNCİ|İstiridye içinde oluşan değerli tane|PEARL|A jewel made inside a shell
ŞEMSİYE|Yağmurda başının üstünde açarsın|HOOD|A coat part that covers your head
MEŞE|Palamut veren ağaç|OAK|A tree that bears acorns
YÜZÜK|Parmağa takılan takı|RING|Jewelry around a finger
SİLGİ|Kurşun kalem izlerini çıkarır|ERASER|It removes pencil marks
KEMAN|Yayla çalınan dört telli çalgı|VIOLIN|A four-string instrument played with a bow
KABUK|Yumurtanın sert dış kısmı|SHELL|The hard outside of an egg
TERAZİ|İki kefeli tartı aracı|SCALE|A tool for weighing things
SAKSI|Bitkinin yetiştirildiği kap|POT|A container for a plant
TAVŞAN|Uzun kulaklı, zıplayan hayvan|RABBIT|A long-eared animal that hops
PERDE|Pencereye asılan örtü|CURTAIN|Fabric hanging over a window
KÜREK|Kayığı ilerleten araç|OAR|Use it to row a boat
KASK|Başı koruyan sert başlık|HELMET|Hard protection for your head
ÇATAL|Yemekte kullanılan dişli araç|FORK|An eating tool with prongs
KERPİÇ|Güneşte kurutulmuş çamur tuğla|BRICK|A block used to build a wall
KÜTÜK|Kesilmiş ağaç gövdesi|LOG|A section of a fallen tree
MAKAS|İki keskin ağzıyla kâğıt keser|BLADE|The cutting part of a knife
ÇİZGİ|İki noktayı birleştiren iz|LINE|A straight mark between two points
KÖMÜR|Siyah renkli katı yakıt|COAL|Black rock burned as fuel
GÜNEŞ|Dünyamıza ışık veren yıldız|SUN|The star closest to Earth
KİLİT|Anahtarla açılır|LOCK|A key opens it
DEFTER|Yazı yazmak için ciltli sayfalar|PAGE|One side of a sheet in a book
CÜZDAN|Para ve kart taşıdığın eşya|WALLET|A case for money and cards
KİLİM|Düz dokunan, havsız yer yaygısı|RUG|A small woven floor covering
KULE|Yüksek ve dar yapı|TOWER|A tall narrow building
DOLAP|Kapaklı saklama mobilyası|CLOSET|A space for hanging clothes
KEDİ|Mırlayan ev hayvanı|CAT|A pet that purrs
YUVA|Kuşların dalda yaptığı ev|NEST|Where a bird lays eggs
PUSULA|Manyetik kuzeyi gösterir|COMPASS|It points north
KULAK|İşitme organı|EAR|The organ of hearing
DİKEN|Gül dalındaki sivri çıkıntı|THORN|A sharp point on a rose stem
CEVİZ|İçi beyne benzeyen kabuklu yemiş|WALNUT|A nut that resembles a brain
ÇORAP|Ayakkabıdan önce giyilir|SOCK|Wear it inside a shoe
KÜP|Altı eş kare yüzü olan cisim|CUBE|A solid with six square faces
KÖPEK|Havlayan ev hayvanı|DOG|A pet that barks
VAPUR|Şehirde yolcu taşıyan büyük tekne|FERRY|A boat that takes people across water
KANAT|Kuşun uçmasını sağlayan uzuv|WING|A bird uses it to fly
OTOBÜS|Duraklardan yolcu alan kara taşıtı|BUS|Public transport that stops along a road
KOLYE|Boyna takılan takı|CHAIN|A series of metal links
BUZ|Donmuş su|ICE|Frozen water
KAMERA|Hareketli görüntü kaydeder|CAMERA|A device that takes photographs
KİBRİT|Sürtünce yanan küçük çöp|MATCH|A stick you strike to make fire
DALGA|Suda yükselip alçalan hareket|WAVE|A moving ridge on the ocean
ÇADIR|Kampta kurulan bez barınak|TENT|A portable shelter at a campsite
ÇEKİÇ|Çivi çakmaya yarar|HAMMER|A tool for driving nails
KILIÇ|Keskin ve uzun savaş aracı|SWORD|A long weapon with a hilt and blade
KÖK|Bitkiyi toprağa bağlayan bölüm|ROOT|The underground part of a plant
HEYKEL|Taş veya kilden üç boyutlu eser|STATUE|A figure carved in stone
KARTAL|Keskin gözlü büyük yırtıcı kuş|EAGLE|A large bird of prey with keen vision
ŞEKER|Çaya tat vermek için atılır|SUGAR|Sweet crystals added to tea
YAPRAK|Daldaki yeşil, ince bitki organı|LEAF|The flat green part of a plant
ŞAFAK|Güneş doğmadan önceki aydınlık|DAWN|The first light of day
ÇİVİ|Çekiçle çakılan sivri metal|NAIL|Metal fastener driven by a hammer
MÜZE|Tarihî eserlerin sergilendiği yer|MUSEUM|A building that displays artifacts
EŞEK|Anıran yük hayvanı|DONKEY|A pack animal that brays
POSTA|Mektupları taşır ve dağıtır|MAIL|Letters delivered to your home
KÜRE|Top biçiminde geometrik cisim|SPHERE|The shape of a ball
KURT|Sürü hâlinde avlanan yabani köpekgil|WOLF|A wild canine that howls
ÇUVAL|Tahıl taşınan büyük torba|SACK|A large bag for grain
GÖLGE|Işık kesilince oluşan karanlık şekil|SHADOW|A dark shape made by blocking light
PAMUK|Beyaz liflerinden iplik yapılır|COTTON|White fibers used to make soft cloth
ÇİÇEK|Bitkinin renkli, kokulu bölümü|FLOWER|A bloom with petals
KUTU|Kapaklı, köşeli küçük kap|BOX|A container with flat sides
ALARM|Belirlenen saatte çalan uyarı|TIMER|It counts down a set interval
TOP|Futbolda kaleye gönderilir|BALL|You kick it into a goal
KESER|Bir tarafı keskin, çekiç benzeri araç|AXE|A tool for chopping logs
TUZ|Denizden elde edilen beyaz çeşni|SALT|White seasoning from the sea
GÖL|Karalarla çevrili su birikintisi|LAKE|A body of water surrounded by land
BİBER|Acı veya tatlı olabilen sebze|PEPPER|A vegetable that can be hot or sweet
BAŞAK|Tahılın tanelerini taşıyan bölüm|GRAIN|A single seed of wheat
KAYAK|Karda kaymak için ayağa takılır|SKI|A long runner worn on snow
MİNARE|Caminin ezan okunan yüksek bölümü|DOME|A rounded roof
DÜMEN|Geminin yönünü belirleyen düzenek|RUDDER|A blade that steers a ship
TARLA|Üzerinde ekin yetiştirilen arazi|FIELD|Open land for growing crops
PETEK|Arıların altıgen gözlü yapısı|HONEY|Sweet food made by bees
YILDIZ|Gökte kendi ışığını yayan gök cismi|STAR|A glowing point in the night sky
""".trimIndent().lines().map { it.split('|') }

internal fun dailyDeck(day: String, english: Boolean, mode: DailyWordEvent, base: List<String>): List<EventWord> {
    val offset = if (english) 2 else 0
    val all = base.map { EventWord(it.substringBefore('|'), it.substringAfter('|')) } +
        dailyPairs.map { EventWord(it[offset], it[offset+1]) }
    // Three disjoint five-word hands per day. Each clue appears once per eight-day cycle.
    val deck = all.shuffled(Random(if (english) 6501 else 6502))
    val epoch = LocalDate.parse(day).toEpochDay()
    val start = Math.floorMod(epoch, 8L).toInt() * 15
    val today = deck.subList(start, start + 15).shuffled(Random(epoch))
    return today.drop(mode.ordinal * 5).take(5).sortedBy { it.word.length }
}

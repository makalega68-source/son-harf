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

// Original, separately authored clues, with no dependency on a competitive dictionary.
// New content is versioned so already played days retain their exact hands.
private val dailyPairsV2 = """
KARGA|Siyah tüyleri ve boğuk sesiyle tanınan kuş|CROW|A clever black bird
SERÇE|Şehirde sık rastlanan küçük kahverengi kuş|SPARROW|A small bird often seen near houses
KUZU|Koyunun yavrusu|LAMB|A young sheep
GEYİK|Boynuzları dallanan orman hayvanı|DEER|A woodland animal with antlers
TİLKİ|Gür kuyruklu kızıl yaban hayvanı|FOX|A wild animal with a bushy tail
KİRPİ|Tehlikede top gibi kıvrılan dikenli hayvan|HEDGEHOG|A small animal with a spiny coat
KURBAĞA|Hem karada hem suda yaşayan zıplayan hayvan|FROG|A jumping animal that can live near ponds
YUNUS|Sıçrayarak yüzen akıllı deniz memelisi|DOLPHIN|A playful marine mammal
AHTAPOT|Sekiz kollu deniz canlısı|OCTOPUS|A sea animal with eight arms
YENGEÇ|Kıskaçlı, yana doğru yürüyen canlı|CRAB|A shellfish with two claws
SİNCAP|Ağaçlarda yaşayan, yemiş biriktiren hayvan|SQUIRREL|An animal that stores nuts
KARINCA|Toplu yuva kuran, küçük çalışkan böcek|ANT|A tiny insect living in a colony
KELEBEK|Renkli kanatlarıyla çiçeklere konan böcek|MOTH|A winged insect often active at night
MARTI|Sahil çevresinde uçan beyaz kuş|GULL|A bird often seen near the sea
KAZ|Uzun boyunlu, sürülerle gezen su kuşu|GOOSE|A large water bird with a long neck
ÖRDEK|Göllerde yüzen perde ayaklı kuş|DUCK|A pond bird with webbed feet
KARGI|Sulak yerde yetişen uzun, sert gövdeli bitki|REED|A tall plant growing beside water
ÇINAR|Geniş gölgelik oluşturan iri gövdeli ağaç|BIRCH|A tree with often pale, peeling bark
LALE|Kadeh biçimli bahar çiçeği|TULIP|A cup-shaped spring flower
SÜMBÜL|Salkım çiçekleri ve kokusuyla tanınır|LILAC|A garden shrub with fragrant flower clusters
ZEYTİN|Yağı da elde edilen küçük çekirdekli meyve|OLIVE|A small fruit pressed for oil
KAYISI|Turuncu, yumuşak etli çekirdekli meyve|APRICOT|A soft orange fruit with a stone
KAVUN|Kalın kabuklu, hoş kokulu yaz meyvesi|MELON|A large fruit with juicy flesh
KARPUZ|İçi kırmızı ve sulu, yeşil kabuklu meyve|MANGO|A sweet tropical fruit with a large stone
NAR|Çok sayıda kırmızı tanesi olan meyve|PLUM|A smooth-skinned fruit with a pit
AYVA|Sert etli, sarı ve kokulu meyve|QUINCE|A firm yellow fruit often cooked
FINDIK|Küçük, yuvarlak kabuklu yemiş|HAZELNUT|A round nut from a shrub
BADEM|Uzun biçimli, sert kabuklu yemiş|ALMOND|A long oval edible nut
KESTANE|Pişince kabuğu soyulan iri yemiş|CHESTNUT|A nut often roasted in winter
MANTAR|Toprakta şapka biçiminde gelişebilen canlı|MUSHROOM|A fungus with a cap and stem
SOĞAN|Kat kat yapraklı, doğranırken göz yaşartabilen sebze|ONION|A bulb that can make you cry when cut
PATATES|Toprak altında yumrusu yetişen sebze|POTATO|A starchy tuber
HAVUÇ|Turuncu renkli kök sebze|CARROT|An orange root vegetable
ISPANAK|Yeşil yaprakları pişirilerek yenir|SPINACH|A leafy green vegetable
PİRİNÇ|Pilavın temel tanesi|RICE|A small grain often boiled
NOHUT|Humusun temel bakliyatı|CHICKPEA|A round legume used in hummus
MERCİMEK|Çorbası sık yapılan küçük bakliyat|LENTIL|A small flat legume
PEYNİR|Sütün mayalanmasıyla yapılan yiyecek|CHEESE|Food made by curdling milk
YOĞURT|Mayalanmış, kıvamlı süt ürünü|YOGURT|A thick fermented milk food
TEREYAĞI|Süt yağından elde edilen sürülebilir ürün|BUTTER|A spread made from milk fat
ÇORBA|Kaşıkla içilen sıcak yemek|SOUP|A liquid dish served in a bowl
PİLAV|Taneli tahılın pişirilmesiyle hazırlanan yemek|PASTA|Dough shaped and boiled
REÇEL|Meyvenin şekerle kaynatılmış hali|JAM|Fruit cooked with sugar
SİRKE|Ekşi tadı olan çeşni sıvısı|VINEGAR|A sour liquid used in food
PEKMEZ|Meyve suyunun yoğunlaştırılmasıyla yapılır|SYRUP|A thick sweet liquid
FİNCAN|Kahve içilen küçük kulplu kap|CUP|A small vessel for drinking
TEPSİ|Yiyecek taşımak için geniş düz kap|TRAY|A flat dish for carrying things
TENCERE|Ocakta yemek pişirme kabı|PAN|A metal vessel used for cooking
KEVGİR|Sıvıyı süzmeye yarayan delikli kap|SIEVE|A mesh used to separate solids
RENDE|Sebzeyi veya peyniri ufak parçalara ayırır|GRATER|A tool that shreds food
ÖNLÜK|Çalışırken elbiseyi lekeden koruyan giysi|APRON|A garment protecting clothes while cooking
KETEN|Liflerinden kumaş dokunan bitki|LINEN|Cloth made from flax fibers
İPLİK|Dokuma ve dikişte kullanılan ince lif dizisi|THREAD|A thin strand used for sewing
İĞNE|Dikişte kullanılan sivri, ince araç|NEEDLE|A slender tool for sewing
MAKARA|İpliğin veya şeridin sarıldığı silindir|SPOOL|A cylinder holding thread
KUMAŞ|İpliklerin dokunmasıyla elde edilen malzeme|FABRIC|Woven material used for clothing
PALTO|Soğukta giyilen dış giysi|COAT|An outer garment worn in cold weather
ELDİVEN|Elleri soğuktan koruyan giysi|GLOVE|A covering for the hand
ATKI|Boyna sarılan uzun örgü|SCARF|A strip of cloth worn around the neck
KEMER|Bel çevresine takılan bağ|BELT|A strap worn at the waist
ÇANTA|Eşyaları taşımak için kullanılan araç|BAG|A flexible container for belongings
VALİZ|Yolculukta kıyafet taşınan sert çanta|SUITCASE|A case for carrying travel items
BUHAR|Sıvı suyun gaz haline geçmesiyle oluşur|STEAM|Water in its vapor form
POTA|Metalin eritildiği ısıya dayanıklı kap|CRUCIBLE|A heat-resistant vessel used to melt material
TESTERE|Tahtayı kesen dişli araç|SAW|A toothed tool for cutting wood
MATKAP|Malzemede yuvarlak delik açan araç|DRILL|A tool for boring holes
VİDA|Yivli gövdesiyle parçaları birleştirir|SCREW|A fastener with a spiral thread
SOMUN|Cıvataya takılan dişli küçük parça|NUT|A threaded piece that fits a bolt
ZIMPARA|Yüzeyi aşındırarak pürüzsüzleştirir|EMERY|A dark abrasive mineral
MENGENE|İşlenen parçayı sıkıca tutan araç|VISE|A tool with jaws that hold a workpiece
FIRIN|Isıyla yemek veya malzeme pişirir|OVEN|A heated enclosed cooking space
OCAK|Tencerenin altında ısı üreten düzenek|STOVE|An appliance for heating and cooking
TAVAN|Odanın baş üzerindeki yüzeyi|CEILING|The inside upper surface of a room
DUVAR|Mekânları ayıran dik yüzey|WALL|An upright surface separating spaces
PENCERE|Işık ve hava geçişi sağlayan açıklık|WINDOW|An opening with glass in a wall
KAPI|Odalar arasında geçişi açıp kapatır|DOOR|A movable barrier at an entrance
BASAMAK|Merdivende ayağın konduğu tek bölüm|STEP|A single level on a staircase
ÇATI|Binayı yukarıdan örten bölüm|ROOF|The upper covering of a building
BALKON|Binadan dışarı uzanan küçük açık alan|BALCONY|An outdoor platform attached to a building
KORİDOR|Odaları birbirine bağlayan geçit|HALLWAY|A passage connecting rooms
VADİ|İki tepe arasında alçak uzanan yer|VALLEY|Low land between hills
YAYLA|Yüksekte bulunan geniş ve düz alan|PLATEAU|A flat area at higher elevation
KIYI|Karayla suyun birleştiği şerit|SHORE|Land beside a body of water
ADACIK|Çok küçük kara parçası, suyla çevrilidir|ISLET|A very small island
KÖRFEZ|Denizin karaya doğru genişçe girdiği bölüm|GULF|A large inlet of the sea
ŞELALE|Yüksekten aşağı akan doğal su|CASCADE|Water falling over a series of steps
MAĞARA|Kaya içinde oluşan doğal boşluk|CAVE|A natural hollow in rock
ÇÖL|Yağışın çok az olduğu geniş bölge|DESERT|A region with very little rain
RÜZGAR|Havanın bir yönde hareketi|WIND|Moving air
SİS|Görüşü azaltan ince su damlacıkları|FOG|Tiny water droplets reducing visibility
DOLU|Buluttan düşen buz parçaları|HAIL|Frozen pellets falling from clouds
KIRAĞI|Soğuk yüzeyde oluşan küçük buz kristalleri|FROST|Ice crystals on a cold surface
GÖKTAŞI|Uzaydan yeryüzüne ulaşan taş|METEOR|A bright trail caused by space debris
GEZEGEN|Bir yıldızın çevresinde dolanan gök cismi|PLANET|A large body orbiting a star
YÖRÜNGE|Bir cismin başka bir cisim çevresindeki yolu|ORBIT|A path around another body
MERCEK|Işığı kırıp odaklayabilen saydam parça|LENS|A curved transparent piece focusing light
PRİZMA|Işığı renklerine ayırabilen optik cisim|PRISM|A solid that can split light into colors
MİKROFON|Sesi elektrik işaretine dönüştüren araç|RECORDER|A device that records sounds
HOPARLÖR|Elektrik işaretinden ses oluşturan araç|SPEAKER|A device that produces sound
PİL|Kimyasal enerjiyle elektrik sağlayan araç|BATTERY|A source of stored electrical energy
KÜTLE|Cismin madde miktarını anlatan büyüklük|MASS|The amount of matter in an object
HACİM|Cismin uzayda kapladığı yerin ölçüsü|VOLUME|The space occupied by an object
AÇI|İki ışının ortak uçta oluşturduğu açıklık|ANGLE|The opening between two rays
ÇEMBER|Merkeze eşit uzaklıktaki noktaların bütünü|CIRCLE|A closed curve with equal distance from its center
KARE|Dört eşit kenarlı, dört dik açılı şekil|SQUARE|A four-sided figure with equal sides and right angles
ÜÇGEN|Üç kenarı olan düzlemsel şekil|TRIANGLE|A figure with three sides
ŞİFRE|Bilgiyi gizlemeye veya erişimi korumaya yarar|CIPHER|A system for encoding a message
HARİTA|Bir bölgenin kuşbakışı çizimi|MAP|A drawing showing an area
PERGEL|Çember çizmek için kullanılan iki kollu araç|DIVIDER|An instrument with two pointed legs for measuring distances
KROKİ|Bir yerin ölçeksiz kabataslak çizimi|SKETCH|A quick rough drawing
DESEN|Yüzeyde yinelenen veya düzenlenen biçimler|PATTERN|An arrangement that repeats
RENK|Işığın gözümüzde oluşturduğu nitelik|COLOR|A visual quality of light
TON|Bir rengin açıklık veya koyuluk derecesi|SHADE|A variation in the darkness of a color
EZGİ|Seslerin düzenli dizilişiyle oluşan müzik fikri|TUNE|A recognizable sequence of notes
RİTİM|Vuruşların zaman içindeki düzeni|RHYTHM|A pattern of beats over time
OYUN|Kurallarla veya serbestçe yapılan eğlenceli etkinlik|GAME|An activity played for enjoyment
BULMACA|Çözülmesi gereken düşünce oyunu|PUZZLE|A problem designed to be solved
SABIR|Beklerken veya zorlukta sakin kalma gücü|PATIENCE|The ability to stay calm while waiting
UMUT|İyi bir sonucun gerçekleşeceğine duyulan inanç|HOPE|Belief that something good may happen
DENGE|Karşıt güçlerin eşitlenmesiyle oluşan durum|BALANCE|An even distribution of weight or influence
""".trimIndent().lines().map { it.split('|') }

internal const val DAILY_DECK_V2_START = "2027-01-01"

/** Existing local progress without a version marker always belongs to the published v1 deck. */
internal fun dailyDeckVersion(day: String, pinned: Int?, legacyProgress: Boolean): Int =
    if (day < DAILY_DECK_V2_START || pinned == 1 || (pinned != 2 && legacyProgress)) 1 else 2

internal fun dailyDeck(day: String, english: Boolean, mode: DailyWordEvent, base: List<String>, version: Int = dailyDeckVersion(day, null, false)): List<EventWord> {
    val offset = if (english) 2 else 0
    val original = base.map { EventWord(it.substringBefore('|'), it.substringAfter('|')) } +
        dailyPairs.map { EventWord(it[offset], it[offset+1]) }
    val epoch = LocalDate.parse(day).toEpochDay()
    val deck: List<EventWord>
    val start: Int
    if (version == 1) {
        // Preserve historical v1 hands byte-for-byte, including their seed and day alignment.
        deck = original.shuffled(Random(if (english) 6501 else 6502))
        start = Math.floorMod(epoch, 8L).toInt() * 15
    } else {
        // 240 distinct words, three disjoint five-word hands daily for 16 days.
        // Stable cross-device puzzle selection; no adjacent repeat at the cycle boundary.
        val expanded = original + dailyPairsV2.map { EventWord(it[offset], it[offset+1]) }
        check(expanded.size == 240 && expanded.map { it.word }.distinct().size == 240)
        // Start with entirely new words so the last days of v1 cannot repeat at upgrade.
        val newWords = expanded.drop(original.size)
        deck = newWords.shuffled(Random(if (english) 7601 else 7602)) +
            original.shuffled(Random(if (english) 7603 else 7604))
        val sinceStart = epoch - LocalDate.parse(DAILY_DECK_V2_START).toEpochDay()
        start = Math.floorMod(sinceStart, 16L).toInt() * 15
    }
    val today = deck.subList(start, start + 15).shuffled(Random(epoch))
    return today.drop(mode.ordinal * 5).take(5).sortedBy { it.word.length }
}

/** All authored clues are available for offline learning; this never changes rated validation. */
internal fun offlineStudyWords(english: Boolean): List<EventWord> {
    val offset = if (english) 2 else 0
    return (dailyBaseWords(english).map { EventWord(it.substringBefore('|'),it.substringAfter('|')) } +
        (dailyPairs+dailyPairsV2).map { EventWord(it[offset],it[offset+1]) }).distinctBy { it.word }
}

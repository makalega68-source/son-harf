"""Navigate the shipping shell on a clean API 35 emulator, without creating an account."""
import pathlib, re, subprocess, time, xml.etree.ElementTree as ET
OUT=pathlib.Path('device')
OUT.mkdir(exist_ok=True)
APP='com.sonharf.game'
def adb(*args):
    return subprocess.check_output(["adb", *map(str,args)],timeout=40)
def shell(*args):
    return adb('shell',*args).decode('utf-8','replace').strip()
def shot(name):
    time.sleep(.75)
    data=adb('exec-out','screencap','-p')
    assert data.startswith(b"\x89PNG") and len(data)>10000
    (OUT/(name+'.png')).write_bytes(data)
    print('capture',name,len(data),flush=True)
def nodes():
    shell('rm','-f','/sdcard/nav77.xml')
    try:
        shell('uiautomator','dump','/sdcard/nav77.xml')
        xml=shell('cat','/sdcard/nav77.xml')
        (OUT/'last-view.xml').write_text(xml)
        return [n for n in ET.fromstring(xml).iter('node') if n.get('package')==APP]
    except (subprocess.CalledProcessError,ET.ParseError):
        return []
def labels(n):
    return [t.strip() for t in (n.get('text',''),n.get('content-desc','')) if t.strip()]
def find(label,items,part=False):
    for n in items:
        if any(label==s or (part and label in s) for s in labels(n)):
            return n
def get(label,part=False,seconds=21):
    end=time.monotonic()+seconds
    while True:
        items=nodes()
        n=find(label,items,part)
        if n is not None: return n
        if time.monotonic()>=end:
            raise AssertionError((label,[t for n in items for t in labels(n)][:60]))
        time.sleep(.8)
def touch(n):
    l,t,r,b=map(int,re.findall(r'\d+',n.get('bounds')))
    assert l<r and t<b
    shell('input','tap',(l+r)//2,(t+b)//2)
    time.sleep(.8)
def tap(label,part=False):
    touch(get(label,part))
def back():
    shell('input','keyevent','4')
    time.sleep(.9)
def launch(theme='petrol'):
    shell('am','force-stop',APP)
    shell('am','start','-W','-n',APP+'/.UiScreenshotActivity','--es','theme_review',theme)
    time.sleep(4)
    get('Son Harf oyna',seconds=40)
def tabs():
    items=nodes()
    for label in ['Ana sayfa','Oyunlar','Görevler','Kulüp','Profil']:
        assert find(label,items) is not None,label
def play():
    shell('settings','put','secure','immersive_mode_confirmations','confirmed')
    launch()
    tabs()
    shot('home')
    tap('Nasıl oynanır?')
    tap('ELMA')
    get('son harfi M',True)
    tap('MASA')
    get('Son Harf’e geç')
    shot('obi')
    tap('Ana sayfaya dön')
    print('PASS practice mistake, correction and return',flush=True)
    tap('Çöz')
    get('1 / 5')
    shot('puzzle')
    # The tile glyphs are painted on canvas. Use the four actual same-row button bounds.
    rows={}
    for n in nodes():
        if n.get('clickable')!='true' or n.get('enabled')!='true': continue
        x,y,r,b=map(int,re.findall(r'\d+',n.get('bounds')))
        rows.setdefault((y,b),[]).append(n)
    buttons=next(row for row in rows.values() if len(row)==4)
    touch(buttons[2])
    tap('Kontrol et')
    time.sleep(1)
    back()
    get('1/5')
    shot('progress')
    tap('Sürdür')
    get('2 / 5')
    back()
    print('PASS answer saved on home and resume at second word',flush=True)
    tap('Tüm oyunlar')
    get('Tek kişi')
    tabs()
    shot('games')
    tap('Düello')
    get('Akıl Savaşı')
    shot('duel')
    tap('Takım')
    get('Kulüp Savaşı')
    shot('team')
    tap('Hızlı')
    get('Üç Kale')
    shot('fast')
    tap('Tek kişi')
    get('Kelime Avı')
    tap('Oyun ara')
    tap('Oyun adı veya konu ara')
    shell('input','text','asker')
    time.sleep(1)
    if 'mInputShown=true' in shell('dumpsys','input_method'): back()
    get('Kale Meydanı')
    assert find('Kelime Avı',nodes()) is None
    shot('search')
    tap('Aramayı kapat')
    tap('Kelime Avı')
    get('KELİME AVI')
    back()
    get('Rakip beklemeden',True)
    print('PASS filters, text search, word hunt and retained solo filter',flush=True)
    tap('Maçlarım')
    get('Aktif')
    back()
    get('Rakip beklemeden',True)
    tap('Görevler')
    get('Sıradaki hedefin')
    tabs()
    shot('goals')
    tap('Sürdür')
    get('2 / 5')
    back()
    get('Sıradaki hedefin')
    tap('Hızlı eğitim')
    get('İlk düellon')
    tap('MASA')
    get('KELİMEYİ BAS')
    shot('training')
    tap('Ana sayfa')
    get('Son Harf oyna')
    print('PASS matches and goals back stack, training, fixed tabs',flush=True)
    tap('Atölye')
    get('Serbest antrenman',seconds=36)
    shot('workshop')
    if find('Günlük yarış ·',nodes(),True) is not None:
        tap('Günlük yarış ·',True)
        get('Yarışı başlat')
        shot('race')
        tap('Vazgeç')
    launch('black')
    shot('black')
    tap('Oyunlar')
    get('Tek kişi')
    tap('Takım')
    tap('Kulüp Savaşı')
    get('Mod seç',True)
    shot('arena')
    shell('am','force-stop',APP)
    shell('am','start','-W','-n',APP+'/.UiScreenshotActivity','--es','game_stage','navigation-scenarios','--es','theme_review','petrol')
    get('SIRA SENDE')
    shot('turn')
    tap('Maça dön')
    tap('Davetleri gör')
    tap('Maçları aç')
    tap('Günlük yarış')
    tap('Ödülü gör')
    get('QA passed')
    print('PASS synthetic states in real lobby: room ID, invite, multiple matches, workshop mission, ready reward',flush=True)
    launch('walnut')
    shot('walnut')
    shell('wm','size','864x1536')
    shell('wm','density','432')
    launch()
    tabs()
    shot('small')
    tap('Nasıl oynanır?')
    tap('Atla')
    get('Son Harf oyna')
    print('PASS workshop, club arena, themes and compact phone',flush=True)

adb('logcat','-b','crash','-c')
try:
    play()
except Exception as ex:
    print("FAILED",ex,flush=True)
    shot('failed')
    raise
finally:
    shell('wm','size','reset')
    shell('wm','density','reset')
    crash=adb('logcat','-b','crash','-d')
    (OUT/'crash.log').write_bytes(crash)
    if b'com.sonharf.game' in crash:
        print(crash.decode('utf-8','replace')[:2400])
        raise AssertionError('app crash')

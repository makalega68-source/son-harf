"use strict";
const $=id=>document.getElementById(id), K=window.KT;
const assetNames=["house","bench","lamp","flowers","logo","room","grass","dirt","stone","trophy","pond","forest","oak","rocks","market","house-upgrade","gold-manor","moon-manor","jade-manor","desk","royal-shelf","moon-lamp","royal-chair","castle-1","castle-2","castle-3","terrain","room-mobile","rug","shelf","chair","side-table","hero-gold-manor","hero-moon-manor","hero-jade-manor","hero-royal-shelf","hero-moon-lamp","hero-royal-chair"];
const paths=Object.fromEntries(assetNames.map(n=>[n,"assets/"+n+".webp?v=diyar6"])),textures={};
const storageKey="kt-village-prototype-20270102";
let state=K.blank();try{state=K.normalize(JSON.parse(localStorage.getItem(storageKey)))}catch{}
const tr=(a,b)=>state.lang==="en"?b:a, name=i=>i[state.lang], decks=()=>K.DECKS[state.lang], found=()=>K.found(state,state.lang,state.deck[state.lang]);
let modalItem=null,current="map",selected=0,visited=0,picks=[],toastTimer,mode="work",chainIndex=0,questIndex=0,editing=false;
function save(){try{localStorage.setItem(storageKey,JSON.stringify(state))}catch{}}
function wallet(){$("seals").textContent=K.spendableXP(state);$("xp-label").textContent=tr("Ustalık: ","Mastery: ")+K.xp(state)+" XP";$("seal-label").textContent="XP"}
function toast(msg){$("toast").textContent=msg;$("toast").hidden=false;clearTimeout(toastTimer);toastTimer=setTimeout(()=>$("toast").hidden=true,2700)}
function set(id,a,b){$(id).textContent=tr(a,b)}
function houseName(id){return id===0?tr("Evim","My home"):tr("Örnek ev ","Sample home ")+String(id).padStart(2,"0")}
function updateSelect(){$("house-title").textContent=houseName(selected);$("house-info").textContent=selected===0?tr("Ev seviyesi ","Home level ")+(state.homeUpgrade?2:1)+" · "+K.xp(state)+" XP":tr("Örnek ziyaret · gerçek kullanıcı yok.","Sample visit · no real player.");$("visit").textContent=selected===0?tr("Evime gir","Enter home"):tr("Ziyaret et","Visit");$("selection").querySelector("img").src=paths[selected===0?K.house(state):"house"]}
function view(id){if(id!=="room")editing=false;current=id;for(let k of ["map","room","work","club","shop"]){$(k+"-view").classList.toggle("active",id===k);$("nav-"+k).classList.toggle("selected",id===k)}
 $("selection").style.display=id==="map"?"flex":"none";
 if(id==="map"){requestAnimationFrame(resize);updateSelect()}if(id==="room")renderRoom();if(id==="work")renderMode();if(id==="club")renderClub();if(id==="shop")renderShop();
}
function describe(id){return K.CATALOG.find(x=>x.id===id)}
const slots={rug:[.50,.86,54],shelf:[.19,.73,23],bench:[.32,.81,34],lamp:[.80,.72,14],flowers:[.78,.88,15],desk:[.54,.78,34],chair:[.65,.88,25],"side-table":[.18,.89,18],"royal-shelf":[.24,.65,30],"moon-lamp":[.20,.77,15],"royal-chair":[.45,.90,27]};
function itemCard(i,isPremium){
 const wrap=document.createElement("div");wrap.className="item"+(isPremium?" premium "+i.id:"");const img=new Image();img.src=paths[isPremium?"hero-"+i.id:i.id];img.alt=name(i);img.loading="lazy";const title=document.createElement("strong");title.textContent=name(i);const b=document.createElement("button");
 if(isPremium){const active=i.type==="house"?state.housePreview===i.id:state.decorPreview.includes(i.id);img.className="hero-art";let hero=document.createElement("div");hero.className="hero-wrap";hero.append(img);let content=document.createElement("div");content.className="premium-content";const tag=document.createElement("span");tag.className="tag";tag.textContent=tr("Örnek fiyat: ","Sample price: ")+"₺"+i.price;content.append(title,tag,b);wrap.append(hero,content);b.textContent=active?tr("Denemeyi kaldır","Remove trial"):tr("Ücretsiz ön izle","Free preview");b.onclick=()=>preview(i)}
 else{const owned=state.owned.includes(i.id);b.textContent=owned?(state.placed.includes(i.id)?tr("Kaldır","Remove"):tr("Yerleştir","Place")):(i.cost*5)+" XP";wrap.append(img,title,b);b.onclick=()=>{if(owned){K.place(state,i.id);save();renderRoom()}else preview(i)}}
 return wrap
}
function positionObject(el,id,x,y){
 const slot=slots[id];el.style.left=(x*100)+"%";el.style.top=(y*100)+"%";el.style.width=slot[2]+"%";
 // Sorting by depth puts front objects in front of the ones near the wall.
 el.style.zIndex=id==="rug"?1:Math.round(y*100)+5;
}
function renderRoom(){
 $("room-title").textContent=houseName(visited);$("room-copy").textContent=visited===0?(editing?tr("Eşyaları tutup sürükle","Drag furniture to arrange"):tr("Kendi tasarımın","Your design")):tr("Örnek misafir evi","Sample guest home");
 $("room-design").hidden=visited!==0;$("room-premium").hidden=visited!==0;$("room-design").textContent=editing?tr("Bitti","Done"):tr("Düzenle","Decorate");
 $("room-drawer").hidden=visited!==0||!editing;
 $("roomscene").classList.toggle("editing",editing&&visited===0);$("room-objects").replaceChildren();
 if(visited===0)for(const i of K.CATALOG.filter(i=>i.type!=="house")){
  if(!state.placed.includes(i.id)&&!state.decorPreview.includes(i.id))continue;
  const slot=slots[i.id];if(!slot)continue;
  const el=new Image();el.src=paths[i.id];el.alt=name(i);el.draggable=false;el.className="furniture";el.dataset.item=i.id;
  const q=state.positions[i.id]||{x:slot[0],y:slot[1]};positionObject(el,i.id,q.x,q.y);
  el.addEventListener("pointerdown",e=>{if(!editing)return;e.preventDefault();el.setPointerCapture(e.pointerId);const bounds=$("roomscene").getBoundingClientRect();const start=state.positions[i.id]||{x:slot[0],y:slot[1]},ox=e.clientX,oy=e.clientY;
   const drag=ev=>{if(ev.pointerId!==e.pointerId)return;const x=Math.max(.12,Math.min(.88,start.x+(ev.clientX-ox)/bounds.width)),y=Math.max(.56,Math.min(.94,start.y+(ev.clientY-oy)/bounds.height));K.move(state,i.id,x,y);positionObject(el,i.id,x,y)};
   const end=ev=>{if(ev.pointerId!==e.pointerId)return;el.removeEventListener("pointermove",drag);el.removeEventListener("pointerup",end);el.removeEventListener("pointercancel",end);save()};el.addEventListener("pointermove",drag);el.addEventListener("pointerup",end);el.addEventListener("pointercancel",end)
  });$("room-objects").append(el)
 }
 $("decorations").replaceChildren();if(visited===0&&editing)for(const i of K.CATALOG.filter(i=>i.type==="free"))$("decorations").append(itemCard(i,false));
}
$("room-design").onclick=()=>{editing=!editing;renderRoom()};$("room-done").onclick=()=>{editing=false;renderRoom()};$("room-premium").onclick=()=>view("shop");
function renderShop(){$("free-upgrade").textContent=state.homeUpgrade?tr("Sahip olundu","Owned"):tr("40 XP ile al","Buy for 40 XP");$("free-upgrade").disabled=state.homeUpgrade;for(const [id,type] of [["premium-houses","house"],["premium-decor","decor"]]){$(id).replaceChildren();for(const i of K.CATALOG.filter(x=>x.type===type))$(id).append(itemCard(i,true))}}
$("free-upgrade").onclick=()=>{if(K.buyHome(state)){save();wallet();updateSelect();renderShop();toast(tr("Ev yükseltildi.","Home upgraded."))}else toast(tr("40 harcanabilir XP gerekli.","40 available XP required."))};
function preview(item){modalItem=item;$("preview").src=paths[item.type==="free"?item.id:"hero-"+item.id];$("preview").classList.toggle("cinematic",item.type!=="free");$("preview").alt=name(item);$("modal-title").textContent=name(item);const premium=item.type!=="free";
 if(premium){const active=item.type==="house"?state.housePreview===item.id:state.decorPreview.includes(item.id);$("modal-message").textContent=tr("Bu bir kozmetik deneme. Gerçek ödeme yapılmaz, XP veya maç avantajı vermez.","This is a cosmetic trial. No payment, XP or match advantage.");$("confirm").textContent=active?tr("Denemeyi kaldır","Remove trial"):tr("Evde dene","Try at home");$("confirm").disabled=false}
 else{$("modal-message").textContent=K.seals(state)>=item.cost?(item.cost*5)+tr(" XP harcanacak. Maç avantajı sağlamaz."," XP will be spent. No competitive advantage."):tr("Daha fazla XP kazanmalısın.","Earn more XP first.");$("confirm").textContent=tr("Onayla","Confirm");$("confirm").disabled=K.seals(state)<item.cost||state.owned.includes(item.id)}
 $("modal").hidden=false;$("cancel").focus()
}
function closeModal(){$("modal").hidden=true;modalItem=null}
$("cancel").onclick=closeModal;$("confirm").onclick=()=>{let i=modalItem;if(!i)return;let ok=i.type==="free"?K.buy(state,i.id):K.preview(state,i.id);if(!ok)return;save();closeModal();wallet();if(current==="room")renderRoom();if(current==="shop")renderShop();updateSelect();drawSoon();toast(i.type==="free"?tr("Dekor evine eklendi.","Decoration added."):tr("Kozmetik deneme güncellendi.","Cosmetic trial updated."))};
$("modal").addEventListener("click",e=>{if(e.target===$("modal"))closeModal()});document.addEventListener("keydown",e=>{if(e.key==="Escape"&&!$("modal").hidden)closeModal()});
function reward(status,id){if(status==="invalid"){$(id).textContent=tr("Tekrar dene. Bu örnek sözlükte yok.","Try again. Not in the sample dictionary.");return false}if(status==="repeat"){$(id).textContent=tr("Bu ödülü zaten kazandın.","You already earned this reward.");return false}save();wallet();$(id).textContent=tr("Doğru! +5 XP","Correct! +5 XP");return true}
function renderWork(){let deck=decks()[state.deck[state.lang]];$("word").textContent=picks.map(i=>deck.letters[i]).join("")||"—";$("letters").replaceChildren();Array.from(deck.letters).forEach((l,i)=>{let b=document.createElement("button");b.className="tile";b.textContent=l;b.disabled=picks.includes(i);b.setAttribute("aria-label",l);b.onclick=()=>{picks.push(i);renderWork()};$("letters").append(b)});$("erase").disabled=!picks.length;$("clear").disabled=!picks.length;$("submit").disabled=picks.length<3;$("found").textContent=tr("Bulduğun kelimeler: ","Your words: ")+(found().join(" · ")||tr("Henüz yok","None yet"));$("next").hidden=false}
$("erase").onclick=()=>{picks.pop();renderWork()};$("clear").onclick=()=>{picks=[];renderWork()};$("submit").onclick=()=>{const w=picks.map(i=>decks()[state.deck[state.lang]].letters[i]).join("");if(w.length<3)return;if(reward(K.word(state,state.lang,state.deck[state.lang],w),"feedback")){picks=[];renderWork()}};
$("next").onclick=()=>{state.deck[state.lang]=(state.deck[state.lang]+1)%decks().length;picks=[];save();renderWork();$("feedback").textContent=""};
function renderChain(){const d=K.CHAIN[state.lang][chainIndex];$("chain-seed").textContent=d.seed;$("chain-hint").textContent=d.hint;$("chain-rule").textContent=tr("Son harfle başlayan bir sözcük yaz: ","Enter a word starting with: ")+d.seed.at(-1);$("chain-input").value="";$("chain-feedback").textContent=state.earned.includes(K.key(state.lang,"chain",chainIndex))?tr("Ödül alındı. Yeni soruya geç.","Reward earned. Try the next prompt."):""}
function submitChain(){const word=$("chain-input").value.trim().toLocaleUpperCase(state.lang);reward(K.chain(state,state.lang,chainIndex,word),"chain-feedback")}
$("chain-submit").onclick=submitChain;$("chain-input").onkeydown=e=>{if(e.key==="Enter")submitChain()};$("chain-next").onclick=()=>{chainIndex=(chainIndex+1)%K.CHAIN[state.lang].length;renderChain()};
function renderQuest(){let d=K.QUESTS[state.lang][questIndex];$("quest-word").textContent=d.pattern;$("quest-hint").textContent=d.hint;$("quest-options").replaceChildren();let earned=state.earned.includes(K.key(state.lang,"quest",questIndex));$("quest-feedback").textContent=earned?tr("Doğru kelime: ","Correct word: ")+d.answer:"";for(const l of d.options){let b=document.createElement("button");b.textContent=l;b.disabled=earned;b.onclick=()=>{if(reward(K.quest(state,state.lang,questIndex,l),"quest-feedback")){for(const q of $("quest-options").children)q.disabled=true;$("quest-feedback").textContent+=" · "+d.answer}};$("quest-options").append(b)}}
$("quest-next").onclick=()=>{questIndex=(questIndex+1)%K.QUESTS[state.lang].length;renderQuest()};
function renderMode(){for(const m of ["work","chain","quest"]){$(m+"-panel").hidden=mode!==m; $("mode-"+m).classList.toggle("selected",mode===m)}if(mode==="work")renderWork();if(mode==="chain")renderChain();if(mode==="quest")renderQuest()}
for(const m of ["work","chain","quest"])$("mode-"+m).onclick=()=>{mode=m;renderMode()};
function renderClub(){let level=K.tier(state),available=K.xp(state)-state.clubXP,next=level===1?10:35;$("castle-art").src=paths["castle-"+level];$("castle-tier").textContent=tr("Kale seviyesi ","Castle level ")+level;$("club-xp").textContent=state.clubXP+" / "+next+tr(" ortak XP"," shared XP");$("club-progress").max=next;$("club-progress").value=state.clubXP;$("club-wallet").textContent=tr("Yatırabileceğin XP: ","XP available to contribute: ")+available;$("donate-five").disabled=available<5||level===3;$("donate-all").disabled=!available||level===3;}
function donate(n){if(K.tier(state)===3)return;if(K.donate(state,Math.min(n,35-state.clubXP))){save();renderClub();drawSoon();toast(tr("Kale katkısı kaydedildi.","Castle contribution saved."))}}
$("donate-five").onclick=()=>donate(5);$("donate-all").onclick=()=>donate(K.xp(state)-state.clubXP);$("club-games").onclick=()=>view("work");$("shop-room").onclick=()=>{visited=0;view("room")};
for(const k of ["map","room","work","club","shop"])$("nav-"+k).onclick=()=>{if(k==="room")visited=0;view(k)};$("back-map").onclick=()=>view("map");$("visit").onclick=()=>{visited=selected;view("room")};
function localize(){document.documentElement.lang=state.lang;$("lang").textContent=state.lang==="tr"?"EN":"TR";
 const labels={
 "nav-map":["Köy","Village"],"nav-room":["Evim","Home"],"nav-work":["Oyunlar","Games"],"nav-club":["Kulüp","Club"],"nav-shop":["Mağaza","Shop"],
 "find":["Ara","Find"],"home":["Evim","Home"],"map-label":["Sürükle · İki parmakla yakınlaştır · Eve veya kaleye dokun","Drag · Pinch to zoom · Tap homes or castle"],
 "room-premium":["Mağaza","Shop"],"room-done":["Bitti","Done"],"room-inventory-title":["Eşyalar","Furniture"],"room-help":["Yerleştirdiğin eşyaları sürükle; sahip olduklarını kaldırıp yeniden ekleyebilirsin.","Drag placed objects; remove or place owned items again."],"back-map":["Köye dön","Back to village"],"games-title":["Kelime meydanı","Word arena"],"mode-work":["Atölye","Workshop"],"mode-chain":["Son Harf","Last Letter"],"mode-quest":["Kelime Avı","Word Hunt"],
 "work-description":["Harfleri dokunarak seç. En az 3 harfli kelimeler oluştur. Her yeni kelime +5 XP.","Tap letters to make words of at least 3 letters. Each new word earns 5 XP."],
 "erase":["Sil","Erase"],"clear":["Temizle","Clear"],"submit":["Kelimeyi bas","Press word"],"next":["Yeni harfler","Next letters"],
 "chain-heading":["Son Harf","Last Letter"],"chain-submit":["Gönder","Submit"],"chain-next":["Sonraki","Next"],"quest-heading":["Kelime Avı","Word Hunt"],"quest-rule":["Eksik harfi tamamla.","Find the missing letter."],"quest-next":["Sonraki","Next"],
 "club-title":["Kulüp Kalesi","Club Castle"],"donate-five":["5 XP yatır","Contribute 5 XP"],"donate-all":["Tümünü yatır","Contribute all"],"club-rule":["Örnek kulüp: oynayarak kazanılan ayrı kulüp katkı XP’siyle gelişir. Para veya kozmetik avantajı yoktur.","Sample club: develops through a separate earned club XP balance. No money or cosmetic advantage."],"club-games":["Kelime oyna","Play words"],
 "free-title":["Oyunla kazanılan ev","Earned home"],"free-name":["Taş Usta Konağı","Stone Master Manor"],"free-note":["Yalnız oyunla kazanılan XP ile","Only with XP earned through play"],"shop-title":["Diyar Koleksiyonu","Realm Collection"],"shop-intro":["İhtişamlı görünüm, eşit rekabet. Fiyatlar tasarım örneğidir, gerçek ödeme yok. Bir görünümü evinde dene.","Prestige without competitive advantage. Prices are illustrative; no real payments. Try a look in your home."],"shop-houses":["Malikâneler","Manors"],"shop-decor":["İç mekân koleksiyonu","Interior collection"],"shop-room":["Evime dön","Back to home"],
 "proto":["Çevrim dışı prototip · Gerçek hesap / satın alma yok","Offline prototype · No real account / purchase"],"cancel":["Vazgeç","Cancel"]};
 for(const [id,[a,b]] of Object.entries(labels))set(id,a,b);
 const aria={"map-view":["Kelime köyü haritası","Word village map"],"map":["30 örnek ev ve ortak kale haritası","Map of 30 sample homes and shared castle"],"room-view":["Ev içi","Home interior"],"work-view":["Kelime meydanı","Word arena"],"search":["Ev ara","Find home"],"find":["Ara","Find"],"home":["Kendi evime dön","Center on my home"],"plus":["Yakınlaştır","Zoom in"],"minus":["Uzaklaştır","Zoom out"],"center":["Meydana dön","Return to square"],"chain-input":["Kelime","Word"]};for(const [id,[a,b]] of Object.entries(aria))$(id).setAttribute("aria-label",tr(a,b));document.querySelector("nav").setAttribute("aria-label",tr("Köy gezintisi","Village navigation"));document.querySelector(".roomscene").setAttribute("aria-label",tr("Örnek ev içi","Sample home interior"));
 
$("search").placeholder=tr("Ev adı veya numarası","Home name or number");$("chain-input").placeholder=tr("Kelime yaz","Enter word");$("feedback").textContent="";wallet();updateSelect();view(current);
}
$("lang").onclick=()=>{state.lang=state.lang==="tr"?"en":"tr";picks=[];chainIndex=questIndex=0;save();localize()};
const map=$("map"),ctx=map.getContext("2d",{alpha:false});
// Inspired by aerial settlement maps, but all art, layout and landmarks are original.
const WW=2760,HH=1840;
const HOUSE_SIZE=285,HOUSE_HEIGHT=247,HALF_HOUSE=HOUSE_SIZE/2;
// The meadow is one continuous original terrain render. All homes remain independent,
// stable IDs on the landscape; only positions and visual scale changed.
const placements=[
 [383,328],[138,112],[263,139],[392,68],[511,101],[650,95],[790,118],
 [103,239],[221,254],[337,221],[454,211],[579,228],[704,204],[826,243],
 [128,365],[249,368],[650,350],[787,353],
 [130,466],[252,464],[386,431],[604,451],[729,457],[858,452],
 [173,555],[295,568],[418,553],[560,572],[698,560],[816,553]
];
const parcels=placements.map(([x,y])=>[x*2.76,y*2.76]);
const houses=parcels.map(([x,y],id)=>({x,y,id,name:id===0?"Evim":"Örnek ev "+String(id).padStart(2,"0")}));
const landmarks=[
 {kind:"castle",x:503*2.76,y:344*2.76,w:365,h:365,label:"Kulüp Kalesi"},
 {kind:"market",x:490*2.76,y:466*2.76,w:170,h:170,label:"Köy Pazarı"}
];
const objects=[...landmarks.map(s=>({...s,sort:s.y+s.h*.42})),...houses.map(h=>({...h,kind:"house",w:HOUSE_SIZE,h:HOUSE_HEIGHT,sort:h.y+HOUSE_HEIGHT*.42}))].sort((a,b)=>a.sort-b.sort);
let cam={x:1210,y:920,z:.58},W=0,H=0,dpr=1,raf=0,groundCanvas=null,firstResize=true;
function screenToWorld(x,y){return{x:cam.x+(x-W/2)/cam.z,y:cam.y+(y-H/2)/cam.z}}
function minZoom(){return Math.max(.32,W/WW,H/HH)}
function clamp(){
 cam.z=Math.max(minZoom(),Math.min(1.85,cam.z));
 const halfW=Math.min(WW/2,W/(2*cam.z)),halfH=Math.min(HH/2,H/(2*cam.z));
 cam.x=Math.max(halfW,Math.min(WW-halfW,cam.x));cam.y=Math.max(halfH,Math.min(HH-halfH,cam.y))
}
function resetCam(){cam={x:1210,y:920,z:W<550?.44:.62};clamp()}
function resize(){const r=map.getBoundingClientRect();if(!r.width||!r.height)return;W=r.width;H=r.height;dpr=Math.min(2,devicePixelRatio||1);
 if(firstResize){resetCam();firstResize=false}else clamp();
 map.width=Math.round(W*dpr);map.height=Math.round(H*dpr);drawSoon()}
function drawSoon(){if(!raf&&current==="map")raf=requestAnimationFrame(()=>{raf=0;draw()})}
function visible(x,y,w,h){let a=screenToWorld(0,0),b=screenToWorld(W,H);return x+w/2>a.x&&x-w/2<b.x&&y+h/2>a.y&&y-h/2<b.y}
function sprite(kind,x,y,w,h,shadow=false){
 if(!visible(x,y,w+60,h+60))return;const image=textures[kind];
 if(!image?.complete||!image.naturalWidth)return;
 const ratio=Math.min(w/image.naturalWidth,h/image.naturalHeight),iw=image.naturalWidth*ratio,ih=image.naturalHeight*ratio;
 const sx=x-iw/2,sy=y+h/2-ih;
 if(shadow){ctx.save();ctx.shadowColor="#19291ccb";ctx.shadowBlur=10*cam.z*dpr;ctx.shadowOffsetX=12*cam.z*dpr;ctx.shadowOffsetY=8*cam.z*dpr;ctx.drawImage(image,sx,sy,iw,ih);ctx.restore()}
 else ctx.drawImage(image,sx,sy,iw,ih)
}
function ellipse(x,y,xr,yr,color){ctx.fillStyle=color;ctx.beginPath();ctx.ellipse(x,y,xr,yr,0,0,Math.PI*2);ctx.fill()}
function pill(text,x,y,active,landmark=false){
 const z=cam.z;ctx.font=(active||landmark?"700 ":"600 ")+Math.max(13,13/z)+"px system-ui";
 const w=ctx.measureText(text).width+18/z,h=25/z;
 ctx.fillStyle=active?"#ead4a5":"#1d3028e6";
 ctx.strokeStyle=active?"#fff0c5":landmark?"#b49e65":"#5c6b4e";ctx.lineWidth=1/z;
 ctx.beginPath();ctx.roundRect(x-w/2,y-h/2,w,h,5/z);ctx.fill();ctx.stroke();
 ctx.fillStyle=active?"#3a2718":landmark?"#efdbad":"#f6f2e3";ctx.textAlign="center";ctx.textBaseline="middle";ctx.fillText(text,x,y);
}
// Continuous realistic meadow: no tiled repeats or vector roads.
function ready(name){const i=textures[name];return i?.complete&&i.naturalWidth>0}
function getGround(){
 if(groundCanvas)return groundCanvas;
 const c=document.createElement("canvas");c.width=WW;c.height=HH;
 const g=c.getContext("2d",{alpha:false});g.fillStyle="#69754a";g.fillRect(0,0,WW,HH);
 if(ready("terrain"))g.drawImage(textures.terrain,0,0,WW,HH);
 groundCanvas=c;return c;
}
function draw(){
 ctx.setTransform(dpr,0,0,dpr,0,0);ctx.fillStyle="#506c3d";ctx.fillRect(0,0,W,H);
 ctx.save();ctx.translate(W/2,H/2);ctx.scale(cam.z,cam.z);ctx.translate(-cam.x,-cam.y);
 ctx.drawImage(getGround(),0,0,WW,HH);
 for(const h of objects){
  if(!visible(h.x,h.y,h.w+20,h.h+20))continue;
  if(h.kind!=="house"){sprite(h.kind==="castle"?"castle-"+K.tier(state):h.kind,h.x,h.y,h.w,h.h,true);continue}
  const skin=h.id===0?K.house(state):"house";
  const special=skin!=="house",size=special?HOUSE_SIZE+10:HOUSE_SIZE;
  const height=special?HOUSE_HEIGHT+9:HOUSE_HEIGHT;
  sprite(skin,h.x,h.y,size,height,true);
  // Warm localized points of light, not a halo around the whole building.
  if(h.id===0&&state.housePreview&&!matchMedia("(prefers-reduced-motion: reduce)").matches){
   ctx.save();const a=.09+.055*Math.sin(performance.now()/820);const g=ctx.createRadialGradient(h.x+27,h.y+32,1,h.x+27,h.y+32,29);
   const glow=state.housePreview==="moon-manor"?"166,132,238":state.housePreview==="jade-manor"?"133,216,167":"255,204,126";g.addColorStop(0,"rgba("+glow+","+(a+.08)+")");g.addColorStop(1,"rgba("+glow+",0)");ctx.fillStyle=g;ctx.fillRect(h.x-4,h.y+2,62,61);ctx.restore()
  }
  // Furniture lives in the home. It is deliberately not drawn next to the estate at building scale.
 }
 for(const h of houses)if(visible(h.x,h.y+126,210,44)&&(cam.z>.48||h.id===selected||h.id===0))pill(houseName(h.id),h.x,h.y+126,h.id===selected);
 for(const h of landmarks)if(visible(h.x,h.y+h.h/2,190,48)&&cam.z>.34)pill(h.kind==="castle"?tr("Kulüp Kalesi","Club Castle"):tr("Köy Pazarı","Village Market"),h.x,h.y+h.h*.48,false,true);
 ctx.restore()
}
function focus(id){selected=id;let h=houses[id];cam.x=h.x;cam.y=h.y+28;cam.z=Math.max(.58,Math.min(.84,cam.z));clamp();updateSelect();drawSoon()}
function zoom(scale,x=W/2,y=H/2){let p=screenToWorld(x,y);cam.z=Math.max(minZoom(),Math.min(1.85,cam.z*scale));cam.x=p.x-(x-W/2)/cam.z;cam.y=p.y-(y-H/2)/cam.z;clamp();drawSoon()}
$("plus").onclick=()=>zoom(1.22);$("minus").onclick=()=>zoom(1/1.22);$("center").onclick=()=>{resetCam();drawSoon()};$("home").onclick=()=>focus(0);
function find(){let q=$("search").value.trim().toLocaleLowerCase(state.lang);if(!q){toast(tr("Ev numarasını veya adını yaz.","Enter a home number or name."));return}
 let i=houses.findIndex(h=>houseName(h.id).toLocaleLowerCase(state.lang)===q||String(h.id)===q||String(h.id).padStart(2,"0")===q);
 if(i<0){toast(tr("Bu örnek ev bulunamadı.","Sample home not found."));return}focus(i);$("search").blur()}
$("find").onclick=find;$("search").addEventListener("keydown",e=>{if(e.key==="Enter")find()});
const pointers=new Map();let tapStart=null,gesture=false;
const local=e=>({x:e.clientX-map.getBoundingClientRect().left,y:e.clientY-map.getBoundingClientRect().top});
map.addEventListener("pointerdown",e=>{map.setPointerCapture(e.pointerId);let p=local(e);pointers.set(e.pointerId,p);if(pointers.size===1){tapStart=p;gesture=false}else gesture=true});
map.addEventListener("pointermove",e=>{if(!pointers.has(e.pointerId))return;let old=pointers.get(e.pointerId),p=local(e);
 if(pointers.size===1){if(Math.hypot(p.x-tapStart.x,p.y-tapStart.y)>7)gesture=true;if(gesture){cam.x-=(p.x-old.x)/cam.z;cam.y-=(p.y-old.y)/cam.z;clamp();drawSoon()}}
 else if(pointers.size===2){let other=[...pointers.entries()].find(([id])=>id!==e.pointerId)[1];let a=Math.hypot(old.x-other.x,old.y-other.y),b=Math.hypot(p.x-other.x,p.y-other.y);if(a>8)zoom(b/a,(p.x+other.x)/2,(p.y+other.y)/2)}
 pointers.set(e.pointerId,p)});
function endPointer(e){if(!pointers.has(e.pointerId))return;const p=local(e);pointers.delete(e.pointerId);
 if(!gesture&&pointers.size===0&&e.type==="pointerup"){let w=screenToWorld(p.x,p.y);let hit=[...houses].sort((a,b)=>b.y-a.y).find(h=>Math.abs(w.x-h.x)<HALF_HOUSE&&Math.abs(w.y-h.y)<HOUSE_HEIGHT/2+15);if(hit){selected=hit.id;updateSelect();drawSoon()}else {const l=landmarks.find(q=>Math.abs(w.x-q.x)<q.w/2&&Math.abs(w.y-q.y)<q.h/2);if(l)view(l.kind==="castle"?"club":"shop")}}
 if(!pointers.size)tapStart=null;
}
map.addEventListener("pointerup",endPointer);map.addEventListener("pointercancel",endPointer);map.addEventListener("wheel",e=>{e.preventDefault();let p=local(e);zoom(Math.exp(-e.deltaY*.0015),p.x,p.y)},{passive:false});
map.addEventListener("keydown",e=>{if(e.key==="+")zoom(1.2);else if(e.key==="-")zoom(1/1.2);else{const v={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]}[e.key];if(!v)return;cam.x+=v[0]*75/cam.z;cam.y+=v[1]*75/cam.z;clamp();drawSoon()}e.preventDefault()});
new ResizeObserver(resize).observe(map);
document.querySelectorAll("[data-img]").forEach(el=>el.src=paths[el.dataset.img]);
for(let kind of ["terrain","house","house-upgrade","gold-manor","moon-manor","jade-manor","castle-1","castle-2","castle-3","market"]){let img=new Image();img.onload=()=>{if(kind==="terrain")groundCanvas=null;drawSoon()};img.src=paths[kind];textures[kind]=img}
localize();resize();setInterval(()=>{if(current==="map"&&state.housePreview&&!document.hidden&&!matchMedia("(prefers-reduced-motion: reduce)").matches)drawSoon()},120);

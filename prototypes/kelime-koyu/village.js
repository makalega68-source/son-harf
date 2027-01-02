"use strict";
const $=id=>document.getElementById(id);
const assetNames=["house","bench","lamp","flowers","logo","room","grass","dirt","stone","trophy","tower","pond","forest","oak","rocks","market"];
const paths=Object.fromEntries(assetNames.map(n=>[n,"assets/"+n+".webp?v=diyar4"]));
const textures={};
const catalog=[{id:"flowers",name:"Çiçeklik",cost:2},{id:"bench",name:"Meşe bank",cost:4},{id:"lamp",name:"Pirinç fener",cost:6}];
const decks=[
 {letters:"KALEM",words:["ELMA","KALE","KALEM","KEL","MAL","LAKE","EMLAK","KAL","ALEM","ELA","AMEL","KELAM"]},
 {letters:"KİTAP",words:["KİTAP","KAT","PAT","TAK","PİK","KİT","AKİT","KAP","TİP","AİT","ATİK","PAK","PATİ","PATİK","TAKİP"]}
];
// This is a deliberately isolated local demo, not a production wallet or dictionary service.
function fresh(){return{version:1,seals:0,owned:[],deck:0,found:[[],[]]}}
function load(){
 try{let s=JSON.parse(localStorage.getItem("kt-village-prototype-20270102"));if(s?.version!==1)return fresh();
 const owned=catalog.filter(i=>Array.isArray(s.owned)&&s.owned.includes(i.id)).map(i=>i.id);
 const found=decks.map((d,i)=>d.words.filter(w=>Array.isArray(s.found?.[i])&&s.found[i].includes(w)));
 const earned=found.reduce((a,v)=>a+v.length,0),spent=catalog.filter(i=>owned.includes(i.id)).reduce((a,i)=>a+i.cost,0);
 if(spent>earned)return fresh();
 return{version:1,seals:earned-spent,owned,deck:s.deck===1?1:0,found};
 }catch{return fresh()}
}
let state=load(),modalItem=null,current="map",selected=0,visited=0,picks=[],toastTimer;
function save(){try{localStorage.setItem("kt-village-prototype-20270102",JSON.stringify(state))}catch{}}
function wallet(){$("seals").textContent=state.seals}
function toast(msg){$("toast").textContent=msg;$("toast").hidden=false;clearTimeout(toastTimer);toastTimer=setTimeout(()=>$("toast").hidden=true,2200)}
function updateSelect(){let h=houses[selected];$("house-title").textContent=h.name;$("house-info").textContent=selected===0?"Kelime ustalığınla kazan, evini güzelleştir.":"Örnek ev · Bu prototipte gerçek kullanıcı yok.";$("visit").textContent=selected===0?"Evime gir":"Örnek evi ziyaret et"}
function view(id){
 current=id;
 for(let k of ["map","room","work"]){$(k+"-view").classList.toggle("active",id===k);$("nav-"+k).classList.toggle("selected",id===k)}
 $("selection").style.display=id==="map"?"flex":"none";
 if(id==="map"){requestAnimationFrame(resize)}
 if(id==="room")renderRoom();
 if(id==="work")renderWork();
}
function renderRoom(){
 $("room-title").textContent=visited===0?"Evim":houses[visited].name;
 $("room-copy").textContent=visited===0?"Ustalıkla kazandığın mühürlerle evine karakter kat.":"Misafir ön izlemesi · Bu örnek ev düzenlenemez.";
 $("decorations").hidden=visited!==0;$("decorations").style.display=visited===0?"grid":"none";
 document.querySelector(".roomscene .flowers").hidden=visited===0&&!state.owned.includes("flowers");
 document.querySelector(".roomscene .bench").hidden=visited===0&&!state.owned.includes("bench");
 document.querySelector(".roomscene .lamp").hidden=visited===0&&!state.owned.includes("lamp");
 $("trophy").hidden=visited!==0||state.found.flat().length<5;
 $("decorations").replaceChildren();
 if(visited!==0)return;
 for(let item of catalog){
  const wrap=document.createElement("div");wrap.className="item";const img=new Image();img.src=paths[item.id];img.alt=item.name;
  const title=document.createElement("strong");title.textContent=item.name;const b=document.createElement("button");
  b.textContent=state.owned.includes(item.id)?"Sahip olundu":item.cost+" mühür";
  b.disabled=state.owned.includes(item.id);b.onclick=()=>preview(item);
  wrap.append(img,title,b);$("decorations").append(wrap)
 }
}
function preview(item){
 modalItem=item;$("preview").src=paths[item.id];$("preview").alt=item.name;
 $("modal-title").textContent=item.name;$("modal-message").textContent=state.seals>=item.cost?item.cost+" örnek mühür harcanacak. Dekor evine eklenir, maç avantajı sağlamaz.":"Bu dekor için "+(item.cost-state.seals)+" mühür daha kazanmalısın.";
 $("confirm").disabled=state.seals<item.cost||state.owned.includes(item.id);$("modal").hidden=false;$("cancel").focus();
}
function closeModal(){$("modal").hidden=true;modalItem=null}
$("cancel").onclick=closeModal;
$("confirm").onclick=()=>{const item=modalItem;if(!item||state.owned.includes(item.id)||state.seals<item.cost)return;state.seals-=item.cost;state.owned.push(item.id);save();closeModal();wallet();renderRoom();drawSoon();toast("Dekor evine eklendi.")};
$("modal").addEventListener("click",e=>{if(e.target===$("modal"))closeModal()});
document.addEventListener("keydown",e=>{if(e.key==="Escape"&&!$("modal").hidden)closeModal()});
function renderWork(){
 let deck=decks[state.deck];$("word").textContent=picks.map(i=>deck.letters[i]).join("")||"—";$("letters").replaceChildren();
 Array.from(deck.letters).forEach((l,i)=>{let b=document.createElement("button");b.className="tile";b.textContent=l;b.disabled=picks.includes(i);b.setAttribute("aria-label",l+" harfi");b.onclick=()=>{picks.push(i);renderWork()};$("letters").append(b)});
 $("erase").disabled=!picks.length;$("clear").disabled=!picks.length;$("submit").disabled=picks.length<3;
 $("found").textContent="Bulduğun kelimeler: "+(state.found[state.deck].join(" · ")||"Henüz yok");
 $("next").hidden=state.found[state.deck].length<3;
}
$("erase").onclick=()=>{picks.pop();renderWork()};$("clear").onclick=()=>{picks=[];renderWork()};
$("submit").onclick=()=>{let d=decks[state.deck],w=picks.map(i=>d.letters[i]).join("");if(w.length<3)return;
 if(!d.words.includes(w)){$("feedback").textContent="Bu sözcük örnek sözlükte yok. Yeniden dene.";return}
 if(state.found[state.deck].includes(w)){$("feedback").textContent="Bu kelimeyi zaten buldun.";return}
 state.found[state.deck].push(w);state.seals++;picks=[];save();wallet();renderWork();$("feedback").textContent=w+" kabul edildi · +1 mühür"
};
$("next").onclick=()=>{state.deck=(state.deck+1)%decks.length;picks=[];save();renderWork();$("feedback").textContent="Yeni harfler hazır."};
$("nav-map").onclick=()=>view("map");$("nav-room").onclick=()=>{visited=0;view("room")};
$("nav-work").onclick=()=>{view("work");$("feedback").textContent=""};$("back-map").onclick=()=>view("map");
$("visit").onclick=()=>{visited=selected;view("room")};
const map=$("map"),ctx=map.getContext("2d",{alpha:false});
// Inspired by aerial settlement maps, but all art, layout and landmarks are original.
const WW=2650,HH=1850;
const HOUSE_SIZE=270,HOUSE_HEIGHT=202,HALF_HOUSE=HOUSE_SIZE/2;
const parcels=[
 [1030,780],[335,250],[710,195],[1070,270],[1480,205],[1870,265],[2285,225],
 [170,565],[515,580],[915,460],[1370,520],[1790,525],[2180,575],[335,895],
 [695,900],[1645,850],[2140,885],[2450,700],[150,1220],[530,1240],[925,1160],
 [1330,1300],[1720,1190],[2110,1230],[2460,1180],[320,1590],[750,1585],[1120,1610],
 [1530,1600],[1960,1585]
];
const houses=parcels.map(([x,y],id)=>({x,y,id,name:id===0?"Evim":"Örnek ev "+String(id).padStart(2,"0")}));
const landmarks=[
 {kind:"tower",x:1315,y:855,w:280,h:280,label:"Bilgelik Kulesi"},
 {kind:"pond",x:1555,y:1050,w:220,h:205,label:"Fısıltı Gölü"},
 {kind:"market",x:1200,y:1110,w:162,h:162,label:"Köy Pazarı"},
 {kind:"pond",x:2390,y:1540,w:252,h:235}
];
// Grove and rock placements leave all homestead parcels open and separately selectable.
const scenery=[...landmarks];
const natural=[
 ["forest",110,170,208],["forest",485,80,175],["forest",910,90,165],["forest",1290,75,192],
 ["forest",1725,105,172],["forest",2050,75,188],["forest",2500,165,215],
 ["forest",100,810,140],["oak",340,440,92],["oak",770,365,104],["rocks",1175,430,110],
 ["forest",1570,385,175],["oak",2020,400,108],["forest",2430,425,190],
 ["forest",395,720,150],["oak",755,680,100],["oak",1135,590,90],["forest",1500,675,150],
 ["oak",1940,725,102],["rocks",2290,885,95],["forest",130,1010,156],
 ["forest",505,1035,144],["oak",820,1015,98],["oak",1100,930,93],["oak",1455,925,83],
 ["forest",1920,965,168],["oak",2360,1000,96],["forest",350,1380,165],
 ["forest",740,1380,175],["oak",1075,1360,104],["forest",1530,1370,150],
 ["oak",1930,1375,103],["forest",2520,1430,178],
 ["forest",92,1580,195],["forest",535,1745,170],["forest",940,1770,170],
 ["forest",1340,1760,182],["forest",1735,1760,181],["forest",2175,1705,185],
 ["forest",2535,1755,177],["rocks",1390,1080,78],["rocks",1835,1445,100],
 ["oak",2230,1375,102],["rocks",615,1450,74]
];
for(const [kind,x,y,size] of natural){
 if(houses.some(h=>Math.hypot(x-h.x,y-h.y)<(size*.40+114)))continue;
 if(landmarks.some(h=>Math.hypot(x-h.x,y-h.y)<(size*.36+h.w*.37)))continue;
 scenery.push({kind,x,y,w:size,h:size})
}
const objects=[...scenery.map(s=>({...s,sort:s.y+s.h*.34})),...houses.map(h=>({...h,kind:"house",w:HOUSE_SIZE,h:HOUSE_HEIGHT,sort:h.y+HOUSE_HEIGHT*.42}))].sort((a,b)=>a.sort-b.sort);
let cam={x:1185,y:855,z:.72},W=0,H=0,dpr=1,raf=0,groundCanvas=null,firstResize=true;
function screenToWorld(x,y){return{x:cam.x+(x-W/2)/cam.z,y:cam.y+(y-H/2)/cam.z}}
function minZoom(){return Math.max(.34,W/WW,H/HH)}
function clamp(){
 cam.z=Math.max(minZoom(),Math.min(1.85,cam.z));
 const halfW=Math.min(WW/2,W/(2*cam.z)),halfH=Math.min(HH/2,H/(2*cam.z));
 cam.x=Math.max(halfW,Math.min(WW-halfW,cam.x));cam.y=Math.max(halfH,Math.min(HH-halfH,cam.y))
}
function resetCam(){cam={x:1185,y:855,z:W<550?.62:.72};clamp()}
function resize(){const r=map.getBoundingClientRect();if(!r.width||!r.height)return;W=r.width;H=r.height;dpr=Math.min(2,devicePixelRatio||1);
 if(firstResize){resetCam();firstResize=false}else clamp();
 map.width=Math.round(W*dpr);map.height=Math.round(H*dpr);drawSoon()}
function drawSoon(){if(!raf&&current==="map")raf=requestAnimationFrame(()=>{raf=0;draw()})}
function visible(x,y,w,h){let a=screenToWorld(0,0),b=screenToWorld(W,H);return x+w/2>a.x&&x-w/2<b.x&&y+h/2>a.y&&y-h/2<b.y}
function sprite(kind,x,y,w,h){if(!visible(x,y,w,h))return;let image=textures[kind];if(image?.complete&&image.naturalWidth)ctx.drawImage(image,x-w/2,y-h/2,w,h)}
function ellipse(x,y,xr,yr,color){ctx.fillStyle=color;ctx.beginPath();ctx.ellipse(x,y,xr,yr,0,0,Math.PI*2);ctx.fill()}
function pill(text,x,y,active,landmark=false){
 const z=cam.z;ctx.font=(active||landmark?"700 ":"600 ")+Math.max(13,13/z)+"px system-ui";
 const w=ctx.measureText(text).width+18/z,h=25/z;
 ctx.fillStyle=active?"#ead4a5":"#1d3028e6";
 ctx.strokeStyle=active?"#fff0c5":landmark?"#b49e65":"#5c6b4e";ctx.lineWidth=1/z;
 ctx.beginPath();ctx.roundRect(x-w/2,y-h/2,w,h,5/z);ctx.fill();ctx.stroke();
 ctx.fillStyle=active?"#3a2718":landmark?"#efdbad":"#f6f2e3";ctx.textAlign="center";ctx.textBaseline="middle";ctx.fillText(text,x,y);
}
// Natural dirt trails are curves, not a paved grid. The terrain is cached at 75% world
// resolution, approximately 11 MB of RGBA rather than a large flattened art image.
function ready(name){const i=textures[name];return i?.complete&&i.naturalWidth>0}
function mapPattern(g,kind,size,fallback){if(!ready(kind))return fallback;const tile=document.createElement("canvas");tile.width=tile.height=size;tile.getContext("2d").drawImage(textures[kind],0,0,size,size);return g.createPattern(tile,"repeat")||fallback}
const trails=[
 {width:57,points:[[0,1015],[310,1050],[600,1070],[885,1020],[1110,1040],[1300,1010],[1450,944],[1570,920],[1710,955],[1835,1020],[2120,1035],[2410,940],[2650,970]]},
 {width:38,points:[[360,1050],[425,840],[400,666],[650,680],[620,397],[765,0]]},
 {width:31,points:[[620,397],[860,365],[1120,390],[1350,365],[1565,360],[1830,400],[2040,410],[2380,390],[2650,400]]},
 {width:42,points:[[1300,1010],[1340,710],[1225,640],[1180,400],[1280,0]]},
 {width:40,points:[[1840,1025],[1890,805],[1970,625],[2050,410],[2060,0]]},
 {width:37,points:[[1110,1040],[1140,1270],[1230,1450],[1345,1540],[1325,1850]]},
 {width:36,points:[[1870,1030],[1910,1310],[2090,1440],[2200,1570],[2260,1850]]},
 {width:29,points:[[530,1070],[650,1300],[585,1455],[600,1680],[640,1850]]}
];
function curve(g,points){g.beginPath();g.moveTo(points[0][0],points[0][1]);
 for(let i=1;i<points.length-1;i++){let a=points[i],b=points[i+1];g.quadraticCurveTo(a[0],a[1],(a[0]+b[0])/2,(a[1]+b[1])/2)}
 const end=points.at(-1);g.lineTo(end[0],end[1])}
function getGround(){
 if(groundCanvas)return groundCanvas;
 const c=document.createElement("canvas"),scale=.75;c.width=Math.ceil(WW*scale);c.height=Math.ceil(HH*scale);
 const g=c.getContext("2d",{alpha:false});g.scale(scale,scale);
 g.fillStyle=mapPattern(g,"grass",590,"#71893f");g.fillRect(0,0,WW,HH);
 const shade=g.createLinearGradient(0,0,WW,HH);shade.addColorStop(0,"#d5c6a524");shade.addColorStop(.54,"#214a1e00");shade.addColorStop(1,"#1b3b2940");g.fillStyle=shade;g.fillRect(0,0,WW,HH);
 // Broad irregular meadow clearings, patches of sunshine in the grass.
 for(const [x,y,r] of [[410,480,360],[1270,850,520],[2180,630,410],[750,1380,460],[2030,1510,390]]){
  const light=g.createRadialGradient(x,y,0,x,y,r);light.addColorStop(0,"#e0b66d22");light.addColorStop(1,"#d8bb6d00");g.fillStyle=light;g.fillRect(x-r,y-r,r*2,r*2)
 }
 g.lineCap="round";g.lineJoin="round";
 const dirt=mapPattern(g,"dirt",245,"#bda36a");
 // Narrow, slightly worn edges, then textured trail core.
 for(const t of trails){curve(g,t.points);g.strokeStyle="#98824d60";g.lineWidth=t.width+16;g.stroke();g.strokeStyle="#b3a06a9b";g.lineWidth=t.width+7;g.stroke();g.strokeStyle=dirt;g.lineWidth=t.width;g.stroke()}
 // Each parcel already includes its own realistic approach and gate in the separate sprite.
 // The tower stands within a subtle circular grassy clearing, not a full paved plaza.
 const glow=g.createRadialGradient(1315,880,45,1315,880,245);glow.addColorStop(0,"#f6e6ae30");glow.addColorStop(1,"#f6e6ae00");g.fillStyle=glow;g.fillRect(1070,635,490,490);
 groundCanvas=c;return c
}
function draw(){
 ctx.setTransform(dpr,0,0,dpr,0,0);ctx.fillStyle="#506c3d";ctx.fillRect(0,0,W,H);
 ctx.save();ctx.translate(W/2,H/2);ctx.scale(cam.z,cam.z);ctx.translate(-cam.x,-cam.y);
 ctx.drawImage(getGround(),0,0,WW,HH);
 for(const h of objects){
  if(!visible(h.x,h.y,h.w+20,h.h+20))continue;
  if(h.kind!=="house"){
   sprite(h.kind,h.x,h.y,h.w,h.h);continue
  }
  if(h.id===selected){
   ellipse(h.x,h.y+67,119,30,"#ffe5a923");ctx.strokeStyle="#e9d5a1";ctx.lineWidth=2.6/cam.z;ctx.beginPath();ctx.ellipse(h.x,h.y+67,119,30,0,0,Math.PI*2);ctx.stroke();
  }
  // Faint ambient shadow is separate from the realistic rendered garden base.
  ellipse(h.x+10,h.y+69,105,24,"#263c2542");sprite("house",h.x,h.y,HOUSE_SIZE,HOUSE_HEIGHT);
  if(h.id===0){
   if(state.owned.includes("flowers"))sprite("flowers",h.x-69,h.y+63,46,46);
   if(state.owned.includes("bench"))sprite("bench",h.x+62,h.y+61,56,56);
   if(state.owned.includes("lamp"))sprite("lamp",h.x+80,h.y+36,51,68)
  }
 }
 for(const h of houses)if(visible(h.x,h.y+107,210,44)&&(cam.z>.56||h.id===selected||h.id===0))pill(h.name,h.x,h.y+107,h.id===selected);
 for(const h of landmarks)if(h.label&&visible(h.x,h.y+h.h/2,190,48)&&cam.z>.46)pill(h.label,h.x,h.y+h.h*.48,false,true);
 ctx.restore()
}
function focus(id){selected=id;let h=houses[id];cam.x=h.x;cam.y=h.y+28;cam.z=Math.max(.90,cam.z);clamp();updateSelect();drawSoon()}
function zoom(scale,x=W/2,y=H/2){let p=screenToWorld(x,y);cam.z=Math.max(minZoom(),Math.min(1.85,cam.z*scale));cam.x=p.x-(x-W/2)/cam.z;cam.y=p.y-(y-H/2)/cam.z;clamp();drawSoon()}
$("plus").onclick=()=>zoom(1.22);$("minus").onclick=()=>zoom(1/1.22);$("center").onclick=()=>{resetCam();drawSoon()};$("home").onclick=()=>focus(0);
function find(){let q=$("search").value.trim().toLocaleLowerCase("tr");if(!q){toast("Ev numarasını veya adını yaz.");return}
 let i=houses.findIndex(h=>h.name.toLocaleLowerCase("tr")===q||String(h.id)===q||String(h.id).padStart(2,"0")===q);
 if(i<0){toast("Bu örnek ev bulunamadı.");return}focus(i);$("search").blur()}
$("find").onclick=find;$("search").addEventListener("keydown",e=>{if(e.key==="Enter")find()});
const pointers=new Map();let tapStart=null,gesture=false;
const local=e=>({x:e.clientX-map.getBoundingClientRect().left,y:e.clientY-map.getBoundingClientRect().top});
map.addEventListener("pointerdown",e=>{map.setPointerCapture(e.pointerId);let p=local(e);pointers.set(e.pointerId,p);if(pointers.size===1){tapStart=p;gesture=false}else gesture=true});
map.addEventListener("pointermove",e=>{if(!pointers.has(e.pointerId))return;let old=pointers.get(e.pointerId),p=local(e);
 if(pointers.size===1){if(Math.hypot(p.x-tapStart.x,p.y-tapStart.y)>7)gesture=true;if(gesture){cam.x-=(p.x-old.x)/cam.z;cam.y-=(p.y-old.y)/cam.z;clamp();drawSoon()}}
 else if(pointers.size===2){let other=[...pointers.entries()].find(([id])=>id!==e.pointerId)[1];let a=Math.hypot(old.x-other.x,old.y-other.y),b=Math.hypot(p.x-other.x,p.y-other.y);if(a>8)zoom(b/a,(p.x+other.x)/2,(p.y+other.y)/2)}
 pointers.set(e.pointerId,p)});
function endPointer(e){if(!pointers.has(e.pointerId))return;const p=local(e);pointers.delete(e.pointerId);
 if(!gesture&&pointers.size===0&&e.type==="pointerup"){let w=screenToWorld(p.x,p.y);let hit=[...houses].sort((a,b)=>b.y-a.y).find(h=>Math.abs(w.x-h.x)<HALF_HOUSE&&Math.abs(w.y-h.y)<HOUSE_HEIGHT/2+15);if(hit){selected=hit.id;updateSelect();drawSoon()}}
 if(!pointers.size)tapStart=null;
}
map.addEventListener("pointerup",endPointer);map.addEventListener("pointercancel",endPointer);map.addEventListener("wheel",e=>{e.preventDefault();let p=local(e);zoom(Math.exp(-e.deltaY*.0015),p.x,p.y)},{passive:false});
map.addEventListener("keydown",e=>{if(e.key==="+")zoom(1.2);else if(e.key==="-")zoom(1/1.2);else{const v={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]}[e.key];if(!v)return;cam.x+=v[0]*75/cam.z;cam.y+=v[1]*75/cam.z;clamp();drawSoon()}e.preventDefault()});
new ResizeObserver(resize).observe(map);
document.querySelectorAll("[data-img]").forEach(el=>el.src=paths[el.dataset.img]);
for(let kind of assetNames){let img=new Image();img.onload=()=>{if(kind==="grass"||kind==="dirt")groundCanvas=null;drawSoon()};img.src=paths[kind];textures[kind]=img}
wallet();updateSelect();resize();

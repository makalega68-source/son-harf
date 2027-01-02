"use strict";
const $=id=>document.getElementById(id);
const assetNames=["house","tree","fountain","bench","lamp","flowers","logo","room","garden","grass","stone","trophy"];
const paths=Object.fromEntries(assetNames.map(n=>[n,"assets/"+n+".webp?v=premium2"]));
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
const WW=1540,HH=1120;
const houses=[];
const cells=[];
for(let row=0;row<5;row++)for(let col=0;col<7;col++){if(row===2&&col>=1&&col<=5)continue;cells.push({x:151+col*207,y:156+row*200})}
const homeCell=cells.splice(10,1)[0];[homeCell,...cells].forEach((cell,i)=>houses.push({...cell,name:i===0?"Evim":"Örnek ev "+String(i).padStart(2,"0"),id:i}));
const scenery=[];
for(let i=0;i<6;i++){scenery.push({kind:"tree",x:70+i*260,y:49,w:112,h:112},{kind:"tree",x:50+i*275,y:1073,w:118,h:118})}
for(let x of [160,430,1110,1380]){scenery.push({kind:"tree",x,y:527,w:148,h:148},{kind:"lamp",x:x+54,y:638,w:67,h:88})}
scenery.push(
 {kind:"fountain",x:770,y:550,w:254,h:254},
 {kind:"bench",x:526,y:594,w:120,h:120},{kind:"bench",x:1014,y:594,w:120,h:120},
 {kind:"garden",x:632,y:648,w:115,h:115},{kind:"garden",x:908,y:648,w:115,h:115},
 {kind:"garden",x:550,y:474,w:104,h:104},{kind:"garden",x:990,y:474,w:104,h:104},
 {kind:"lamp",x:602,y:519,w:73,h:94},{kind:"lamp",x:938,y:519,w:73,h:94},
 {kind:"tree",x:80,y:756,w:85,h:85},{kind:"tree",x:1460,y:751,w:88,h:88}
);
let cam={x:770,y:535,z:.67},W=0,H=0,dpr=1,raf=0,groundCanvas=null;
function screenToWorld(x,y){return{x:cam.x+(x-W/2)/cam.z,y:cam.y+(y-H/2)/cam.z}}
function clamp(){cam.z=Math.max(.35,Math.min(1.85,cam.z));cam.x=Math.max(0,Math.min(WW,cam.x));cam.y=Math.max(0,Math.min(HH,cam.y))}
function resize(){const r=map.getBoundingClientRect();if(!r.width||!r.height)return;W=r.width;H=r.height;dpr=Math.min(2,devicePixelRatio||1);map.width=Math.round(W*dpr);map.height=Math.round(H*dpr);drawSoon()}
function drawSoon(){if(!raf&&current==="map")raf=requestAnimationFrame(()=>{raf=0;draw()})}
function visible(x,y,w,h){let a=screenToWorld(0,0),b=screenToWorld(W,H);return x+w/2>a.x&&x-w/2<b.x&&y+h/2>a.y&&y-h/2<b.y}
function sprite(kind,x,y,w,h){if(!visible(x,y,w,h))return;let image=textures[kind];if(image?.complete&&image.naturalWidth)ctx.drawImage(image,x-w/2,y-h/2,w,h)}
function ellipse(x,y,xr,yr,color){ctx.fillStyle=color;ctx.beginPath();ctx.ellipse(x,y,xr,yr,0,0,Math.PI*2);ctx.fill()}
function pill(text,x,y,active){ctx.font="bold "+Math.max(14,14/cam.z)+"px system-ui";let w=ctx.measureText(text).width+18/cam.z,h=29/cam.z;
 ctx.fillStyle=active?"#f7d28c":"#122f2bdc";ctx.beginPath();ctx.roundRect(x-w/2,y-h/2,w,h,8/cam.z);ctx.fill();ctx.fillStyle=active?"#3a250c":"#fff0d5";ctx.textAlign="center";ctx.textBaseline="middle";ctx.fillText(text,x,y)}
// Static surface is composed once from reusable textures; motion only redraws the visible scene.
function ready(name){const i=textures[name];return i?.complete&&i.naturalWidth>0}
function mapPattern(g,kind,size,fallback){if(!ready(kind))return fallback;const tile=document.createElement("canvas");tile.width=tile.height=size;tile.getContext("2d").drawImage(textures[kind],0,0,size,size);return g.createPattern(tile,"repeat")||fallback}
function getGround(){
 if(groundCanvas)return groundCanvas;
 const canvas=document.createElement("canvas");canvas.width=WW;canvas.height=HH;const g=canvas.getContext("2d",{alpha:false});
 g.fillStyle=mapPattern(g,"grass",330,"#749149");g.fillRect(0,0,WW,HH);
 const shade=g.createLinearGradient(40,0,WW,HH);shade.addColorStop(0,"#d1c78318");shade.addColorStop(.6,"#12381410");shade.addColorStop(1,"#143b2a42");g.fillStyle=shade;g.fillRect(0,0,WW,HH);
 // Roads are between the plots, not through them; the book fountain has a dedicated paved square.
 const paths=[{x:44,y:442,w:WW-88,h:228,r:36},
  ...[254,854,1054].map(y=>({x:44,y:y-14,w:WW-88,h:38,r:13})),
  ...[244,451,658,865,1072,1279].map(x=>({x:x-15,y:35,w:34,h:HH-70,r:12}))];
 g.fillStyle="#39572c";for(const p of paths){g.beginPath();g.roundRect(p.x-5,p.y-4,p.w+10,p.h+8,p.r+3);g.fill()}
 g.fillStyle="#a78e65";for(const p of paths){g.beginPath();g.roundRect(p.x-2,p.y-2,p.w+4,p.h+4,p.r);g.fill()}
 g.fillStyle=mapPattern(g,"stone",168,"#cbb492");
 for(const p of paths){g.beginPath();g.roundRect(p.x,p.y,p.w,p.h,p.r);g.fill()}
 // Plaza rim and inset, with a soft cast shadow.
 g.fillStyle="#334f3058";g.beginPath();g.ellipse(776,567,213,135,0,0,Math.PI*2);g.fill();
 g.fillStyle="#a28d66";g.beginPath();g.ellipse(770,554,211,128,0,0,Math.PI*2);g.fill();
 g.fillStyle=mapPattern(g,"stone",205,"#d0b98b");g.beginPath();g.ellipse(770,554,203,121,0,0,Math.PI*2);g.fill();
 g.strokeStyle="#f2d6a8b0";g.lineWidth=3;g.beginPath();g.ellipse(770,554,198,116,0,0,Math.PI*2);g.stroke();
 groundCanvas=canvas;return canvas
}
function draw(){
 ctx.setTransform(dpr,0,0,dpr,0,0);ctx.fillStyle="#365d3a";ctx.fillRect(0,0,W,H);
 ctx.save();ctx.translate(W/2,H/2);ctx.scale(cam.z,cam.z);ctx.translate(-cam.x,-cam.y);
 ctx.drawImage(getGround(),0,0);
 let objects=[...scenery.map(s=>({...s,sort:s.y+s.h*.35})),...houses.map(h=>({...h,kind:"house",w:184,h:184,sort:h.y+78}))].sort((a,b)=>a.sort-b.sort);
 for(let h of objects){
  if(h.kind!=="house"){ellipse(h.x+7,h.y+h.h*.31,h.w*.30,h.h*.10,"#17331e40");sprite(h.kind,h.x,h.y,h.w,h.h);continue}
  if(!visible(h.x,h.y,208,225))continue;
  // Subtle soft base shadow, and an explicit focus ring; the actual garden comes from the artwork.
  ellipse(h.x+6,h.y+70,79,20,"#233c284d");
  if(h.id===selected){ellipse(h.x,h.y+69,93,27,"#ffdb8f44");ctx.strokeStyle="#f8d582";ctx.lineWidth=3.2/cam.z;ctx.beginPath();ctx.ellipse(h.x,h.y+69,93,27,0,0,Math.PI*2);ctx.stroke()}
  sprite("house",h.x,h.y-6,184,184);
  if(h.id===0){
   if(state.owned.includes("flowers"))sprite("flowers",h.x-70,h.y+56,52,52);
   if(state.owned.includes("bench"))sprite("bench",h.x+66,h.y+56,60,60);
   if(state.owned.includes("lamp"))sprite("lamp",h.x+76,h.y+29,51,76)
  }
 }
 for(let h of houses){if(visible(h.x,h.y+90,184,50)&&(cam.z>.55||h.id===selected||h.id===0))pill(h.name,h.x,h.y+94,h.id===selected)}
 if(visible(770,692,200,60))pill("Kitap meydanı",770,690,false);
 ctx.restore()
}
function focus(id){selected=id;let h=houses[id];cam.x=h.x;cam.y=h.y+15;cam.z=Math.max(.86,cam.z);clamp();updateSelect();drawSoon()}
function zoom(scale,x=W/2,y=H/2){let p=screenToWorld(x,y);cam.z=Math.max(.35,Math.min(1.85,cam.z*scale));cam.x=p.x-(x-W/2)/cam.z;cam.y=p.y-(y-H/2)/cam.z;clamp();drawSoon()}
$("plus").onclick=()=>zoom(1.22);$("minus").onclick=()=>zoom(1/1.22);$("center").onclick=()=>{cam={x:770,y:535,z:.67};drawSoon()};$("home").onclick=()=>focus(0);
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
 if(!gesture&&pointers.size===0&&e.type==="pointerup"){let w=screenToWorld(p.x,p.y);let hit=[...houses].sort((a,b)=>b.y-a.y).find(h=>Math.abs(w.x-h.x)<82&&Math.abs(w.y-h.y)<96);if(hit){selected=hit.id;updateSelect();drawSoon()}}
 if(!pointers.size)tapStart=null;
}
map.addEventListener("pointerup",endPointer);map.addEventListener("pointercancel",endPointer);map.addEventListener("wheel",e=>{e.preventDefault();let p=local(e);zoom(Math.exp(-e.deltaY*.0015),p.x,p.y)},{passive:false});
map.addEventListener("keydown",e=>{if(e.key==="+")zoom(1.2);else if(e.key==="-")zoom(1/1.2);else{const v={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]}[e.key];if(!v)return;cam.x+=v[0]*75/cam.z;cam.y+=v[1]*75/cam.z;clamp();drawSoon()}e.preventDefault()});
new ResizeObserver(resize).observe(map);
document.querySelectorAll("[data-img]").forEach(el=>el.src=paths[el.dataset.img]);
for(let kind of assetNames){let img=new Image();img.onload=()=>{if(kind==="grass"||kind==="stone")groundCanvas=null;drawSoon()};img.src=paths[kind];textures[kind]=img}
wallet();updateSelect();resize();

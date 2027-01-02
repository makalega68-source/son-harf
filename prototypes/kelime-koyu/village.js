"use strict";
const $=id=>document.getElementById(id);
const assetNames=["house","tree","fountain","bench","lamp","flowers","logo"];
const paths=Object.fromEntries(assetNames.map(n=>[n,"assets/"+n+".webp"]));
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
function updateSelect(){let h=houses[selected];$("house-title").textContent=h.name;$("house-info").textContent=selected===0?"Mühürlerinle süsle, arkadaşlarına ileride göster.":"Örnek ev · Bu prototipte gerçek kullanıcı yok.";$("visit").textContent=selected===0?"Evime gir":"Örnek evi ziyaret et"}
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
 $("room-copy").textContent=visited===0?"Sabit yerleşim · Ustalıkla kazandığın mühürlerle dekorunu seç.":"Misafir ön izlemesi · Bu örnek ev düzenlenemez.";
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
for(let i=0;i<6;i++){scenery.push({kind:"tree",x:70+i*260,y:55,w:88,h:120},{kind:"tree",x:50+i*275,y:1070,w:95,h:120})}
for(let x of [160,440,1110,1380]){scenery.push({kind:"tree",x,y:545,w:130,h:140},{kind:"lamp",x:x+50,y:660,w:70,h:100})}
scenery.push({kind:"fountain",x:770,y:560,w:238,h:238},{kind:"bench",x:510,y:610,w:115,h:115},{kind:"bench",x:1020,y:610,w:115,h:115});
let cam={x:770,y:535,z:.72},W=0,H=0,dpr=1,raf=0;
function screenToWorld(x,y){return{x:cam.x+(x-W/2)/cam.z,y:cam.y+(y-H/2)/cam.z}}
function clamp(){cam.z=Math.max(.35,Math.min(1.85,cam.z));cam.x=Math.max(0,Math.min(WW,cam.x));cam.y=Math.max(0,Math.min(HH,cam.y))}
function resize(){const r=map.getBoundingClientRect();if(!r.width||!r.height)return;W=r.width;H=r.height;dpr=Math.min(2,devicePixelRatio||1);map.width=Math.round(W*dpr);map.height=Math.round(H*dpr);drawSoon()}
function drawSoon(){if(!raf&&current==="map")raf=requestAnimationFrame(()=>{raf=0;draw()})}
function visible(x,y,w,h){let a=screenToWorld(0,0),b=screenToWorld(W,H);return x+w/2>a.x&&x-w/2<b.x&&y+h/2>a.y&&y-h/2<b.y}
function sprite(kind,x,y,w,h){if(!visible(x,y,w,h))return;let image=textures[kind];if(image?.complete&&image.naturalWidth)ctx.drawImage(image,x-w/2,y-h/2,w,h)}
function ellipse(x,y,xr,yr,color){ctx.fillStyle=color;ctx.beginPath();ctx.ellipse(x,y,xr,yr,0,0,Math.PI*2);ctx.fill()}
function pill(text,x,y,active){ctx.font="bold "+Math.max(14,14/cam.z)+"px system-ui";let w=ctx.measureText(text).width+18/cam.z,h=29/cam.z;
 ctx.fillStyle=active?"#f7d28c":"#122f2bdc";ctx.beginPath();ctx.roundRect(x-w/2,y-h/2,w,h,8/cam.z);ctx.fill();ctx.fillStyle=active?"#3a250c":"#fff0d5";ctx.textAlign="center";ctx.textBaseline="middle";ctx.fillText(text,x,y)}
function draw(){
 ctx.setTransform(dpr,0,0,dpr,0,0);ctx.fillStyle="#426541";ctx.fillRect(0,0,W,H);ctx.translate(W/2,H/2);ctx.scale(cam.z,cam.z);ctx.translate(-cam.x,-cam.y);
 let g=ctx.createLinearGradient(0,0,WW,HH);g.addColorStop(0,"#88a75b");g.addColorStop(.55,"#64884f");g.addColorStop(1,"#3f6941");ctx.fillStyle=g;ctx.fillRect(0,0,WW,HH);
 // Ground and paths are independent reusable primitives, not a flattened village image.
 ctx.fillStyle="#b6a67f";
 ctx.fillRect(60,440,WW-120,230);ctx.fillRect(710,0,120,HH);
 for(let row of [254,454,654,854,1054])ctx.fillRect(45,row-11,WW-90,31);
 for(let col of [244,451,658,865,1072,1279])ctx.fillRect(col-11,42,26,HH-84);
 ctx.strokeStyle="#81785b";ctx.lineWidth=1.5;
 for(let y=450;y<670;y+=25){ctx.beginPath();ctx.moveTo(60,y);ctx.lineTo(WW-60,y);ctx.stroke();for(let x=70+(y%50);x<WW-60;x+=42){ctx.beginPath();ctx.moveTo(x,y);ctx.lineTo(x,y+25);ctx.stroke()}}
 ellipse(770,556,210,126,"#d1bb8f");ellipse(770,556,182,112,"#bda780");
 let objects=[...scenery.map(s=>({...s,sort:s.y+s.h*.35})),...houses.map(h=>({...h,kind:"house",w:168,h:168,sort:h.y+70}))].sort((a,b)=>a.sort-b.sort);
 for(let h of objects){
 if(h.kind!=="house"){ellipse(h.x+9,h.y+h.h*.29,h.w*.32,h.h*.12,"#253b2a44");sprite(h.kind,h.x,h.y,h.w,h.h);continue}
 if(!visible(h.x,h.y,200,210))continue;
 ellipse(h.x,h.y+37,92,44,h.id===selected?"#ead2a1":"#a4a875");ellipse(h.x+9,h.y+54,70,23,"#1e342b4d");
 if(h.id===selected){ctx.strokeStyle="#ffde8b";ctx.lineWidth=4/cam.z;ctx.beginPath();ctx.ellipse(h.x,h.y+37,92,44,0,0,Math.PI*2);ctx.stroke()}
 sprite("house",h.x,h.y,168,168);
 if(h.id===0){if(state.owned.includes("flowers"))sprite("flowers",h.x-61,h.y+50,45,45);if(state.owned.includes("bench"))sprite("bench",h.x+63,h.y+52,57,57);if(state.owned.includes("lamp"))sprite("lamp",h.x+70,h.y+21,45,78)}
 }
 for(let h of houses){if(visible(h.x,h.y+77,172,50)&&(cam.z>.57||h.id===selected||h.id===0))pill(h.name,h.x,h.y+85,h.id===selected)}
 if(visible(770,680,200,60))pill("Kitap meydanı",770,682,false);
}
function focus(id){selected=id;let h=houses[id];cam.x=h.x;cam.y=h.y+15;cam.z=Math.max(.86,cam.z);clamp();updateSelect();drawSoon()}
function zoom(scale,x=W/2,y=H/2){let p=screenToWorld(x,y);cam.z=Math.max(.35,Math.min(1.85,cam.z*scale));cam.x=p.x-(x-W/2)/cam.z;cam.y=p.y-(y-H/2)/cam.z;clamp();drawSoon()}
$("plus").onclick=()=>zoom(1.22);$("minus").onclick=()=>zoom(1/1.22);$("center").onclick=()=>{cam={x:770,y:535,z:.72};drawSoon()};$("home").onclick=()=>focus(0);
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
for(let kind of assetNames){let img=new Image();img.onload=drawSoon;img.src=paths[kind];textures[kind]=img}
wallet();updateSelect();resize();

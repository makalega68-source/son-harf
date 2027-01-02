(function(root,factory){const api=factory();if(typeof module==="object"&&module.exports)module.exports=api;else root.KT=api})(typeof globalThis!=="undefined"?globalThis:this,function(){
"use strict";
const CATALOG=[
 {id:"flowers",tr:"Çiçeklik",en:"Flower planter",cost:2,type:"free"},
 {id:"bench",tr:"Meşe bank",en:"Oak bench",cost:4,type:"free"},
 {id:"lamp",tr:"Pirinç fener",en:"Brass lantern",cost:6,type:"free"},
 {id:"desk",tr:"Usta masası",en:"Master's desk",cost:8,type:"free"},
 {id:"rug",tr:"Dokuma halı",en:"Woven rug",cost:3,type:"free"},
 {id:"shelf",tr:"Ahşap kitaplık",en:"Wooden bookcase",cost:5,type:"free"},
 {id:"chair",tr:"Klasik koltuk",en:"Classic armchair",cost:4,type:"free"},
 {id:"side-table",tr:"Yan sehpa",en:"Side table",cost:3,type:"free"},
 {id:"gold-manor",tr:"Altın Yaprak Sarayı",en:"Goldenleaf Palace",type:"house",price:199},
 {id:"moon-manor",tr:"Aytaşı Konağı",en:"Moonstone Manor",type:"house",price:249},
 {id:"jade-manor",tr:"Zümrüt İhtişamı",en:"Emerald Splendor",type:"house",price:299},
 {id:"royal-shelf",tr:"Kraliyet Kitaplığı",en:"Royal Library",type:"decor",price:79},
 {id:"moon-lamp",tr:"Ay Kristali",en:"Moon Crystal",type:"decor",price:69},
 {id:"royal-chair",tr:"Zümrüt Taht",en:"Emerald Throne",type:"decor",price:89}
];
const DECKS={
 tr:[{letters:"KALEM",words:["ELMA","KALE","KALEM","KEL","MAL","LAKE","EMLAK","KAL","ALEM","ELA","AMEL","KELAM"]},{letters:"KİTAP",words:["KİTAP","KAT","PAT","TAK","PİK","KİT","AKİT","KAP","TİP","AİT","ATİK","PAK","PATİ","PATİK","TAKİP"]}],
 en:[{letters:"STONE",words:["STONE","NOTES","TONES","NOTE","TONE","ONE","TEN","NET","SET","SON","TOE","TENS","NEST","NOSE"]},{letters:"HEART",words:["HEART","EARTH","HATE","HEAT","HARE","HEAR","TEAR","RATE","EAT","TEA","ATE","ART","EAR","ARE","HAT","RAT"]}]
};
const CHAIN={
 tr:[{seed:"KALE",answer:["ELMA","EMEK","EKMEK","EV","EL","ET"],hint:"Yeşil veya kırmızı bir meyve"},{seed:"KİTAP",answer:["PARK","PARA","PENCERE","PUSULA","PATİK"],hint:"Ağaçlı bir dinlenme alanı"},{seed:"KÖPRÜ",answer:["ÜZÜM","ÜLKE","ÜMİT","ÜÇ"],hint:"Salkım halinde yetişen meyve"}],
 en:[{seed:"CASTLE",answer:["EARTH","EAGLE","ELM","EAST","ECHO"],hint:"Our planet"},{seed:"RIVER",answer:["RAIN","ROSE","ROAD","ROCK","RING"],hint:"Water falling from clouds"},{seed:"BOOK",answer:["KING","KEY","KITE","KIND"],hint:"A royal ruler"}]
};
const QUESTS={
 tr:[{pattern:"K _ L E",answer:"KALE",options:["İ","A","O"],missing:"A",hint:"Taş surlarla korunan yapı"},{pattern:"K İ _ A P",answer:"KİTAP",options:["P","T","L"],missing:"T",hint:"Sayfalardan oluşan eser"},{pattern:"Y I L D _ Z",answer:"YILDIZ",options:["Ü","İ","I"],missing:"I",hint:"Gece gökyüzünde parlayan cisim"}],
 en:[{pattern:"C A _ T L E",answer:"CASTLE",options:["R","S","P"],missing:"S",hint:"Fortified stone residence"},{pattern:"F O _ E S T",answer:"FOREST",options:["R","N","T"],missing:"R",hint:"Land covered with trees"},{pattern:"S T A _",answer:"STAR",options:["L","R","E"],missing:"R",hint:"Light in the night sky"}]
};
const key=(lang,mode,index,word="")=>[lang,mode,index,word].join(":");
const valid=new Set();for(const lang of ["tr","en"]){DECKS[lang].forEach((d,i)=>d.words.forEach(w=>valid.add(key(lang,"work",i,w))));CHAIN[lang].forEach((d,i)=>valid.add(key(lang,"chain",i)));QUESTS[lang].forEach((d,i)=>valid.add(key(lang,"quest",i)))}
const blank=()=>({version:2,lang:"tr",earned:[],owned:[],deck:{tr:0,en:0},clubXP:0,housePreview:null,decorPreview:[],placed:[],positions:{},homeUpgrade:false,homePaid:false});
const xp=s=>s.earned.length*5;
const seals=s=>s.earned.length-CATALOG.filter(i=>i.type==="free"&&s.owned.includes(i.id)).reduce((sum,i)=>sum+i.cost,0)-(s.homePaid?8:0);
function normalize(raw){
 let s=blank();if(!raw||typeof raw!=="object")return s;
 if(raw.version===1){DECKS.tr.forEach((d,i)=>d.words.forEach(w=>{if(Array.isArray(raw.found?.[i])&&raw.found[i].includes(w))s.earned.push(key("tr","work",i,w))}));s.deck.tr=raw.deck===1?1:0;}
 else if(raw.version===2){s.lang=raw.lang==="en"?"en":"tr";s.earned=[...new Set((Array.isArray(raw.earned)?raw.earned:[]).filter(x=>valid.has(x)))];for(const l of ["tr","en"])s.deck[l]=raw.deck?.[l]===1?1:0;}
 else return s;
 // Preserve verified awards and only affordable owned free items.
 for(const i of CATALOG.filter(i=>i.type==="free"))if(Array.isArray(raw.owned)&&raw.owned.includes(i.id)&&seals(s)>=i.cost)s.owned.push(i.id);
 s.clubXP=raw.version===2&&Number.isSafeInteger(raw.clubXP)?Math.min(xp(s),Math.max(0,raw.clubXP)):0;
 s.housePreview=CATALOG.some(i=>i.type==="house"&&i.id===raw.housePreview)?raw.housePreview:null;
 s.decorPreview=CATALOG.filter(i=>i.type==="decor"&&Array.isArray(raw.decorPreview)&&raw.decorPreview.includes(i.id)).map(i=>i.id);
 // Earlier players who already reached the free automatic upgrade keep it.
 if(raw.homeUpgrade===undefined&&xp(s)>=20)s.homeUpgrade=true;
 if(raw.homeUpgrade===true&&!raw.homePaid&&xp(s)>=20)s.homeUpgrade=true;
 if(raw.homePaid===true&&seals(s)>=8){s.homePaid=true;s.homeUpgrade=true}
 s.placed=Array.isArray(raw.placed)?s.owned.filter(i=>raw.placed.includes(i)):[...s.owned];
 for(const i of CATALOG.filter(i=>i.type!=="house")){const v=raw.positions?.[i.id];if(v&&Number.isFinite(v.x)&&Number.isFinite(v.y))s.positions[i.id]={x:Math.max(.12,Math.min(.88,v.x)),y:Math.max(.56,Math.min(.94,v.y))}}
 return s;
}
const spendableXP=s=>seals(s)*5;
function buyHome(s){if(s.homeUpgrade||spendableXP(s)<40)return false;s.homeUpgrade=true;s.homePaid=true;return true}
function place(s,id){if(!s.owned.includes(id))return false;s.placed=s.placed.includes(id)?s.placed.filter(i=>i!==id):[...s.placed,id];return true}
function move(s,id,x,y){if(!s.placed.includes(id)&&!s.decorPreview.includes(id))return false;if(!Number.isFinite(x)||!Number.isFinite(y))return false;s.positions[id]={x:Math.max(.12,Math.min(.88,x)),y:Math.max(.56,Math.min(.94,y))};return true}
function award(s,k){if(!valid.has(k)||s.earned.includes(k))return false;s.earned.push(k);return true}
function buy(s,id){const i=CATALOG.find(i=>i.id===id&&i.type==="free");if(!i||s.owned.includes(id)||seals(s)<i.cost)return false;s.owned.push(id);s.placed.push(id);return true}
function preview(s,id){let i=CATALOG.find(i=>i.id===id);if(!i)return false;if(i.type==="house"){s.housePreview=s.housePreview===id?null:id;return true}if(i.type==="decor"){s.decorPreview=s.decorPreview.includes(id)?s.decorPreview.filter(x=>x!==id):[...s.decorPreview,id];return true}return false}
function donate(s,amount){if(!Number.isSafeInteger(amount)||amount<=0||amount>xp(s)-s.clubXP)return false;s.clubXP+=amount;return true}
const tier=s=>s.clubXP>=35?3:s.clubXP>=10?2:1;
const house=s=>s.housePreview||(s.homeUpgrade?"house-upgrade":"house");
const found=(s,l,i)=>DECKS[l][i].words.filter(w=>s.earned.includes(key(l,"work",i,w)));
function word(s,l,i,w){if(!DECKS[l]?.[i]?.words.includes(w))return "invalid";return award(s,key(l,"work",i,w))?"earned":"repeat"}
function chain(s,l,i,w){if(!CHAIN[l]?.[i]?.answer.includes(w))return "invalid";return award(s,key(l,"chain",i))?"earned":"repeat"}
function quest(s,l,i,w){if(QUESTS[l]?.[i]?.missing!==w)return "invalid";return award(s,key(l,"quest",i))?"earned":"repeat"}
return {CATALOG,DECKS,CHAIN,QUESTS,key,blank,normalize,xp,seals,spendableXP,award,buy,buyHome,place,move,preview,donate,tier,house,found,word,chain,quest};
});

extends Node2D
const LAND = preload("res://terrain.webp")
const KEEP = preload("res://keep.webp")
const B = Color("45d9ff")
const R = Color("ff6b54")
const G = Color("ffd174")
const INK = Color("091827")
const W = Color("fff5de")
const U = ["Piyade","Kalkanlı","Okçu","Süvari","Mancınık"]
const SPEED = [66,45,52,102,35]
const REACH = [34,34,137,45,174]
const HP = [49,100,38,75,64]
const HIT = [14,11,19,26,34]
const NAME = ["Rakip","Köprü","Sen"]
const P = [Vector2(270,188),Vector2(153,363),Vector2(270,612)]
var font = ThemeDB.fallback_font
var lex:Dictionary
var racks:Array
var rack=""
var chosen=[]
var played=[]
var forts=[]
var units=[]
var shots=[]
var stars=[]
var pop=[]

var clock=120.0
var elapsed=0.0
var t=0.0
var spawn=4.5
var enemy=0
var command=0
var goal=1
var started=false
var frozen=false
var end=""
var cue=""
var note_time=0.0
var stun=0.0
var hints=0
var demo=false
var plan=[]
var sound=[]


func _ready():
 lex=JSON.parse_string(FileAccess.get_file_as_string("res://words.txt"))
 racks=lex.keys()
 demo="--film" in OS.get_cmdline_user_args()
 for idx in range(5):
  var stream=AudioStreamWAV.new()
  stream.mix_rate=22050
  stream.format=AudioStreamWAV.FORMAT_16_BITS
  var samples=PackedByteArray()
  var rng=RandomNumberGenerator.new()
  rng.seed=idx+811
  var length=[0.075,0.19,0.29,0.52,0.14][idx]
  var low=0.0
  for n in int(22050*length):
   var f=n/22050.0
   low=low*0.71+rng.randf_range(-0.28,0.28)
   var wave=sin(TAU*f*[470,165,92,690,250][idx]*(1.0-0.25*f))+low*[1.0,2.2,2.5,0.3,3.0][idx]
   var v=int(5400*wave*exp(-5.0*f/length)*minf(1.0,f*800))
   samples.append(v&255)
   samples.append((v>>8)&255)
  stream.data=samples
  var player=AudioStreamPlayer.new()
  player.stream=stream
  add_child(player)
  sound.append(player)
 reset()
 if "--check" in OS.get_cmdline_user_args():
  checks()

func reset():
 forts=[{"side":-1,"hp":150,"max":150},{"side":0,"hp":35,"max":65},{"side":1,"hp":150,"max":150}]
 units.clear()
 shots.clear()
 pop.clear()
 stars.clear()
 played.clear()
 rack="KALEMLİ"
 chosen.clear()
 clock=120
 elapsed=0

 enemy=0
 spawn=5.0
 command=0
 goal=1
 started=false
 frozen=false
 end=""
 cue=""
 note_time=0
 hints=0
 stun=0

func word():
 var w=""
 for i in chosen: w+=rack[i]
 return w

func tell(s):
 cue=s
 note_time=1.9

func add_unit(team,k,order,target):
 var lane=[-19,15,-4,24,-24][units.size()%5]
 var pos=Vector2(270+lane,567 if team==1 else 202)
 units.append({"side":team,"k":k,"pos":pos,"lane":lane,"hp":HP[k],"cool":0.0,"step":0.0,"swing":0.0,"face":Vector2(0,-team),"target":target,"order":order,"hurt":0.0,"alive":true,"walk":false,"action":0})
 burst(pos,B if team==1 else R,7)

func submit():
 var w=word()
 if w.length()<3 or not lex[racks[hints%racks.size()]].has(w):
  tell("Geçerli bir kelime kur")
  return
 if units.filter(func(a):return a.side==1).size()>=7:
  tell("Birlik sınırı 7")
  return
 if command==2 and forts[goal].hp>=forts[goal].max:
  tell("Bu kale sağlam")
  return
 started=true
 var k=w.length()-3
 if command==2:
  var power=min(10*w.length(),forts[goal].max-forts[goal].hp)
  forts[goal].hp+=power
  burst(P[goal],B,14)
  label(P[goal],"+%d"%power,B)
  tell(NAME[goal]+" onarıldı")
  sound[3].play()
 else:
  add_unit(1,k,command,goal)
  tell(w+"  •  "+U[k]+(" savunmada" if command==1 else " yolda"))
  sound[1].play()
 played.append(w)
 hints+=1
 rack=racks[hints%racks.size()]
 if hints%racks.size()!=0: rack=shuffle_letters(rack)
 chosen.clear()
 if command==2: select_attack()

func shuffle_letters(s):
 var a=Array(s.split(""))
 a.shuffle()
 return "".join(a)

func select_attack():
 command=0
 goal=0 if forts[1].side==1 else 1

func suggest():
 var list=lex[racks[hints%racks.size()]]
 var best="KALEM" if hints==0 else list.back()
 chosen.clear()
 for ch in best:
  for i in 7:
   if rack[i]==ch and not chosen.has(i):
    chosen.append(i)
    break
 note_time=0

func tap(p):
 if end!="":
  if Rect2(131,512,278,69).has_point(p): reset()
  return
 if p.y<65 and p.x>463:
  frozen=not frozen
  return
 if frozen:
  frozen=false
  return
 note_time=0
 if p.y<650:
  for i in 3:
   if p.distance_to(P[i]-Vector2(0,38))<76 or Rect2(12 if i!=1 else 359,[85,317,552][i],166,62).has_point(p):
    goal=i
    command=1 if forts[i].side==1 else 0
    tell(NAME[i]+(" savunulacak" if command else " hedefte"))
    return
 elif p.y<708:
  command=clampi(int(p.x/180),0,2)
  if command==0: select_attack()
  elif command==1: goal=1 if forts[1].side==1 else 2
  else:
   goal=1 if forts[1].side==1 and forts[1].hp<forts[1].max else 2
   if forts[goal].hp>=forts[goal].max:
    tell("Hasarlı kalen yok")
    select_attack()
 elif p.y<788:
  if p.x<76: suggest()
  elif p.x>461: chosen.clear()
  else:
   var index=int((p.x-(270-chosen.size()*24))/48)
   if index>=0 and index<chosen.size(): chosen.remove_at(index)
 elif p.y<878:
  var idx=clampi(int((p.x-11)/74),0,6)
  if idx in chosen: chosen.erase(idx)
  else: chosen.append(idx)
  sound[0].play()
 else:
  if p.x<100:
   if not chosen.is_empty():chosen.pop_back()
  else: submit()

func _input(e):
 if e is InputEventMouseButton and e.pressed and e.button_index==MOUSE_BUTTON_LEFT: tap(e.position)

func label(pos,s,c):
 pop.append({"p":pos,"s":s,"c":c,"life":1.0})
func burst(pos,c,n):
 for i in n:
  stars.append({"p":pos,"v":Vector2(randf_range(-70,70),randf_range(-120,-15)),"life":randf_range(0.22,0.65),"c":c})

func strike(a,b,base):
 var k=a.k
 var damage=HIT[k]
 if k==4: damage=60 if base>=0 else 15
 a.cool=[0.84,1.05,1.18,0.92,2.2][k]
 a.swing=0.46
 a.action+=1
 var from=a.pos-Vector2(0,20)
 var dst=P[base]-Vector2(0,24) if base>=0 else b.pos-Vector2(0,20)
 var delay=0.29 if k!=4 else 0.47
 shots.append({"a":a,"b":b,"base":base,"from":from,"dst":dst,"age":-delay,"dur":0.46 if k==2 else (0.8 if k==4 else 0.04),"damage":damage,"side":a.side,"k":k})

func impact(o):
 var col=B if o.side==1 else R
 if o.base>=0:
  var i=o.base
  var f=forts[i]
  if f.side==o.side: return
  f.hp=max(0,f.hp-o.damage)
  if f.hp==0:
   if i==1:
    f.side=o.side
    f.hp=f.max
    select_attack()
    tell("Köprü sende! Rakip kaleye ilerle" if o.side==1 else "Köprü düştü! Geri al")
    label(P[i]-Vector2(0,65),"FETİH",col)
    burst(P[i],G,26)
    sound[3].play()
   else:
    end="ZAFER" if i==0 else "YENİLGİ"
  else: label(P[i]+Vector2(65,-45),"−%d"%o.damage,col)
  stun=0.13
  sound[2].play()
 else:
  if not o.b.alive: return
  o.b.hp-=o.damage
  o.b.hurt=0.18
  if o.b.hp<=0:
   o.b.alive=false
   burst(o.b.pos,col,10)
  sound[4].play()
 burst(o.dst,G,8)

func step_game(dt):
 elapsed+=dt
 clock=maxf(0.0,120-elapsed)
 spawn-=dt
 if spawn<=0:
  add_unit(-1,[0,1,2,0,3,2,4][enemy%7],0,1)
  spawn=6.5 if clock>40 else 4.9
  enemy+=1
 for a in units:
  a.cool-=dt
  a.swing=maxf(0,a.swing-dt)
  a.hurt=maxf(0,a.hurt-dt)
  var i=a.target
  if a.order==0 and forts[i].side==a.side:
   i=0 if a.side==1 else 2
   a.target=i
  var dst=P[i]+Vector2(0,26*a.side)
  var base=i
  var other=null
  var near=184.0
  for b in units:
   if b.side==a.side:continue
   var d=a.pos.distance_to(b.pos)
   if d<near:
    near=d
    other=b
  if other!=null:
   dst=other.pos
   base=-1
  elif a.order==1 and forts[i].side==a.side:
   dst=Vector2(270+a.lane,423 if i==1 else 507)
   base=-2
  var gap=a.pos.distance_to(dst)
  var distance=REACH[a.k] if base!=-2 else 4
  if gap>1: a.face=a.pos.direction_to(dst)
  a.walk=gap>distance and a.swing<=0
  if a.walk:
   var way=dst
   if base!=-1 and abs(a.pos.y-dst.y)>110: way=Vector2(270+a.lane,dst.y)
   if base==-1 and abs(a.pos.y-dst.y)>65:way=Vector2(dst.x+a.lane,dst.y)
   a.pos=a.pos.move_toward(way,dt*SPEED[a.k])
   a.step+=dt*SPEED[a.k]*0.21
  elif gap<=distance and base!=-2 and a.cool<=0: strike(a,other,base)
 units=units.filter(func(a):return a.alive)
 for o in shots.duplicate():
  o.age+=dt
  if o.age<0 and not o.a.alive:
   shots.erase(o)
   continue
  if o.base<0: o.dst=o.b.pos-Vector2(0,20)
  if o.age>=o.dur:
   impact(o)
   shots.erase(o)
   if end!="":break
 if clock<=0 and end=="":
  var score=forts[2].hp-forts[0].hp+forts[1].side*50
  end="ZAFER" if score>0 else ("YENİLGİ" if score<0 else "BERABERE")

func box(r,c,edge=Color.TRANSPARENT,rad=12):
 var s=StyleBoxFlat.new()
 s.bg_color=c
 s.set_corner_radius_all(rad)
 s.set_border_width_all(2 if edge.a>0 else 0)
 s.border_color=edge
 draw_style_box(s,r)
func txt(s,x,y,size,c=W,w=400):
 draw_string(font,Vector2(x-w*0.5,y),s,HORIZONTAL_ALIGNMENT_CENTER,w,size,c)
func stroke(p,q,c,width):
 draw_line(p,q,c,width,true)
func dot(p,r,c):
 draw_circle(p,r,c,true,-1,true)
func shadow(p,w,h):
 draw_set_transform(p,0,Vector2(w,h))
 dot(Vector2.ZERO,1,Color(0,0,0,0.42))
 draw_set_transform(Vector2.ZERO)

func castle(i):
 var f=forts[i]
 var c=[G,B,R][f.side if f.side>=0 else 2]
 var p=P[i]
 var size=102 if i==1 else 121
 var a=p-Vector2(0,size*0.45)
 shadow(p-Vector2(0,6),size*0.52,11)
 var hp=f.hp/float(f.max)
 var shade=Color.WHITE.lerp(Color("ad7964"),(1-hp)*0.9)
 draw_texture_rect(KEEP,Rect2(p-Vector2(size*0.5,size*0.88),Vector2(size,size)),false,shade)
 var pole=p+Vector2(size*0.21,-size*0.60)
 stroke(pole,pole-Vector2(0,43),INK,4)
 stroke(pole,pole-Vector2(0,43),G,2)
 for k in 36:
  var q=pole+Vector2(k,-42+sin(t*4-k*0.17)*k*0.1)
  stroke(q,q+Vector2(0,18),c.darkened(0.1+0.1*sin(k*0.2-t*4)),2)
 if hp<0.5 and f.side!=0:
  for k in 8:
   var z=fmod(k*0.126+t*0.64,1)
   var q=a+Vector2(-size*0.23+16*z+sin(z*6)*6,5-z*54)
   dot(q,6+9*z,Color(0.13,0.11,0.09,0.6*(1-z)))
   dot(a+Vector2(-size*0.23+cos(k)*7,6-17*z),6*(1-z),Color(1,0.4+0.4*z,0.03,1-z))
 var left=i!=1
 var x=12 if left else 359
 var y=85 if i==0 else (317 if i==1 else 552)
 if goal==i:
  var marker=p+Vector2(-size*0.53,-size*0.47+sin(t*5)*3)
  draw_colored_polygon(PackedVector2Array([marker+Vector2(-17,-11),marker,marker+Vector2(-17,11)]),G)
 box(Rect2(x,y,166,62),Color("081725eb"),G if goal==i else c)
 txt(NAME[i]+"  "+str(f.hp),x+83,y+25,19,c,162)
 box(Rect2(x+12,y+37,142,10),Color("334455"),Color.TRANSPARENT,5)
 if f.hp>0:box(Rect2(x+12,y+37,max(3,hp*142),10),c,Color.TRANSPARENT,5)

func soldier(a):
 var p=a.pos
 var k=a.k
 var col=B if a.side==1 else R
 var dark=col.darkened(0.5)
 var steel=Color("c6d4dc")
 var move=sin(a.step) if a.walk else 0.0
 var dir=1 if a.face.x>0.08 else (-1 if a.face.x< -0.08 else a.side)
 var attack=sin(a.swing/0.46*PI)
 var lean=sin((0.46-a.swing)*8) if a.swing>0 else 0
 shadow(p,21 if k<3 else 30,6)
 draw_set_transform(p,0,Vector2(dir*1.12,1.12))
 var face=Vector2(a.face.x*dir,a.face.y)
 if k==4:
  for x in [-16,16]:
   dot(Vector2(x,-6),10,INK)
   dot(Vector2(x,-6),8,Color("a7743a"))
   for i in 4:
    stroke(Vector2(x,-6),Vector2(x,-6)+Vector2.from_angle(a.step*0.5+i*PI/2)*8,G,2)
  stroke(Vector2(-22,-14),Vector2(22,-14),Color("60351c"),9)
  stroke(Vector2(-18,-18),Vector2(16,-18),col,4)
  stroke(Vector2(-15,-15),Vector2(0,-29),G,4)
  stroke(Vector2(15,-15),Vector2(0,-29),G,4)
  var beam=Vector2(0,-29)+Vector2.from_angle(-2.85+attack*2.25)*30
  stroke(Vector2(0,-29),beam,Color("77411e"),7)
  dot(beam,8,INK)
  dot(beam,5,Color("f66522") if a.swing>0 else Color("918478"))
 else:
  var mount=0.0
  if k==3:
   mount=16
   var brown=Color("843d1f")
   for j in 4:
    var hip=Vector2(-14+(j/2)*28,-18)
    var foot=hip+Vector2(move*9*(1 if j%2==0 else -1),16)
    stroke(hip,foot,brown,5)
    dot(foot,3,INK)
   stroke(Vector2(-18,-18),Vector2(16,-18),brown,18)
   stroke(Vector2(12,-18),Vector2(21,-35),brown,12)
   stroke(Vector2(18,-36),Vector2(32,-30),brown,10)
   dot(Vector2(23,-36),2,W)
   stroke(Vector2(-20,-20),Vector2(-33,-8+move*4),INK,6)
   stroke(Vector2(-11,-22),Vector2(8,-22),col,8)
  var hip=Vector2(0,-14-mount-abs(move)*2)
  var chest=hip+Vector2(3*lean,-12)
  var head=chest+Vector2(0,-10)
  for j in [-1,1]:
   var knee=hip+Vector2(j*5+move*j*4,6-abs(move)*2)
   var foot=Vector2(j*5+j*move*7,-2-max(0,move*j)*5-mount)
   stroke(hip,knee,INK,7)
   stroke(knee,foot,steel.darkened(0.32),5)
   stroke(foot,foot+Vector2(5,0),INK,5)
  draw_colored_polygon(PackedVector2Array([chest+Vector2(-7,-3),hip+Vector2(6,1),hip+Vector2(-16+move*3,9),hip+Vector2(-19,4)]),dark)
  stroke(chest,hip,INK,19)
  stroke(chest,hip,col,15)
  stroke(chest+Vector2(-7,4),chest+Vector2(7,4),G,3)
  stroke(hip+Vector2(-8,0),hip+Vector2(8,0),Color("433321"),5)
  var hand=chest+face*(13+lean*9)+Vector2(10,4)
  var elbow=chest+(hand-chest)*0.45+Vector2(6,8)
  stroke(chest,elbow,steel.darkened(0.35),7)
  stroke(elbow,hand,steel,5)
  if k==2:
   var q=chest+face*20
   var tangent=face.orthogonal()*16
   var pull=chest-face*(attack*10)
   draw_arc(q-face*11,19,face.angle()-1,face.angle()+1,10,G,3,true)
   stroke(q+tangent,pull,W,1)
   stroke(q-tangent,pull,W,1)
   stroke(pull,q+face*8,Color("704125"),2)
   stroke(chest,q,steel,5)
   stroke(chest+Vector2(-10,2),pull,dark,6)
  else:
   var tip=hand+face.rotated(-1.25+lean*1.38)*(46 if k==3 else 26)
   stroke(hand,tip,INK,6)
   stroke(hand,tip,W,3)
   stroke(hand-Vector2(4,2),hand+Vector2(4,2),G,4)
  dot(head,11,INK)
  dot(head,9,steel)
  dot(head+Vector2(-3,-3),5,Color("e8edec"))
  stroke(head+Vector2(-8,-8),head+Vector2(-14,-12+move*2),col,6)
  stroke(head+Vector2(-3,0),head+Vector2(10,0),INK,5)
  stroke(head+Vector2(4,0),head+Vector2(4,8),G,2)
  if k==1 or k==0:
   var shield=chest+Vector2(-7,7)
   dot(shield,13 if k==1 else 8,INK)
   dot(shield,11 if k==1 else 7,G)
   dot(shield,9 if k==1 else 5,dark)
   dot(shield,3,col)
 draw_set_transform(Vector2.ZERO)
 var y=p.y-(79 if k==3 else 65)
 draw_rect(Rect2(p.x-17,y,34,6),INK)
 draw_rect(Rect2(p.x-16,y+1,32*float(a.hp)/HP[k],4),W if a.hurt>0 else col)

func hud():
 draw_rect(Rect2(0,0,540,64),INK)
 txt("KALE MEYDANI",119,40,23,G,225)
 txt("%d:%02d"%[int(ceil(clock)/60),int(ceil(clock))%60],319,42,31,W,130)
 box(Rect2(466,7,62,50),Color("173446"))
 txt("Ⅱ",497,40,24,W,55)
 draw_rect(Rect2(0,642,540,318),INK)
 stroke(Vector2(0,643),Vector2(540,643),G,2)
 for i in 3:
  var col=[G,B,Color("a2f8bd")][i]
  box(Rect2(i*176+10,654,168,49),col if command==i else Color("173343"))
  txt(["Saldır","Savun","Onar"][i],i*176+94,686,21,INK if command==i else W,160)
 var w=word()
 if w.length()==0:
  txt("K  A  L  E  M" if not started else "Harfleri seç",270,756,25,Color("87a5b2"),310)
 for i in chosen.size():
  var x=270-chosen.size()*24+i*48
  box(Rect2(x,716,44,54),Color("184256"),B,9)
  txt(w[i],x+22,753,27,W,43)
 txt("İpucu",43,750,18,G,80)
 txt("Sil",497,750,19,W,70)
 for i in 7:
  var x=14+74*i
  var active=not chosen.has(i)
  box(Rect2(x,794,68,76),Color("995923") if active else Color("152938"))
  box(Rect2(x,788,68,74),Color("ffda8c") if active else Color("1a3446"),Color("fff0bd") if active else INK)
  if active:stroke(Vector2(x+10,793),Vector2(x+58,793),W,2)
  txt(rack[i],x+34,838,37,Color("3f250e") if active else Color("668594"),65)
 box(Rect2(14,888,76,60),Color("203848"))
 txt("←",52,928,28,W,72)
 var ok=lex[racks[hints%racks.size()]].has(w)
 var caption="En az 3 harf seç"
 if w.length()>=3:
  caption="Kelimeyi değiştir"
  if ok:caption=(U[w.length()-3]+" gönder") if command!=2 else "Onar  +"+str(min(w.length()*10,forts[goal].max-forts[goal].hp))
 box(Rect2(102,888,424,60),Color("097453") if ok else Color("1c3c4d"),G if ok else Color("325769"))
 txt(caption,314,926,23,W if ok else Color("aecad4"),411)
 var line="KALEM yaz, ilk okçunu gönder"
 if started:
  line=["Hedef  ·  ","Savun  ·  ","Onar  ·  "][command]+NAME[goal]
  if clock<20:line+="   •   Son saniyeler"
 if note_time>0:line=cue
 box(Rect2(22,600,496,37),Color("0a1924ec"),Color.TRANSPARENT,16)
 txt(line,270,625,18,W,480)
 if frozen or end!="":
  draw_rect(Rect2(0,0,540,960),Color(0.01,0.04,0.1,0.72))
  box(Rect2(31,278,478,355),INK,G,24)
  txt("MOLA" if frozen else end,270,344,38,G,450)
  txt("Köprüyü al, rakip kaleyi yık.",270,389,23,W,446)
  txt("Süre biterse kale canları sayılır.",270,430,20,W,450)
  txt("Köprüyü tutan tarafa 50 puan eklenir.",270,465,19,B,454)
  box(Rect2(131,512,278,69),G)
  txt("Devam et" if frozen else "Tekrar oyna",270,555,25,INK,274)

func _draw():
 draw_set_transform(Vector2(randf_range(-2,2) if stun>0 else 0,0))
 draw_texture_rect(LAND,Rect2(0,43,540,609),false)
 for i in 3:castle(i)
 for a in units: soldier(a)
 for o in shots:
  if o.age<0 or o.dur<0.1: continue
  var f=o.age/o.dur
  var p=o.from.lerp(o.dst,f)-Vector2(0,160*f*(1-f))
  var dir=(o.dst-o.from+Vector2(0,160*(2*f-1))).normalized()
  stroke(p-dir*26,p,Color("ffdf85ab"),4)
  if o.k==4:
   dot(p,10,Color("ff8120"))
   dot(p,6,INK)
  else:
   stroke(p-dir*20,p,INK,3)
   stroke(p-dir*12,p,W,2)
   dot(p,3,G)
 for a in stars: dot(a.p,3*a.life+1,a.c)
 for a in pop:
  box(Rect2(a.p.x-39,a.p.y-22,78,30),INK)
  txt(a.s,a.p.x,a.p.y,21,a.c,76)
 draw_set_transform(Vector2.ZERO)
 hud()

func _physics_process(dt):
 if end!="" or frozen: return
 t+=dt
 if demo:
  if t>=0.5 and plan.size()<5 and t>0.5+plan.size()*0.28:
   var j=plan.size()
   tap(Vector2(48+74*j,820))
   plan.append(j)
  if t>2.2 and hints==0:submit()
  if t>6.5 and hints==1:
   suggest()
   submit()
  if t>10.0 and hints==2:
   suggest()
   submit()
 stun-=dt
 note_time-=dt
 if started: step_game(dt)
 for a in pop:
  a.p.y-=dt*39
  a.life-=dt
 pop=pop.filter(func(a):return a.life>0)
 for a in stars:
  a.p+=a.v*dt
  a.v.y+=dt*220
  a.life-=dt
 stars=stars.filter(func(a):return a.life>0)
 queue_redraw()

func checks():
 for i in 5:tap(Vector2(48+74*i,815))
 assert(word()=="KALEM")
 tap(Vector2(300,914))
 assert(started and units[0].k==2)
 for i in 320:step_game(1.0/60.0)
 assert(forts[1].side==1)
 for i in 7600:
  if end!="":break
  if i%300==0:
   suggest()
   submit()
  step_game(1.0/60.0)
 assert(end!="")
 print("PASS - first word, archer, capture, match end: ",end)
 reset()
 for i in 28:
  suggest()
  assert(word().length()>=3 and lex[racks[hints%racks.size()]].has(word()))
  units.clear()
  submit()
  assert(hints==i+1)
 reset()
 forts[2].hp=91
 tap(Vector2(440,681))
 suggest()
 submit()
 assert(forts[2].hp==141)
 for player in sound: player.stop()
 print("PASS - racks and repairs")
 get_tree().quit()

extends Node2D
const LAND = preload("res://terrain.webp")
const FORT = preload("res://forts.webp")
const ICON = preload("res://icons.webp")
const ARMY = preload("res://army.webp")
const RIVALS=preload("res://rivals.webp")
var victory_delay=0.0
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
 victory_delay=0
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
 units.append({"side":team,"heading":team,"stride":0.0,"k":k,"pos":pos,"lane":lane,"hp":HP[k],"cool":0.0,"step":0.0,"swing":0.0,"face":Vector2(0,-team),"target":target,"order":order,"hurt":0.0,"alive":true,"walk":false,"action":0})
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
   if p.distance_to(P[i]-Vector2(0,38))<76 or Rect2(12 if i!=1 else 359,[85,317,532][i],166,62).has_point(p):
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
 var from=a.pos+Vector2(a.heading*21,-42)
 if k==4:
  var v=Vector2(-35,-5).rotated(LAUNCH)
  from=a.pos+AXLE+Vector2(v.x*a.heading,v.y)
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
    victory_delay=1.25
    burst(P[i]-Vector2(0,45),G,50)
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
  a.stride=move_toward(a.stride,1.0 if a.walk else 0.0,dt*8)
  if a.swing<=0 and abs(a.face.x)>0.23: a.heading=1 if a.face.x>0 else -1
  if a.walk:
   var old_pos=a.pos
   var way=dst
   if base!=-1 and abs(a.pos.y-dst.y)>110: way=Vector2(270+a.lane,dst.y)
   if base==-1 and abs(a.pos.y-dst.y)>65:way=Vector2(dst.x+a.lane,dst.y)
   a.pos=a.pos.move_toward(way,dt*SPEED[a.k])
   a.step+=old_pos.distance_to(a.pos)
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
 var size=126 if i==1 else 144
 var a=p-Vector2(0,size*0.45)
 shadow(p-Vector2(0,6),size*0.52,11)
 var hp=f.hp/float(f.max)
 var shade=Color.WHITE.lerp(Color("ad7964"),(1-hp)*0.9)
 var frame=3 if hp<=0 else [1,2,0][i]
 if goal==i:
  draw_set_transform(p-Vector2(0,22),0,Vector2(1,0.36))
  draw_arc(Vector2.ZERO,size*0.52+sin(t*4)*3,0,TAU,68,G,5,true)
  draw_set_transform(Vector2.ZERO)
 draw_texture_rect_region(FORT,Rect2(p-Vector2(size*0.5,size*0.85),Vector2(size,size)),Rect2(frame%2*300,300 if frame>=2 else 0,300,300),shade)
 var pole=p+Vector2(size*0.225,-size*0.52)
 stroke(pole,pole-Vector2(0,43),INK,4)
 stroke(pole,pole-Vector2(0,43),G,2)
 for k in (0 if hp<=0 else 40):
  var q=pole+Vector2(k,-42+sin(t*4-k*0.17)*k*0.1)
  stroke(q,q+Vector2(0,21-max(0,k-28)*0.68),c.darkened(0.1+0.1*sin(k*0.2-t*4)),2)
 if hp<0.5 and f.side!=0:
  for k in 8:
   var z=fmod(k*0.126+t*0.64,1)
   var q=a+Vector2(-size*0.23+16*z+sin(z*6)*6,5-z*54)
   dot(q,6+9*z,Color(0.13,0.11,0.09,0.6*(1-z)))
   dot(a+Vector2(-size*0.23+cos(k)*7,6-17*z),6*(1-z),Color(1,0.4+0.4*z,0.03,1-z))
 var left=i!=1
 var x=12 if left else 359
 var y=85 if i==0 else (317 if i==1 else 532)
 if goal==i:
  var marker=p+Vector2(-size*0.53,-size*0.47+sin(t*5)*3)
  draw_colored_polygon(PackedVector2Array([marker+Vector2(-17,-11),marker,marker+Vector2(-17,11)]),G)
 box(Rect2(x,y,166,62),Color("081725eb"),G if goal==i else c)
 txt(NAME[i]+"  "+str(f.hp),x+83,y+25,19,c,162)
 box(Rect2(x+12,y+37,142,10),Color("334455"),Color.TRANSPARENT,5)
 if f.hp>0:box(Rect2(x+12,y+37,max(3,hp*142),10),c,Color.TRANSPARENT,5)

func warrior(tex,k,frame,p,size,dir,tint=Color.WHITE):
 var cut=[0,160,308,480,640,800]
 var xs=[[0,160,320,480,640],[0,160,318,475,640],[0,158,313,463,602],[0,160,320,480,640],[0,160,320,480,640]][k]
 var src=Rect2(xs[frame],cut[k],xs[frame+1]-xs[frame],cut[k+1]-cut[k])
 var dims=src.size*size/160.0
 draw_set_transform(p,0,Vector2(dir,1))
 draw_texture_rect_region(tex,Rect2(Vector2(-dims.x*0.5,-dims.y),dims),src,tint)
 draw_set_transform(Vector2.ZERO)

const BLUE_PARTS=preload("res://rig.webp")
const RED_PARTS=preload("res://red.webp")
const BODY=[Rect2(0,0,256,242),Rect2(268,0,230,250),Rect2(4,244,226,268)]
const AXLE=Vector2(0,-48)
const LAUNCH=1.84

func piece(tex,src,p,dir,angle,r,tint):
 draw_set_transform(p,dir*angle,Vector2(dir,1))
 draw_texture_rect_region(tex,r,src,tint)
 draw_set_transform(Vector2.ZERO)

func foot(phase):
 # Feet travel backward at ground speed for half a stride.
 if phase<0.5:return Vector2(10.0-40.0*phase,-4)
 var f=(phase-0.5)*2
 return Vector2(-10+20*smoothstep(0.0,1.0,f),-4-7*sin(PI*f))

func leg(tex,p,d,ankle,off,tint):
 var hip=Vector2(off,-28)
 var v=ankle-hip
 var knee=hip+v*0.5+Vector2(v.y,-v.x).normalized()*sqrt(maxf(0.0,196-v.length_squared()*0.25))
 var thigh=knee-hip
 var shin=ankle-knee
 piece(tex,Rect2(385,313,116,162),p+Vector2(knee.x*d,knee.y),d,shin.angle()-PI/2,Rect2(-5,-3,15,shin.length()+7),tint)
 piece(tex,Rect2(275,305,85,156),p+Vector2(hip.x*d,hip.y),d,thigh.angle()-PI/2,Rect2(-6,-4,12,thigh.length()+8),tint)

func infantry(a,tex,p,d,tint):
 var phase=fposmod(a.step/40.0,1)
 var stride=a.stride
 for j in 2:
  var sign_x=2*j-1
  var ankle=Vector2(9*sign_x,-4).lerp(foot(fposmod(phase+0.5*j,1)),stride)
  leg(tex,p,d,ankle,sign_x*2,tint.darkened(0.32) if j==0 else tint)
 var pivot=p-Vector2(0,25)
 var angle=sin(phase*TAU)*0.039*stride
 if a.swing>0:
  var f=1.0-a.swing/0.46
  angle+=(-0.13*sin(f*PI/0.56) if f<0.56 else 0.18*sin((f-0.56)*PI/0.44))
 var rect=[Rect2(-21,-45,50,48),Rect2(-21,-48,46,51),Rect2(-22,-45,46,53)][a.k]
 piece(tex,BODY[a.k],pivot,d,angle,rect,tint)

func siege(a,tex,p,d,tint):
 var wind=0.0
 var loaded=true
 if a.action>0:
  var age=2.2-a.cool
  wind=-0.22*smoothstep(0.0,0.31,age)+(LAUNCH+0.22)*smoothstep(0.31,0.47,age)-LAUNCH*smoothstep(0.67,1.6,age)
  loaded=age<0.47 or age>=1.65
 var pivot=p+AXLE
 piece(tex,Rect2(5,864,320,67),pivot,d,wind,Rect2(-42,-4,46,10),tint)
 if loaded:
  var v=Vector2(-35,-5).rotated(wind)
  piece(tex,Rect2(356,831,128,130),pivot+Vector2(d*v.x,v.y),d,wind,Rect2(-7,-7,14,14),tint)
 piece(tex,Rect2(4,565,325,201),p,d,0,Rect2(-40,-55,80,48),tint)
 for x in [-26,26]:
  var hub=p+Vector2(x,-12)
  piece(tex,Rect2(332,572,171,173),hub,d,a.step/12.0,Rect2(-12.4,-12.4,24.8,24.8),tint)
  dot(hub,2,G)

func soldier(a):
 var k=a.k
 var col=B if a.side==1 else R
 var d=a.heading
 var p=a.pos
 var tex=BLUE_PARTS if a.side==1 else RED_PARTS
 var tint=Color(1,0.62,0.52) if a.hurt>0.09 else Color.WHITE
 shadow(p,23 if k<3 else 39,6)
 if k==4:
  siege(a,tex,p,d,tint)
 elif k==3:
  var n=int(a.step/7.5)%8
  var src=Rect2((n%2)*256,1024+((n%4)/2)*512+(n/4)*256,256,256)
  piece(tex,src,p,d,0,Rect2(-46,-84,92,92),tint)
 elif a.swing>0 and k==2:
  warrior(ARMY if a.side==1 else RIVALS,k,2 if a.swing>0.17 else 3,p+Vector2(0,2),74,d,tint)
 else:
  infantry(a,tex,p,d,tint)
 if a.swing>0 and a.swing<0.19 and k in [0,1,3]:
  var mid=p-Vector2(0,31)
  var rot=a.face.angle()+(0.095-a.swing)*8
  draw_arc(mid,33,rot-0.85,rot+0.85,18,Color(1,0.86,0.51,a.swing*4),4,true)
 var q=p-Vector2(24,[79,81,79,94,93][k])
 box(Rect2(q,Vector2(48,9)),INK,Color.TRANSPARENT,4)
 box(Rect2(q+Vector2(2,2),Vector2(44.0*a.hp/HP[k],5)),col,Color.TRANSPARENT,2)

func icon(i,r):
 draw_texture_rect_region(ICON,r,Rect2((i%2)*192,192 if i>=2 else 0,192,192))

func hud():
 draw_rect(Rect2(0,0,540,64),INK)
 stroke(Vector2(0,63),Vector2(540,63),G,2)
 txt("KALE MEYDANI",119,40,23,G,225)
 txt("%d:%02d"%[int(ceil(clock)/60),int(ceil(clock))%60],319,42,31,W,130)
 box(Rect2(466,7,62,50),Color("173446"))
 txt("Ⅱ",497,40,24,W,55)
 draw_rect(Rect2(0,642,540,318),INK)
 stroke(Vector2(0,643),Vector2(540,643),G,2)
 for i in 3:
  var col=[G,B,Color("a2f8bd")][i]
  box(Rect2(i*176+10,654,168,49),Color("65401e") if command==i else Color("173343"),col if command==i else Color("375265"))
  icon(i+1,Rect2(i*176+19,655,46,46))
  txt(["Saldır","Savun","Onar"][i],i*176+114,686,21,G if command==i else W,106)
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
  box(Rect2(x+1,791,66,75),Color("101f2d"),Color("223848"),11)
  if active:
   icon(0,Rect2(x-5,781,79,94))
   txt(rack[i],x+34,839,37,W,65)
  txt(rack[i],x+34,837,37,Color("40200c") if active else Color("597689"),65)
 box(Rect2(14,888,76,60),Color("203848"))
 txt("←",52,928,28,W,72)
 var ok=lex[racks[hints%racks.size()]].has(w)
 var caption="En az 3 harf seç"
 if w.length()>=3:
  caption="Kelimeyi değiştir"
  if ok:caption=(U[w.length()-3]+" gönder") if command!=2 else "Onar  +"+str(min(w.length()*10,forts[goal].max-forts[goal].hp))
 box(Rect2(102,888,424,60),Color("097453") if ok else Color("1c3c4d"),G if ok else Color("325769"))
 if ok and command!=2:
  warrior(ARMY,w.length()-3,2,Vector2(156,948),61,1)
 txt(caption,342 if ok else 314,926,23,W if ok else Color("aecad4"),348)
 var line="KALEM yaz, ilk okçunu gönder"
 if started:
  line=["Hedef  ·  ","Savun  ·  ","Onar  ·  "][command]+NAME[goal]
  if clock<20:line+="   •   Son saniyeler"
 if note_time>0:line=cue
 box(Rect2(22,600,496,37),Color("0a1924ec"),Color.TRANSPARENT,16)
 txt(line,270,625,18,W,480)
 if frozen or (end!="" and victory_delay<=0):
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
 for j in 26:
  var x=fmod(j*137.1+12*t,540)
  var y=130+fmod(j*37.8+420-fmod(14*t,420),420)
  dot(Vector2(x,y),1.65,Color(1,0.87,0.52,0.35+0.3*sin(j+t*3)))
 var visible_units=units.duplicate()
 visible_units.sort_custom(func(a,b):return a.pos.y<b.pos.y)
 for a in visible_units: soldier(a)
 for o in shots:
  if o.age<0 or o.dur<0.1: continue
  var f=o.age/o.dur
  var p=o.from.lerp(o.dst,f)-Vector2(0,160*f*(1-f))
  var dir=(o.dst-o.from+Vector2(0,160*(2*f-1))).normalized()
  stroke(p-dir*26,p,Color("ffdf85ab"),4)
  if o.k==4:
   dot(p,11,Color("ff9d385a"))
   piece(BLUE_PARTS,Rect2(356,831,128,130),p,1,f*TAU,Rect2(-8,-8,16,16),Color.WHITE)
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
 if frozen or (end!="" and victory_delay<=0): return
 victory_delay=maxf(0,victory_delay-dt)
 t+=dt
 if demo and end=="":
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
 if started and end=="": step_game(dt)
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
 for n in 100:
  var f=n/200.0
  assert(is_equal_approx(foot(f).y,-4.0))
  assert(is_equal_approx(foot(f).x+40*f,10.0))
 add_unit(1,4,0,1)
 var ram=units[0]
 var start=ram.pos
 for n in 30:step_game(1.0/60.0)
 assert(abs(ram.step-start.distance_to(ram.pos))<0.01)
 assert(abs(ram.step-17.5)<0.01)
 print("PASS - foot contact and rolling distance")
 reset()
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
 await get_tree().create_timer(0.35).timeout
 get_tree().quit()

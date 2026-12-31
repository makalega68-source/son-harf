extends Node2D
const LAND = preload("res://road.webp")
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
const P = [Vector2(270,174),Vector2(119,386),Vector2(270,610)]
var font = ThemeDB.fallback_font
var lex:Dictionary
var racks:Array
var rack=""
var chosen=[]
var played=[]
var forts=[]
var waiting=[]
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


var field=preload("res://world.gd").new()
func _ready():
 add_child(field)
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
 field.sync(self,0.016)
 if "--check" in OS.get_cmdline_user_args():
  checks()

func reset():
 victory_delay=0
 forts=[{"side":-1,"hp":150,"max":150},{"side":0,"hp":35,"max":65},{"side":1,"hp":150,"max":150}]
 waiting.clear()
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

const RAD=[23,24,24,28,31]
func deploy(team,k,order,target):
 for lane in [0,-65,65]:
  var pos=Vector2(270+lane,486 if team==1 else 211)
  var free=true
  for b in units:
   if pos.distance_to(b.pos)<RAD[k]+RAD[b.k]+3:free=false
  if not free:continue
  units.append({"side":team,"stride":0.0,"k":k,"pos":pos,"lane":lane,"hp":HP[k],"cool":0.0,"step":0.0,"swing":0.0,"face":Vector2(0,-team),"target":target,"order":order,"hurt":0.0,"alive":true,"walk":false,"action":0,"velocity":Vector2.ZERO,"speed":0.0})
  burst(pos,B if team==1 else R,7)
  return true
 return false

func add_unit(team,k,order,target):
 if not deploy(team,k,order,target): waiting.append([team,k,order,target])

func advance(a,dt):
 a.cool-=dt
 a.swing=maxf(0,a.swing-dt)
 a.hurt=maxf(0,a.hurt-dt)
 var i=a.target
 if a.order==0 and forts[i].side==a.side:
  i=0 if a.side==1 else 2
  a.target=i
 var dst=[Vector2(270,151),Vector2(119,350),Vector2(270,554)][i]
 var base=i
 var other=null
 var near=210 if a.k==4 else 166
 for b in units:
  if b.side==a.side or not b.alive:continue
  var d=a.pos.distance_to(b.pos)
  if d<near:
   near=d
   other=b
 if other!=null:
  dst=other.pos
  base=-1
 elif a.order==1 and forts[i].side==a.side:
  dst=Vector2(270+a.lane,399 if i==1 else 461)
  base=-2
 var gap=a.pos.distance_to(dst)
 var distance=REACH[a.k]
 if base>=0:distance+=34 if i==1 else 26
 if base==1:distance=max(distance,86)
 if base==-1:distance=max(distance,RAD[a.k]+RAD[other.k]+5)
 if base==-2:distance=3
 var want=gap>distance+0.25 and a.swing<=0
 var desired=a.pos.direction_to(dst)
 if want:
  var way=dst
  if abs(a.pos.y-dst.y)>125 and base>=0:way=Vector2(270+a.lane,dst.y)
  if i==1 and base==1:way=Vector2(198,350)
  desired=a.pos.direction_to(way)
  for b in units:
   if b==a or b==other:continue
   var delta=b.pos-a.pos
   var safe=RAD[a.k]+RAD[b.k]
   if delta.length()<safe+20 and desired.dot(delta.normalized())>0.25:
    var normal=desired.orthogonal()
    var side=1 if normal.dot(delta)<0 else -1
    if abs(normal.dot(delta))<2:side=1 if normal.x*(270-a.pos.x)>=0 else -1
    desired=(desired+normal*side*1.45).normalized()
  if a.pos.x<196 and desired.x<0:desired=Vector2(0,sign(desired.y))
  if a.pos.x>344 and desired.x>0:desired=Vector2(0,sign(desired.y))
 if not want and other!=null and a.k in [2,4]:
  desired=a.pos.direction_to(dst+other.velocity*(1.27 if a.k==4 else 0.75))
 if a.swing<=0 and desired.length_squared()>0.1:
  a.face=Vector2.from_angle(rotate_toward(a.face.angle(),desired.angle(),dt*(2.5 if a.k==4 else 5.9)))
 var aligned=a.face.dot(desired)>0.994
 a.speed=move_toward(a.speed,SPEED[a.k] if want and aligned else 0.0,dt*SPEED[a.k]*6)
 var start=a.pos
 if want and aligned:
  var next=a.pos+a.face*minf(a.speed*dt,gap-distance)
  var free=next.x>=193 and next.x<=347 and next.y>=184 and next.y<=506
  for b in units:
   if b!=a and next.distance_to(b.pos)<RAD[a.k]+RAD[b.k]:free=false
  if free:a.pos=next
 elif not want and aligned and base!=-2 and a.cool<=0 and a.swing<=0:
  strike(a,other,base)
 a.velocity=(a.pos-start)/dt
 a.walk=a.velocity.length()>0.1
 a.step+=start.distance_to(a.pos)
 a.stride=move_toward(a.stride,1.0 if a.walk else 0.0,dt*9)

func submit():
 var w=word()
 if w.length()<3 or not lex[racks[hints%racks.size()]].has(w):
  tell("Geçerli bir kelime kur")
  return
 if units.filter(func(a):return a.side==1).size()+waiting.filter(func(u):return u[0]==1).size()>=7:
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
   if Rect2(9+176*i,71,170,55).has_point(p) or (i==0 and p.distance_to(field.screen(Vector2(270,151)))<73) or (i==1 and p.distance_to(field.screen(Vector2(119,350)))<55):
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
 a.swing=0.60 if k==4 else 0.46
 a.action+=1
 var from=a.pos+a.face*(19 if k==4 else 22)
 var dst=[Vector2(270,151),Vector2(119,350),Vector2(270,554)][base] if base>=0 else b.pos
 var delay=0.29 if k!=4 else 0.47
 var dur=0.46 if k==2 else (0.8 if k==4 else 0.04)
 if base<0 and k in [2,4]:dst+=b.velocity*(dur+delay)
 shots.append({"a":a,"b":b,"base":base,"from":from,"dst":dst,"age":-delay,"dur":dur,"damage":damage,"side":a.side,"k":k})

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
  if not o.b.alive:return
  if o.k in [2,4] and o.dst.distance_to(o.b.pos)>RAD[o.b.k]+(25 if o.k==4 else 5):
   burst(o.dst,G,4)
   return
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
 for pending in waiting.duplicate():
  if deploy(pending[0],pending[1],pending[2],pending[3]):waiting.erase(pending)
 for a in units:advance(a,dt)
 units=units.filter(func(a):return a.alive)
 for o in shots.duplicate():
  o.age+=dt
  if o.age<0 and not o.a.alive:
   shots.erase(o)
   continue
  if o.base<0 and o.dur<0.1:o.dst=o.b.pos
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
func warrior(tex,k,frame,p,size,dir,tint=Color.WHITE):
 var cut=[0,160,308,480,640,800]
 var xs=[[0,160,320,480,640],[0,160,318,475,640],[0,158,313,463,602],[0,160,320,480,640],[0,160,320,480,640]][k]
 var src=Rect2(xs[frame],cut[k],xs[frame+1]-xs[frame],cut[k+1]-cut[k])
 var dims=src.size*size/160.0
 draw_set_transform(p,0,Vector2(dir,1))
 draw_texture_rect_region(tex,Rect2(Vector2(-dims.x*0.5,-dims.y),dims),src,tint)
 draw_set_transform(Vector2.ZERO)

func icon(i,r):
 draw_texture_rect_region(ICON,r,Rect2((i%2)*192,192 if i>=2 else 0,192,192))

func hud():
 draw_rect(Rect2(0,0,540,64),INK)
 stroke(Vector2(0,63),Vector2(540,63),G,2)
 txt("KALE MEYDANI",119,40,23,G,225)
 txt("%d:%02d"%[int(ceil(clock)/60),int(ceil(clock))%60],319,42,31,W,130)
 box(Rect2(466,7,62,50),Color("173446"))
 txt("Ⅱ",497,40,24,W,55)
 draw_texture_rect(preload("res://mat2.webp"),Rect2(0,642,540,318),false,Color("8c7969"))
 stroke(Vector2(0,643),Vector2(540,643),G,2)
 for i in 3:
  var col=[G,B,Color("a2f8bd")][i]
  box(Rect2(i*176+10,654,168,49),Color("65401e") if command==i else Color("182228dc"),col if command==i else Color("375265"))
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
 box(Rect2(102,888,424,60),Color("097453") if ok else Color("22373a"),G if ok else Color("325769"))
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
 for i in 3:
  var c=[G,B,R][forts[i].side if forts[i].side>=0 else 2]
  var x=9+176*i
  box(Rect2(x,71,170,55),Color("160f0bec"),G if i==goal else Color("6a5237"))
  txt(NAME[i]+"  "+str(forts[i].hp),x+85,100,19,c,165)
  box(Rect2(x+10,110,150,6),Color("433731"))
  if forts[i].hp>0:box(Rect2(x+10,110,150.0*forts[i].hp/forts[i].max,6),c)
 for a in units:
  if a.hp==HP[a.k]:continue
  var xy=field.cam.unproject_position(field.ground(a.pos)+Vector3.UP*2.55)
  box(Rect2(xy.x-19,xy.y,38,6),INK)
  box(Rect2(xy.x-18,xy.y+1,36.0*a.hp/HP[a.k],4),B if a.side==1 else R)
 for a in stars:
  var pt=field.screen(a.p)
  dot(pt,3*a.life+1,a.c)
 for a in pop:
  var pt=field.screen(a.p)
  pt.x=clampf(pt.x,55,485)
  box(Rect2(pt.x-42,pt.y-24,84,32),INK)
  txt(a.s,pt.x,pt.y,20,a.c,82)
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
 field.sync(self,dt)
 queue_redraw()

func checks():
 add_unit(1,4,0,0)
 add_unit(1,4,0,0)
 add_unit(1,0,0,0)
 add_unit(-1,3,0,2)
 for n in 480:
  step_game(1.0/60.0)
  for a in units:
   if a.walk:assert(a.face.dot(a.velocity.normalized())>0.999)
   for b in units:
    if b!=a:assert(a.pos.distance_to(b.pos)>=RAD[a.k]+RAD[b.k]-0.01)
 assert(units.any(func(u):return u.k==4 and u.action>0))
 print("PASS - travel alignment, separation, artillery")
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

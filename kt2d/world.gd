extends Node3D
var cam=Camera3D.new()
var stone
var road
var oak
var brass
var steel
var black
var cloth
var red
var flame
var roof
var night
var water
var leather
var clouds
var actors={}
var torches=[]
var gate
var flag
var cache={}
var fort
var smokes=[]
var defenders=[]
var arrowpool=[]
var clock=0.0
func mat(c,texture=null,metal=0.0):
 var m=StandardMaterial3D.new()
 m.albedo_color=Color(c)
 m.albedo_texture=texture
 m.metallic=metal
 m.roughness=0.72-metal*0.57
 return m
func node(parent,p):
 var n=Node3D.new()
 parent.add_child(n)
 n.position=p
 return n
func shape(parent,p,s,m,type=0,taper=1.0):
 var key=Vector2(type,taper)
 if not cache.has(key):
  var mesh
  if type==0:mesh=BoxMesh.new()
  elif type==1:
   mesh=SphereMesh.new()
   mesh.radial_segments=14
   mesh.rings=7
  else:
   mesh=CylinderMesh.new()
   mesh.radial_segments=16
   mesh.height=1
   mesh.bottom_radius=0.5
   mesh.top_radius=0.5*taper
  cache[key]=mesh
 var a=MeshInstance3D.new()
 a.mesh=cache[key]
 a.material_override=m
 parent.add_child(a)
 a.position=p
 a.scale=s
 return a
func beam(parent,a,b,w,m):
 var v=b-a
 var n=shape(parent,(a+b)*0.5,Vector3(w,v.length(),w),m)
 n.quaternion=Quaternion(Vector3.UP,v.normalized())
 return n
func lamp(parent,p):
 shape(parent,p,Vector3(0.46,0.28,0.46),black,2,1.45)
 var f=shape(parent,p+Vector3.UP*0.33,Vector3(0.24,0.6,0.25),flame,2,0.04)
 torches.append(f)
func tower(parent,x,z,h,r):
 var n=node(parent,Vector3(x,0,z))
 shape(n,Vector3(0,h/2,0),Vector3(r*2,h,r*2),stone,2,0.86)
 for y in [0.3,h*0.5,h-0.6,h]:
  shape(n,Vector3(0,y,0),Vector3(2.07*r,0.28,2.07*r),night,2)
 for i in 10:
  var wall=node(n,Vector3.ZERO)
  wall.rotation.y=i*TAU/10
  shape(wall,Vector3(0,h+0.36,r*0.92),Vector3(r*0.37,0.75,0.44),stone)
  if i in [0,1,2,8,9]:
   shape(wall,Vector3(0,h-1.6,r*0.91),Vector3(0.17,0.84,0.14),flame)
 shape(n,Vector3(0,h+1.55,0),Vector3(1.85*r,3.5,1.85*r),roof,2,0.02)
 shape(n,Vector3(0,h+3.4,0),Vector3(0.16,1.2,0.16),brass,2,0.05)
func _ready():
 stone=mat("e4d8cb",preload("res://mat0.webp"))
 road=mat("fff0df",preload("res://mat1.webp"))
 oak=mat("ffffff",preload("res://mat2.webp"))
 cloth=mat("ffffff",preload("res://mat3.webp"))
 brass=mat("ffbb53",null,0.48)
 steel=mat("b2c4da",null,0.58)
 black=mat("34292b",null,0.25)
 red=mat("be2630")
 roof=mat("36405b",null,0.27)
 night=mat("716457")
 leather=mat("663525")
 water=mat("216377")
 flame=mat("ffae28")
 flame.emission_enabled=true
 flame.emission=Color("ff550c")
 flame.emission_energy_multiplier=2.1
 add_child(cam)
 cam.fov=71
 cam.current=true
 cam.position=Vector3(0,5.1,11.4)
 cam.rotation_degrees.x=-17
 var env=Environment.new()
 env.background_mode=Environment.BG_COLOR
 env.background_color=Color("ffbf8a")
 env.ambient_light_source=Environment.AMBIENT_SOURCE_COLOR
 env.ambient_light_color=Color("c0ceef")
 env.ambient_light_energy=0.68
 cam.environment=env
 var sun=DirectionalLight3D.new()
 add_child(sun)
 sun.rotation_degrees=Vector3(-48,-53,0)
 sun.light_color=Color("ffdaa4")
 sun.light_energy=1.6
 sun.shadow_enabled=true
 sun.directional_shadow_max_distance=41
 sun.directional_shadow_mode=DirectionalLight3D.SHADOW_ORTHOGONAL
 var sky=mat("ffffff",preload("res://alps.webp"))
 sky.shading_mode=BaseMaterial3D.SHADING_MODE_UNSHADED
 clouds=shape(self,Vector3(0,2,-55),Vector3(88,74,0.1),sky)
 clouds.cast_shadow=GeometryInstance3D.SHADOW_CASTING_SETTING_OFF
 shape(self,Vector3(0,-2.2,-2),Vector3(100,0.2,100),water)
 for j in range(-3,3):
  var z=5*j+1.5
  shape(self,Vector3(0,-0.51,z),Vector3(9,1,5.01),road)
  for side in [-1,1]:
   var x=4.52*side
   shape(self,Vector3(x,0.17,z),Vector3(0.52,0.65,5.03),stone)
   shape(self,Vector3(x,0.52,z),Vector3(0.62,0.12,5.04),night)
   shape(self,Vector3(x,0,z),Vector3(0.84,2.8,0.84),stone)
   shape(self,Vector3(x,1.4,z),Vector3(0.98,0.17,0.98),night)
   lamp(self,Vector3(x,1.64,z))
 fort=node(self,Vector3(0,0,-13.9))
 shape(fort,Vector3(0,2.45,-2.2),Vector3(27,5,4),stone)
 for side in [-1,1]:
  tower(fort,side*4.5,0,7.3,1.97)
  tower(fort,side*8.2,-3,9.2,1.8)
  tower(fort,side*2.4,-4,10.1,1.45)
  shape(fort,Vector3(side*4.5,4.0,1.86),Vector3(1.2,3.4,0.11),red)
  shape(fort,Vector3(side*4.5,4.3,1.96),Vector3(0.62,0.62,0.08),brass).rotation.z=PI/4
  lamp(fort,Vector3(side*2.38,1.7,1.1))
 tower(fort,0,-6,12,1.7)
 for i in 15:
  shape(fort,Vector3(i*0.96-6.72,5.2,-0.4),Vector3(0.63,0.9,0.8),stone)
 gate=node(fort,Vector3.ZERO)
 shape(gate,Vector3(0,1.7,0),Vector3(3.4,3.42,0.51),oak)
 for i in 11:
  var ang=PI*i/10
  shape(fort,Vector3(2*cos(ang),2.15+2*sin(ang),0.29),Vector3(0.6,0.66,0.62),night).rotation.z=ang
 for x in [-2,2]:shape(fort,Vector3(x,1,0.29),Vector3(0.59,2.1,0.64),night)
 for j in 9:shape(gate,Vector3((j-4)*0.36,1.6,0.32),Vector3(0.09,3.2,0.12),black)
 for y in [0.32,1.5,2.8]:shape(gate,Vector3(0,y,0.4),Vector3(3.42,0.13,0.12),brass)
 var post=node(self,Vector3(-5.8,0,-4.1))
 shape(post,Vector3.ZERO,Vector3(3,3,3),stone,2)
 shape(post,Vector3(0,2.65,0),Vector3(0.09,4.1,0.09),brass,2)
 flag=shape(post,Vector3(0.88,4.13,0),Vector3(1.7,1,0.09),brass)
 for i in 14:
  var n=shape(fort,Vector3.ZERO,Vector3.ONE,black,1)
  smokes.append(n)
func ground(p):
 return Vector3((p.x-270)*0.0405,0,(p.y-450)*0.045)
func screen(p):
 return cam.unproject_position(ground(p)+Vector3.UP*1.5)
func siege(root,team):
 var w=[]
 var a=node(root,Vector3(0,1.35,0))
 for i in [-1,1]:
  shape(root,Vector3(i*0.56,0.52,0),Vector3(0.21,0.27,2.17),oak)
  for j in [-1,1]:
   beam(root,Vector3(i*0.54,0.57,j*0.85),Vector3(i*0.54,1.42,0),0.16,oak)
   var hub=node(root,Vector3(i*0.79,0.47,j*0.71))
   w.append(hub)
   for l in 6:
    var q=node(hub,Vector3.ZERO)
    q.rotation.x=l*PI/6
    shape(q,Vector3.ZERO,Vector3(0.08,0.86,0.07),oak)
   var tire=MeshInstance3D.new()
   var ring=TorusMesh.new()
   ring.inner_radius=0.34
   ring.outer_radius=0.46
   ring.rings=20
   ring.ring_segments=8
   tire.mesh=ring
   tire.material_override=black
   hub.add_child(tire)
   tire.rotation.z=PI/2
   shape(hub,Vector3.ZERO,Vector3(0.24,0.31,0.24),brass,2).rotation.z=PI/2
  shape(root,Vector3(0,0.52,i*0.84),Vector3(1.37,0.2,0.2),oak)
 shape(root,Vector3(0,1.35,0),Vector3(0.22,1.58,0.22),brass,2).rotation.z=PI/2
 shape(root,Vector3(0,0.61,0.96),Vector3(0.69,0.52,0.05),team)
 shape(a,Vector3(0,0,0.23),Vector3(0.18,0.19,2.18),oak)
 shape(a,Vector3(0,0,1.26),Vector3(0.56,0.17,0.56),brass,2,1.28)
 shape(a,Vector3(0,0,-0.75),Vector3(0.53,0.5,0.46),black)
 return {"w":w,"arm":a,"ball":shape(a,Vector3(0,0.21,1.26),Vector3.ONE*0.49,night,1)}
func bone(sk,label,p):
 var idx=sk.get_bone_count()
 sk.add_bone(label)
 sk.set_bone_rest(idx,Transform3D(Basis.IDENTITY,p))
 sk.set_bone_pose_position(idx,p)
 var attach=BoneAttachment3D.new()
 sk.add_child(attach)
 attach.bone_idx=idx
 return attach
func man(root,team,k):
 var body=node(root,Vector3.ZERO)
 var sk=Skeleton3D.new()
 body.add_child(sk)
 var legs=[]
 if k==3:
  body.position.y=0.82
  shape(root,Vector3(0,1.02,0),Vector3(0.86,0.9,1.95),leather,1)
  shape(root,Vector3(0,1.43,-0.79),Vector3(0.52,1.11,0.56),leather,1).rotation.x=-0.42
  shape(root,Vector3(0,1.77,-1.13),Vector3(0.43,0.5,0.89),leather,1).rotation.x=-0.46
  shape(root,Vector3(0,0.85,0.96),Vector3(0.18,0.91,0.19),black,1).rotation.x=-0.32
  for s in [-1,1]:
   shape(root,Vector3(s*0.13,2.05,-1),Vector3(0.11,0.31,0.13),leather,2,0.08)
   for j in [-1,1]:
    var l=node(root,Vector3(s*0.25,0.97,j*0.61))
    shape(l,Vector3(0,-0.44,0),Vector3(0.19,0.89,0.21),leather,2,1.5)
    shape(l,Vector3(0,-0.9,0),Vector3(0.22,0.17,0.25),black)
    legs.append(l)
 shape(body,Vector3(0,1.2,0),Vector3(0.64,0.75,0.44),steel,1)
 shape(body,Vector3(0,0.97,0),Vector3(0.53,0.19,0.46),brass,2)
 shape(body,Vector3(0,0.85,0),Vector3(0.65,0.24,0.52),team,2,0.78)
 for i in [-1,1]:
  var leg=bone(sk,"leg"+str(i),Vector3(i*0.15,0.87,0))
  shape(leg,Vector3(0,-0.22,0),Vector3(0.22,0.46,0.25),black,2)
  shape(leg,Vector3(0,-0.42,-0.08),Vector3(0.23,0.22,0.21),brass,1)
  shape(leg,Vector3(0,-0.6,0),Vector3(0.17,0.37,0.21),steel,2,1.35)
  shape(leg,Vector3(0,-0.78,-0.055),Vector3(0.22,0.18,0.37),leather,1)
  var arm=bone(sk,"arm"+str(i),Vector3(i*0.33,1.42,0))
  shape(arm,Vector3(0,-0.23,0),Vector3(0.19,0.46,0.22),steel,2)
  shape(arm,Vector3(0,0,0),Vector3(0.38,0.31,0.44),brass,1)
  shape(arm,Vector3(0,0.05,0),Vector3(0.36,0.31,0.41),steel,1)
  beam(arm,Vector3(0,-0.41,0),Vector3(0,-0.55,-0.29),0.17,black)
  var hand=node(arm,Vector3(0,-0.55,-0.29))
  shape(hand,Vector3.ZERO,Vector3.ONE*0.2,brass,1)
  if i==1 and k!=2:
   shape(hand,Vector3(0,0,-0.15),Vector3(0.36,0.07,0.07),brass)
   shape(hand,Vector3(0,0,-0.68),Vector3(0.115,1.1,0.075),steel,2,0.08).rotation.x=-PI/2
  if i==-1 and k==1:
   shape(hand,Vector3(0,0,-0.17),Vector3(0.86,1,0.16),brass,1)
   shape(hand,Vector3(0,0,-0.21),Vector3(0.78,0.93,0.16),team,1)
  if i==-1 and k==2:
   for j in [-1,1]:
    beam(hand,Vector3.ZERO,Vector3(0,0.42*j,-0.05),0.061,brass)
    beam(hand,Vector3(0,0.42*j,-0.05),Vector3(0,0.85*j,0.23),0.05,oak)
    beam(hand,Vector3(0,0.85*j,0.23),Vector3(0,0,0.5),0.013,steel)
 shape(body,Vector3(0,1.69,0),Vector3(0.44,0.5,0.46),steel if k!=2 else team,1)
 shape(body,Vector3(0,1.68,0),Vector3(0.46,0.08,0.48),brass,2)
 shape(body,Vector3(0,1.72,-0.21),Vector3(0.33,0.07,0.08),black)
 if k!=2:shape(body,Vector3(0,1.96,0.12),Vector3(0.16,0.36,0.51),team,1).rotation.x=0.55
 var cape=node(body,Vector3(0,1.48,0.23))
 shape(cape,Vector3(0,-0.57,0),Vector3(0.72,1.14,0.085),team,2,0.73)
 shape(cape,Vector3(0,-1.12,0),Vector3(0.72,0.055,0.096),brass)
 shape(cape,Vector3(0,-0.36,0.06),Vector3(0.2,0.2,0.025),brass).rotation.z=PI/4
 return {"sk":sk,"cape":cape,"legs":legs}
func animate(a,r):
 var k=a.k
 var cycle=a.step*0.18
 var step=sin(cycle)*a.stride
 var attack=sin(PI*a.swing/0.46)
 if k==4:
  for w in r.w:w.rotation.x=-a.step*0.045/0.46
  var age=2.2-a.cool if a.action>0 else 0.0
  r.arm.rotation.x=-0.35-1.88*(smoothstep(0.18,0.52,age)-smoothstep(0.79,1.61,age))
  r.ball.visible=age<0.47 or age>1.68
  return
 var sk=r.sk
 for j in 2:
  var s=2*j-1
  sk.set_bone_pose_rotation(j*2,Quaternion(Vector3.RIGHT,-s*step*0.49 if k!=3 else 0.38))
  var turn=0.26+s*step*0.38
  if k==2:turn=0.56+attack*(0.62 if j==0 else -0.68)
  elif j==1:turn+=attack*1.58
  sk.set_bone_pose_rotation(j*2+1,Quaternion(Vector3.RIGHT,turn))
 r.cape.rotation.x=-0.26-0.37*a.stride-0.08*sin(clock*6+a.lane)
 for i in r.legs.size():r.legs[i].rotation.x=step*(0.49 if i in [0,3] else -0.49)
func sync(game,dt):
 clock=game.t
 var kept={}
 var front=486.0
 for a in game.units:
  if not a.has("actor"):
   var root=node(self,Vector3.ZERO)
   var team=cloth if a.side==1 else red
   var rig=siege(root,team) if a.k==4 else man(root,team,a.k)
   a.actor=root
   actors[root]=rig
  var n=a.actor
  n.position=ground(a.pos)
  n.rotation.y=atan2(-a.face.x,-a.face.y)
  if a.side==1:front=minf(front,a.pos.y)
  animate(a,actors[n])
  kept[n]=true
 for n in actors.keys():
  if not kept.has(n):
   n.queue_free()
   actors.erase(n)
 var idx=0
 for o in game.shots:
  if o.age<0 or o.dur<0.1:continue
  if idx>=arrowpool.size():
   var n=node(self,Vector3.ZERO)
   shape(n,Vector3.ZERO,Vector3.ONE*0.46,black,1)
   shape(n,Vector3.ZERO,Vector3(0.05,0.05,1.05),flame)
   arrowpool.append(n)
  var obj=arrowpool[idx]
  idx+=1
  obj.visible=true
  obj.get_child(0).visible=o.k==4
  obj.get_child(1).visible=o.k==2
  if not o.has("origin"):
   o.origin=ground(o.from)+Vector3.UP*(2.05 if o.k==4 else 1.34)
   if o.k==4 and o.a.has("actor") and is_instance_valid(o.a.actor) and actors.has(o.a.actor):
    o.origin=actors[o.a.actor].ball.global_position
   var end=ground(o.dst)+Vector3.UP*1.1
   o.gravity=Vector3.DOWN*(32.0 if o.k==4 else 9.81)
   o.v0=(end-o.origin-0.5*o.gravity*o.dur*o.dur)/o.dur
  obj.position=o.origin+o.v0*o.age+0.5*o.gravity*o.age*o.age
  obj.look_at(obj.position+o.v0+o.gravity*o.age)
 for j in range(idx,arrowpool.size()):arrowpool[j].visible=false
 var own=game.forts[1].side
 flag.material_override=cloth if own==1 else (red if own==-1 else brass)
 flag.rotation.y=0.17*sin(clock*3)
 for j in torches.size():torches[j].scale.y=0.64+0.19*sin(clock*10+j*8)
 var hp=game.forts[0].hp
 gate.rotation.x=-1.47*smoothstep(0.0,0.95,1.25-game.victory_delay) if hp==0 else 0.0
 for i in smokes.size():
  var n=smokes[i]
  n.visible=hp<100
  var u=fposmod(clock*0.46+i*0.274,1)
  n.position=Vector3(2.05*(1 if i%2 else -1)+u*0.7,1+u*4,1.1)
  n.scale=Vector3.ONE*(0.64+u)*(1-u)
  n.material_override=flame if u<0.4 else black
 var nearest=front
 for a in game.units:nearest=maxf(nearest,a.pos.y)
 var shift=clampf((486-nearest)*0.028,-1,5)
 cam.position.z=lerpf(cam.position.z,11.4-shift,minf(1,dt*1.9))
 cam.position.x=sin(clock*0.42)*0.21+(0.056*sin(clock*125) if game.stun>0 else 0.0)

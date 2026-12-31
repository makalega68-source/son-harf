"""Generates indexed 3-D model pieces for the Godot project. Python + numpy."""
import numpy as np,struct,math
from pathlib import Path
from math import sin,cos,pi
V=np.array
parts={}
def part(name):
 global surfaces
 surfaces=parts.setdefault(name,[])
def grid(x,m,uv=None,flip=1,closed=False):
 v=np.array(x,dtype=float)
 h,w,_=v.shape
 n=np.cross(np.gradient(v,axis=1),np.gradient(v,axis=0))*flip
 if closed:n[:,0]=n[:,-1]=(n[:,0]+n[:,-1])/2
 n=n/np.maximum(1e-12,np.linalg.norm(n,axis=2,keepdims=True))
 if uv is None:uv=np.stack(np.meshgrid(np.linspace(0,1,w),np.linspace(0,1,h)),axis=-1)
 index=np.arange(h*w).reshape(h,w)[:-1,:-1].flatten()[:,None]+np.array([0,w,1,w,w+1,1])[None,:]
 if flip<0:index=index[:,::-1]
 surfaces.append((v,n,uv,np.ones_like(uv)*[m,0],index.flatten()))
def norm(v):return np.array(v)/(np.linalg.norm(v)+1e-12)
def axis(d):
 a=norm(d); b=norm(np.cross(a,[0,0,1] if abs(a[2])<.95 else [1,0,0])); c=np.cross(b,a)
 return np.stack([b,a,c])
def ring(m,p,rows,N=16,rot=None,rib=0,shift=0):
 a=np.linspace(-pi,pi,N+1)[None,:]+shift
 y,w,z,bias=V([(r[0],r[1],r[2] if len(r)>2 else r[1],r[3] if len(r)>3 else 0) for r in rows]).T[:,:,None]
 r=1+rib*np.cos(8*a)
 obj=np.stack([np.sin(a)*w*r,y+a*0,np.cos(a)*z*r+bias],axis=-1)
 grid((obj@rot if rot is not None else obj)+p,m,closed=True)
def ball(m,p,size,N=12,L=7,rot=None):
 x,y,z=np.broadcast_to(size,(3,))
 ring(m,p,[(sin(u)*y,x*cos(u),z*cos(u)) for u in np.linspace(-1.565,1.565,L)],N,rot)
def rod(m,p,q,r,s=None,N=10):
 length=np.linalg.norm(V(q)-p)
 s=s if s!=None else r
 ring(m,p,[(0,.0001),(0,r),(.02*length,r),(.98*length,s),(length,s),(length,.0001)],N,axis(V(q)-p))
def box(m,c,size,rot=None):
 for k in range(3):
  for side in [-1,1]:
   pts=np.roll(np.array([[[a,b,side] for a in [-1,1]] for b in [-1,1]]),k,axis=-1)*size*.5
   grid((pts@rot if rot is not None else pts)+c,m,flip=side)
def beam(m,p,q,w,d=None):
 box(m,(V(p)+q)*.5,[w,np.linalg.norm(V(q)-p),w if d is None else d],axis(V(q)-p))
def tube(m,points,sizes,N=8):
 out=[]
 for q,d,r in zip(points,np.gradient(V(points),axis=0),sizes):
  a=np.linspace(-pi,pi,N+1)
  out.append(np.stack([np.sin(a)*r,0*a,np.cos(a)*r],axis=-1)@axis(d)+q)
 grid(out,m,closed=True)
def torus(m,p,r,t,facing=(1,0,0),N=40,M=8):
 ring(m,p,[(sin(a)*t,r+cos(a)*t) for a in np.linspace(0,2*pi,M+1)],N,axis(facing))
iron,gold,etched,hide,dark,silk,crest,wood,edge,coal,white,cord,red,cape,flag,fire,velvet=range(17)
part('torso')
# Waist, skirt of articulated lames and breastplate
ring(dark,(0,0,0),[(-.17,.205,.139),(.25,.166,.128),(.53,.26,.175),(.68,.15,.13)],20)
for i in range(4):
 y=-.151+.065*i;w=.277-.014*i
 ring(iron,(0,y,0),[(0,w,.19),(.013,w,.19),(.079,w-.023,.17)],24,rib=.025)
 ring(gold,(0,y,0),[(0,w+.003,.194),(.01,w+.003,.194)],24,rib=.025)
ring(hide,(0,0,0),[(.078,.235,.184),(.155,.225,.17)],24)
box(etched,(0,.12,-.187),(.135,.091,.022))
for y in [.078,.146]:ring(gold,(0,0,0),[(y,.235,.185),(y+.009,.237,.185)],24)
ring(iron,(0,0,0),[(.154,.221,.17),(.2,.22,.168),(.365,.268,.201,-.013),(.475,.292,.201,-.012),(.545,.295,.171),(.611,.203,.138),(.636,.12,.122)],32,rib=.016)
for i in [-1,1]:
 tube(gold,[(i*.18,.52,-.148),(i*.14,.457,-.192),(0,.32,-.21)],[.025,.019,.011])
 for y in [.2,.246,.292]:
  ring(gold,(0,y,0),[(0,.225+(y-.2)*.25,.177+(y-.2)*.215,-.01),(.011,.23+(y-.2)*.25,.18+(y-.2)*.215,-.01)],24)
 ball(etched,(.205*i,.589,-.122),(.053,.05,.027))
ring(etched,(0,0,0),[(.555,.268,.182),(.58,.237,.17),(.629,.15,.14),(.655,.142,.139)],24)
for y,w in [(.55,.268),(.637,.15)]:ring(gold,(0,y,0),[(0,w,.188 if w>.2 else .14),(.014,w,.187 if w>.2 else .14)],24)
part('helm')
# Sallet, visor, occipital lames, comb and rivets
ring(dark,(0,0,0),[(-.16,.11,.107),(-.13,.146,.14),(.063,.151,.171),(.143,.076,.087)],24)
ring(iron,(0,0,0),[(.026,.172,.196),(.057,.171,.191),(.106,.148,.166),(.161,.11,.121),(.187,.06,.072),(.194,.006,.01)],32,rib=.017)
ring(etched,(0,0,0),[(.016,.175,.202),(.049,.173,.197)],32)
ring(gold,(0,0,0),[(.011,.177,.207),(.022,.178,.21)],32)
ring(iron,(0,0,0),[(-.157,.12,.139,-.031),(-.117,.151,.175,-.032),(-.07,.16,.202,-.023),(-.021,.168,.21,-.014)],32)
ring(gold,(0,0,0),[(-.032,.17,.208,-.015),(-.02,.172,.213,-.014)],32)
for i in [-1,1]:
 ball(etched,(.158*i,-.024,0),(.025,.071,.08))
 ball(gold,(.18*i,-.027,0),(.013,.024,.027),10,5)
 for j in range(4):
  x=(.032+j*.026)*i
  rod(dark,(x,-.055,-.223+x*x*4),(x,-.103,-.213+x*x*4),.007,N=6)
for y in [-.048,-.1,-.15]:
 ring(iron,(0,y,.035),[(-.024,.16,.175),(.05,.147,.154)],24)
 ring(gold,(0,y,.035),[(-.026,.163,.177),(-.017,.162,.176)],24)
tube(gold,[(0,-.12,-.209),(0,-.019,-.228),(0,.07,-.187),(0,.163,-.128),(0,.2,0),(0,.15,.14),(0,.025,.207)],[.01,.014,.02,.017,.019,.018,.011])
rod(etched,(0,.18,.012),(0,.253,.035),.034,.042,12)
part('plume')
for j in range(7):
 x=(j-3)*.017
 tube(silk if j%3 else velvet,[(0,.24,.02),(x*.38,.33,.05),(x,.37-abs(x),.119),(x,.363-abs(x),.22),(x*.88,.29-abs(x),.32),(x*.94,.15+j*.008,.387),(x*.65,.09+j*.003,.37)],[.013,.024,.031,.029,.021,.014,.001])
part('hood')
ring(velvet,(0,0,0),[(-.168,.212,.203),(-.104,.18,.184),(.039,.173,.205),(.173,.143,.156,.04),(.243,.05,.095,.137),(.187,.028,.041,.23)],28,rib=.05)
part('cloak')
grid([[((u-.5)*(.57+.44*t),-1.114*t+.048*t*cos(pi*2*u),.077+.21*t+(.023+.044*t)*cos(8*pi*u+.35*t)+.03*sin(4*pi*u+3*t)) for u in np.linspace(0,1,33)] for t in np.linspace(0,1,25)],cape,flip=-1)
part('upper')
ring(dark,(0,0,0),[(-.326,.084),(-.09,.097),(.018,.105)],16)
for j in range(3):
 y=-.238+j*.063; w=.109+j*.011
 ring(iron,(0,y,0),[(0,w,w*1.16),(.014,w,w*1.16),(.08,w-.008,w*1.08)],20)
 ring(gold,(0,y,0),[(0,w+.003,w*1.17),(.012,w+.004,w*1.18)],20)
ring(etched,(0,0,0),[(-.09,.155,.195),(-.02,.16,.198),(.05,.152,.181),(.097,.119,.139),(.126,.06,.08),(.134,.001,.001)],24)
for y,r in [(-.1,.16),(-.06,.161),(.061,.145)]:
 ring(gold,(0,y,0),[(0,r,r*1.245),(.014,r,r*1.245)],24)
for i in range(10):ball(gold,(.163*sin(i*pi/5),-.08,.198*cos(i*pi/5)),.012,6,4)
part('fore')
ball(iron,(0,0,0),(.094,.096,.10))
ring(iron,(0,0,0),[(-.29,.062),(-.09,.088),(-.044,.092)],18,rib=.027)
for y,r in [(-.27,.072),(-.24,.071),(-.10,.092),(-.05,.096)]:
 ring(etched,(0,y,0),[(0,r),(.024,r+.008)],18)
ball(hide,(0,-.32,-.015),(.07,.092,.078))
for j in range(4):ball(iron,(0,-.274-.029*j,-.035),(.074,.02,.067),8,5)
part('thigh')
ring(dark,(0,0,0),[(-.48,.092,.098),(-.155,.107,.117),(.028,.079,.088)])
ring(iron,(0,0,0),[(-.381,.102,.121),(-.17,.122,.143)])
for y in [-.356,-.336]:ring(gold,(0,y,0),[(0,.108,.126),(.014,.109,.127)])
part('shin')
ball(etched,(0,0,-.04),(.117,.118,.119))
ring(iron,(0,0,0),[(-.38,.07,.079),(-.28,.069,.073),(-.163,.093,.124,.015),(-.071,.091,.101)],20,rib=.029)
for y,r in [(-.344,.076),(-.302,.078),(-.113,.098),(-.072,.098)]:ring(gold,(0,y,0),[(0,r,r*1.22),(.016,r+.002,r*1.23)],18)
ball(hide,(0,-.398,-.044),(.096,.09,.169))
ball(dark,(0,-.46,-.06),(.101,.034,.191))
for j in range(4):ball(iron,(0,-.401-j*.01,-.06-j*.042),(.092,.067-j*.005,.065),10,5)
part('blade')
rod(hide,(0,0,.155),(0,0,-.12),.023)
ball(etched,(0,0,.164),.045)
beam(gold,(-.175,0,-.104),(.175,0,-.104),.038)
for s in [-1,1]:ball(etched,(s*.172,0,-.1),.037,8,5)
ring(edge,(0,0,-.103),[(0,.05,.021),(.18,.052,.018),(.89,.038,.012),(1.055,.001,.001)],4,axis([0,0,-1]))
part('shield')
for w,h,z,m in [(.425,.54,0,gold),(.393,.50,-.024,crest),(.393,.50,.021,hide)]:
 grid([[(u*w*(1-.77*t**4),h*(1-2*t-.1*abs(u)*(1-t)),z+.113*u*u) for u in np.linspace(-1,1,17)] for t in np.linspace(0,1,18)],m)
for i in [-1,1]:
 rod(iron,(i*.068,-.16,.054),(i*.068,.161,.054),.027,N=8)
 for j in [-1,1]:ball(gold,(i*.267,.28*j,.069),.024,8,5)
part('bow')
for i in [-1,1]:
 tube(etched,[(0,0,0),(0,i*.18,-.02),(0,.41*i,.02),(0,.58*i,.124),(0,.707*i,.219),(0,.79*i,.202)],[.026,.032,.029,.021,.015,.008])
 rod(cord,(0,.76*i,.213),(0,0,.45),.005,N=5)
part('quiver')
rod(hide,(0,0,0),(0,.52,0),.079,.103)
for y in [.035,.441,.494]:rod(gold,(0,y,0),(0,y+.022,0),.107)
for a in range(7):
 p=(.066*cos(a*1.7),.47,.066*sin(a*1.7))
 d=.24+sin(a*2)*.057
 rod(wood,p,V(p)+[0,d,0],.01,N=6)
 rod(white,V(p)+[0,d-.096,0],V(p)+[0,d,0],.016,.025,6)
part('arrow')
rod(wood,(0,0,.55),(0,0,-.51),.017,N=8)
rod(edge,(0,0,-.49),(0,0,-.658),.061,.001,6)
for a in range(3):
 beam(white,(0,0,.278),(.044*cos(a*2.094),.044*sin(a*2.094),.549),.032,.015)
part('steed')
ball(hide,(0,1.27,-.06),(.379,.406,.964),22,12)
for s in [-1,1]:
 for j in [-1,1]:ball(hide,(s*.178,1.232,.61*j),(.218,.421,.378))
tube(hide,[(0,1.22,-.51),(0,1.43,-.724),(0,1.875,-.94),(0,2.059,-1.04)], [.358,.317,.232,.16],18)
tube(hide,[(0,2.05,-1.004),(0,2.006,-1.14),(0,1.876,-1.292),(0,1.656,-1.51),(0,1.61,-1.532)],[.153,.199,.154,.112,.064],18)
tube(dark,[(0,1.43,-.395),(0,1.72,-.65),(0,2.038,-.823),(0,2.165,-1.096),(0,2.027,-1.365)],[.083,.118,.112,.07,.014])
for s in [-1,1]:
 rod(hide,(s*.109,2.135,-1.01),(s*.123,2.331,-1),.062,.003)
 ball(dark,(s*.154,1.99,-1.242),.041)
 ball(edge,(s*.181,2.002,-1.26),.012)
 ball(etched,(s*.16,1.913,-1.22),.057)
 tube(gold,[(s*.155,2.11,-1.102),(s*.184,1.941,-1.19),(s*.125,1.658,-1.46)],[.023,.029,.023])
 tube(dark,[(s*.13,1.687,-1.435),(s*.264,1.55,-1),(s*.34,1.64,-.642),(s*.27,1.96,-.43)],[.017]*4)
 grid([[(s*(.42-.254*t**6),1.54-u*.694,.38+.46*t) for t in np.linspace(-1,1,13)] for u in np.linspace(0,1,5)],crest)
ball(dark,(0,1.585,0),(.435,.117,.52))
for j in [-1,1]:ball(etched,(0,1.64,.375*j),(.401,.12,.128))
part('tail')
tube(dark,[(0,0,0),(0,-.134,.11),(0,-.522,.235),(0,-1,.281),(0,-1.26,.344)],[.073,.125,.104,.08,.006])
part('hock')
ring(hide,(0,0,0),[(-.641,.077),(-.54,.071),(-.32,.11),(-.11,.17),(0,.154)],14)
ball(dark,(0,-.594,0),(.091,.127,.085))
part('hoof')
tube(hide,[(0,0,0),(0,-.32,.04),(0,-.418,.069),(0,-.483,0)],[.068,.048,.071,.073])
ring(dark,(0,-.554,-.021),[(-.056,.104,.133),(.012,.089,.099),(.061,.062,.066)])
ring(gold,(0,-.554,-.021),[(-.044,.104,.133),(-.022,.099,.126)])
part('engine')
# oak carriage, winding axle, trestle cheeks, twisted cord, bracing, studs
for side in [-1,1]:
 x=side*.538
 box(wood,(x,.493,0),(.179,.216,2.355))
 for j in [-1,1]:
  z=j*.816
  box(iron,(x,.493,1.098*j),(.196,.228,.16))
  beam(wood,(x,.517,z),(x,1.545,0),.178,.161)
  beam(iron,(x,.55,z),(x,.733,z*.803),.195,.185)
  beam(gold,(x,.575,z*.99),(x,.619,z*.94),.212,.19)
  rod(gold,(x,.519,z),(x+side*.13,.519,z),.044)
  tube(cord,[(x,.567,z),(x*.715,.882,z*.62),(x*.236,1.465,.024*j)],[.017]*3)
 box(iron,(x,1.483,0),(.211,.305,.29))
 for z in [-.11,.11]:rod(gold,(x,1.429,z),(x+side*.121,1.429,z),.029)
 for z in [-.884,0,.884]:
  box(wood,(0,.446,z),(.995,.176,.229))
  rod(iron,(-.831,.442,z),(.831,.442,z),.071)
rod(iron,(-.773,1.473,0),(.773,1.473,0),.12)
for i in [-1,1]:
 for j in range(8):rod(cord,(i*(.173+j*.04),1.473,0),(i*(.21+j*.04),1.473,0),.16+.012*sin(j))
 rod(etched,(i*.635,1.473,0),(i*.762,1.473,0),.157)
 rod(gold,(i*.72,1.473,0),(i*.767,1.473,0),.097,N=8)
rod(wood,(-.522,.715,.854),(.522,.715,.854),.096)
for j in range(18):rod(cord,(-.343+j*.039,.715,.854),(-.3+j*.039,.715,.854),.119+.004*sin(j))
for w,z,m in [(.347,1.175,gold),(.319,1.188,crest)]:
 grid([[(u*w,.92-t*.662+.165*t**3*abs(u),z-.081*u*u) for u in np.linspace(-1,1,15)] for t in np.linspace(0,1,8)],m,flip=-1)
part('wheel')
torus(wood,(0,0,0),.374,.084,N=32)
torus(iron,(0,0,0),.432,.042,N=32)
torus(gold,(.068,0,0),.401,.014,N=32,M=5)
for i in range(10):
 a=i*pi/5
 beam(wood,(0,0,0),(0,.377*cos(a),.377*sin(a)),.062)
 ball(gold,(.085,.362*cos(a),.362*sin(a)),.024,6,4)
rod(iron,(-.121,0,0),(.126,0,0),.153,N=20)
rod(etched,(.122,0,0),(.158,0,0),.128,N=18)
rod(gold,(.158,0,0),(.191,0,0),.075,N=8)
part('lever')
box(wood,(0,0,.205),(.193,.206,2.214))
for z in [-.73,-.321,.26,.89,1.13]:
 box(iron,(0,0,z),(.213,.223,.102))
 box(gold,(0,0,z),(.217,.229,.032))
box(iron,(0,0,-.794),(.414,.46,.408))
ring(iron,(0,0,1.29),[(0,.146),(.072,.234),(.18,.353),(.234,.36),(.234,.299),(.125,.182),(.095,.001)],28)
ring(etched,(0,0,1.29),[(.142,.322),(.187,.368),(.222,.368)],28)
part('rock')
ball(fire,(0,0,0),.277,30,16)
part('standard')
rod(wood,(0,0,0),(0,3.18,0),.045,.034)
for y in [.02,.34,1.966,2.916,3.056]:rod(gold,(0,y,0),(0,y+.097,0),.068,.06)
rod(etched,(0,3.125,0),(0,3.424,0),.091,.001)
rod(gold,(-.086,3.027,0),(1.146,3.027,0),.032)
ball(gold,(1.146,3.027,0),.059)
grid([[(u*1.036+.043,2.985-t*1.394+.15*t**4*abs(u-.5)*2,.06*sin(u*pi*4+t*2)) for u in np.linspace(0,1,22)] for t in np.linspace(0,1,21)],flag,flip=-1)
with (Path(__file__).parent/'game'/'court.meshbin').open('wb') as f:
 for name,surfs in parts.items():
  count=0;idx=[]
  for v,n,uv,mat,ii in surfs:
   idx+=list(ii+count);count+=v.shape[0]*v.shape[1]
  f.write(struct.pack('<III',len(name),count,len(idx)))
  f.write(name.encode())
  for j in range(4):f.write(b''.join(row[j].astype('<f4').tobytes() for row in surfs))
  f.write(np.asarray(idx,dtype='<i4').tobytes())
print(len(parts),'parts')

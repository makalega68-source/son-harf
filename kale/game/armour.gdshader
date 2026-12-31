shader_type spatial;
render_mode unshaded, cull_disabled;
uniform sampler2D heraldry : source_color, filter_linear_mipmap_anisotropic, repeat_disable;
uniform sampler2D oak : source_color, filter_linear_mipmap, repeat_enable;
uniform float side;
uniform float age;
varying vec3 wp;
varying vec3 wn;
varying flat int kind;
void vertex() {
 kind=int(UV2.x+.5);
 float t=age*5.4+MODEL_MATRIX[3].x*1.47;
 if(kind==15){VERTEX*=1.+.062*sin(VERTEX.x*32.+2.)*cos(VERTEX.y*27.)+.034*cos(VERTEX.z*51.);}
 if(kind==13){
  float s=UV.y;
  float a=UV.x*6.283 + s*3.0-t;
  VERTEX.x+=s*s*(.143+.088*sin(s*3.1-t));
  VERTEX.z+=s*s*(.14+.105*sin(a));
  VERTEX.y+=s*s*(.079+.047*sin(a+1.1));
  NORMAL.x-=.58*s*s*cos(a);
 }
 if(kind==14){
  float a=UV.x*8.0+UV.y*2.6-t;
  VERTEX.z+=UV.x*.173*sin(a);
  VERTEX.y+=UV.x*(.065*cos(a)+.015);
  NORMAL.x-=.97*UV.x*cos(a);
 }
 wp=(MODEL_MATRIX*vec4(VERTEX,1.)).xyz;
 wn=MODEL_NORMAL_MATRIX * NORMAL;
}
void fragment(){
 vec3 N=normalize(wn);
 vec3 V=normalize(CAMERA_POSITION_WORLD-wp);
 if(dot(N,V)<0.) N=-N;
 vec3 L=normalize(vec3(-.84,.76,-.49));
 float sun=max(0.,dot(N,L));
 float edge=pow(1.-clamp(dot(V,N),0.,1.),2.);
 vec3 r=reflect(-V,N);
 vec3 key=vec3(1.0,.76,.43);
 vec3 cool=vec3(.39,.55,.76);
 vec2 uv=UV*vec2(.485,.425)+.007;
 vec3 team=side>0.5?vec3(.015,.31,.356):(side<-.5?vec3(.68,.027,.065):vec3(.78,.38,.066));
 vec3 base=vec3(.08,.059,.065);
 float metal=0.;
 if(kind==0 || kind==8 || kind==1 || kind==2){
  bool g=kind==1||kind==2;
  vec3 pat=texture(heraldry,UV*vec2(.477,.524)+vec2(kind==2?.513:.01,.458)).rgb;
  if(kind==2){ base=pat*vec3(.95,.90,.77); }
  else if(g){base=vec3(.96,.616,.21)*(.83+pat.r*.27);}
  else{base=vec3(.373,.395,.422)*(.51+pat.r*.94)*(kind==8?1.48:1.);}
  metal=.96;
 } else if(kind==13||kind==6||kind==14){
  base=texture(heraldry,uv+vec2(side<0.?.5:0.,0.)).rgb;
  if(abs(side)<.5)base=mix(vec3(.59,.385,.166),vec3(1.,.86,.47),base.r);
  metal=base.r>.66 && base.g>.36?.28:.0;
 } else if(kind==3){base=vec3(.275,.117,.062)*(.67+.61*texture(oak,UV).r);}
 else if(kind==5||kind==16){base=team*(kind==5?1.37:.79);}
 else if(kind==7){base=texture(oak,UV*vec2(.8,.39)).rgb*1.33;}
 else if(kind==9){base=vec3(.16,.121,.1);}
 else if(kind==10){base=vec3(.99,.88,.64);}
 else if(kind==11){base=vec3(.67,.41,.221)*(.7+.87*texture(oak,UV).r);}
 vec3 shade=mix(vec3(.442,.35,.30),vec3(.703,.786,.918),N.y*.5+.5);
 vec3 diff=base*(shade+key*sun*.77);
 vec3 env=mix(vec3(.32,.268,.22),vec3(.90,.996,1.20),smoothstep(-.12,.24,r.y));
 env+=.94*key*exp(-22.*abs(r.y+.07))+.63*vec3(.68,.846,1.)*exp(-18.*abs(r.y-.53));
 env+=.178*key*(sin(25.*r.x+7.*r.z)+.36*cos(43.*r.x+r.y*7.))*smoothstep(-.61,.1,r.y);
 env+=1.77*key*pow(max(0.,dot(r,L)),10.);
 env+=vec3(.35,.47,.57)*pow(max(0.,dot(r,normalize(vec3(.5,.6,.26)))),16.);
 vec3 c=mix(diff,base*(env*.89+sun*.61*key+.071),metal);
 c+=pow(max(0.,dot(r,L)),44.)*key*(.29+metal*1.5);
 c+=key*(.16+.48*metal)*edge*max(0.,-N.x+.33);
 c+=cool*edge*max(0.,N.x)*(.23+.21*metal);
 c+=vec3(.19,.066,.012)*max(0.,-N.z);
 c*=mix(.58,1.,smoothstep(.0,.34,wp.y));
 if(kind==15){
  float p=texture(heraldry,UV*.432+vec2(.027,.47)).r+sin(72.*UV.y+2.*sin(51.*UV.x))*.106+cos(74.*UV.x+2.*sin(18.*UV.y))*.094;
  c=vec3(.37,.126,.046)*p+vec3(1.9,.52,.018)*smoothstep(.5,.712,p+.026*sin(age*7.)) + vec3(1.87,.46,.012)*edge;
 }
 ALBEDO=mix(c,vec3(.84,.665,.47),smoothstep(5.,25.,length(CAMERA_POSITION_WORLD-wp))*.19);
}

shader_type spatial;
render_mode cull_disabled, specular_disabled, ambient_light_disabled;
uniform sampler2D art:source_color,filter_linear_mipmap_anisotropic,repeat_disable;
uniform float extension=0.;
uniform float age=0.;
uniform float breach=0.;
uniform float damage=0.;
varying vec3 wp;
void vertex(){wp=(MODEL_MATRIX*vec4(VERTEX,1.)).xyz;}
void fragment(){
 // Project from a single calibrated eye onto the bridge deck and the gatehouse.
 vec2 p=vec2(wp.x,2.25-wp.y)*550./max(.2,-wp.z);
 vec2 uv=(vec2(627.,659.)+(p-vec2(0.,64.5))*1.87)/vec2(1122.,1402.);
 uv.x-=.00023*max(0.,p.y-66.);
 uv.x-=.000085*max(0.,66.-p.y);
 uv.x-=.042*smoothstep(.25,.56,abs(uv.x-.56))*sign(uv.x-.56);
 if(uv.y<.30){float d=.30-uv.y;uv.y=.30-d/(1.+extension*d);}
 float a=age*3.2;
 float river=smoothstep(.267,.443,abs(uv.x-.56))*smoothstep(.465,.509,uv.y)*(1.-smoothstep(.52,.596,uv.y));
 uv.y+=river*.0018*sin(uv.y*682.+a*2.+uv.x*57.);
 vec3 c=texture(art,uv).rgb;
 float heat=max(0.,c.r-c.b-.18)*smoothstep(.45,.99,c.r);
 float f=sin(a*2.65+uv.x*147.+uv.y*7.)*.52+sin(a*5.3-uv.x*71.+uv.y*13.)*.39+sin(a+uv.x*29.)*.58;
 c+=heat*vec3(.22,.16,.04)*f;
 vec2 door=(uv-vec2(.559,.466))*vec2(16.,6.3);
 float d=length(vec2(door.x,min(door.y+.59,0.)*2.25));
 float gate=(1.-smoothstep(.92,1.04,d))*(1.-smoothstep(0.,.024,door.y));
 c+=gate*vec3(.75,.154,.022)*damage*(.85+.27*f)*max(.0,door.y+1.);
 c=mix(c,vec3(.092,.052,.039)+vec3(.88,.24,.018)*max(0.,door.y+.37)*(.96+f*.46),gate*smoothstep(-.09,.015,door.y+breach*1.12));
 c*=1.-.19*smoothstep(.28,.58,abs(uv.x-.55));
 ALBEDO=pow(max(vec3(0.),c),vec3(.547));
}
void light(){
 DIFFUSE_LIGHT += ALBEDO*mix(vec3(.36,.42,.54),vec3(1.),ATTENUATION);
}

shader_type spatial;
render_mode unshaded, blend_mix, depth_draw_never, cull_disabled;
void fragment(){
 vec2 p=UV*2.-1.;
 float a=dot(p,p);
 ALBEDO=vec3(.054,.019,.012);
 ALPHA=.72*pow(1.-smoothstep(0.,1.,a),2.);
}

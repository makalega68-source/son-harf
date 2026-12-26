package com.sonharf.game

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi

/**
 * Obi occupies the same 1254-unit stage as the gesture rig. Trace the shell and the two
 * corneas locally, so the animator can still draw lids, hats and speech in their own space.
 * Only the small visible ellipses are shaded. No extra window, surface or render thread.
 */
internal interface ObiGlass {
    fun shell(c: Canvas, lightX: Float, lightY: Float, charge: Float, pressure: Float)
    fun eye(c: Canvas, left: Boolean, gazeX: Float, gazeY: Float, aperture: Float)
    fun mitten(c: Canvas, side: Float, reach: Float)

    companion object {
        fun create(): ObiGlass? {
            if (Build.VERSION.SDK_INT < 33) return null
            return try {
                CrystalObi()
            } catch (e: RuntimeException) {
                Log.w("ObiGlass", "Using the compatible orb material", e)
                null
            }
        }
    }
}

@RequiresApi(33)
private class CrystalObi : ObiGlass {
    // Separate eye shaders keep recorded display lists independent during a wink.
    private val globe = RuntimeShader(SPHERE + SHELL)
    private val leftEye = RuntimeShader(SPHERE + CORNEA)
    private val rightEye = RuntimeShader(SPHERE + CORNEA)
    private val glove = RuntimeShader(SPHERE + GLOVE)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun shell(c: Canvas, lightX: Float, lightY: Float, charge: Float, pressure: Float) {
        globe.setFloatUniform("studio", lightX, lightY, charge, pressure)
        fill.shader = globe
        c.drawOval(241f, 194f, 1099f, 1072f, fill)
    }

    override fun eye(c: Canvas, left: Boolean, gazeX: Float, gazeY: Float, aperture: Float) {
        val eye = if (left) leftEye else rightEye
        val x = if (left) 510f else 890f
        val inward = if (left) .167f else -.167f
        eye.setFloatUniform("orbit", x, inward + gazeX * .205f, .035f + gazeY * .17f, aperture)
        fill.shader = eye
        c.drawOval(x - 124f, 522f, x + 124f, 778f, fill)
    }

    override fun mitten(c: Canvas, side: Float, reach: Float) {
        fill.shader = glove
        glove.setFloatUniform("palm", side, reach, 0f, 0f)
        c.drawCircle(0f, 0f, 58f, fill)
        glove.setFloatUniform("palm", side, reach, -41f, -32f)
        c.drawCircle(-41f, -32f, 25f, fill)
    }
}

// Perspective ray from (0,0,4) through the unit sphere's tangent cone. The near root is
// the surface point and, for a unit sphere, also its normal. Local +y is down the screen.
private const val SPHERE = """
float3 sphereNormal(float2 uv) {
    float3 ray = normalize(float3(uv, -3.87298335));
    float h = -4.0 * ray.z;
    float t = h - sqrt(max(0.0, h*h - 15.0));
    return normalize(float3(0.0, 0.0, 4.0) + t*ray);
}
float spot(float3 n, float3 l, float sharpness) {
    return exp(sharpness * (min(dot(n, normalize(l)), 1.0) - 1.0));
}
float bell(float x, float width) {
    float u = x / width;
    return exp(-u*u);
}
"""

private const val SHELL = """
uniform float4 studio;
half4 main(float2 coord) {
    float2 uv = (coord - float2(670.0,633.0)) / float2(429.0,439.0);
    float3 n = sphereNormal(uv);
    float3 view = normalize(float3(-uv,3.87298335));
    float nv = max(0.0,dot(n,view));
    float3 refl = 2.0 * nv * n - view;
    float r = length(uv);
    float charge = studio.z;
    float pressure = studio.w;
    float3 key = normalize(float3(-0.53 + studio.x, -0.62 + studio.y, 0.61));
    float3 rim = mix(float3(0.04,0.72,1.0), float3(0.54,0.14,0.98),
                     smoothstep(-0.44,0.46,n.x - 0.27*n.y));
    rim = mix(rim, float3(1.0,0.33,0.31), smoothstep(0.48,0.90,n.x)*smoothstep(-0.62,-0.18,n.y));
    rim = mix(rim, float3(0.16,0.55,1.0), smoothstep(0.48,0.84,n.y));
    rim = mix(rim, float3(1.0,0.49,0.24), pressure * smoothstep(0.22,0.96,n.x)*0.65);
    float fresnel = 1.0 - nv;
    float3 ink = float3(0.023,0.027,0.112);
    float3 rgb = ink + float3(0.09,0.06,0.24)*spot(n,key,5.0)
        + float3(0.13,0.02,0.18)*spot(n,float3(0.45,0.56,0.70),10.0);
    // Dispersive outer shell, internal reflection and thin travelling caustic.
    float edge = 0.78*smoothstep(0.60,0.99,r) + 0.32*bell(r-0.918,0.060);
    float path = 0.858 + 0.018*refl.x + 0.024*refl.y + studio.y*0.14;
    float band = bell(r-path,0.014) * (0.22 + 0.72*abs(n.y));
    rgb += rim * (edge + 0.34*fresnel + 0.52*band) * (0.92+charge*0.22);
    rgb += float3(0.21,0.22,0.34)*bell(r-0.97,0.023);
    rgb += float3(0.08,0.36,0.50)*spot(n,float3(-0.32,0.92,0.2),10.0);
    rgb += float3(0.71,0.46,0.30)*spot(n,float3(0.84,-0.42,0.38),27.0);
    // Softbox reflections, each in world space. The eyes and brows remain anchored.
    float keySpot = spot(n,key,92.0);
    float panel = bell(refl.x + 0.70 - studio.x,0.28)*bell(refl.y + 0.65 - studio.y,0.17);
    rgb += float3(0.22,0.39,0.51)*panel*smoothstep(0.48,0.78,r);
    rgb += float3(0.78,0.91,1.0)*(0.51*keySpot + 0.69*spot(n,key,550.0));
    rgb += float3(0.54,0.80,1.0)*spot(n,key+float3(-0.16,0.04,0.01),980.0);
    rgb += float3(0.67,0.49,0.85)*bell(r-0.936,0.012)*smoothstep(0.45,0.83,-n.y);
    rgb *= 1.0-0.30*smoothstep(0.978,1.0,r);
    return half4(clamp(rgb,0.0,1.0),1.0);
}
"""

private const val CORNEA = """
uniform float4 orbit;
half4 main(float2 coord) {
    float2 p = (coord - float2(orbit.x,650.0))/float2(124.0,128.0);
    float3 n = sphereNormal(p);
    // Rotate the optical axis instead of sliding an iris decal across the face.
    float3 axis = normalize(float3(orbit.yz,1.0));
    float3 rightAxis = normalize(float3(1.0,0.0,-orbit.y));
    float3 downAxis = cross(axis,rightAxis);
    float2 ip = float2(dot(n,rightAxis),dot(n,downAxis))/float2(0.51,0.61);
    ip /= max(0.65,orbit.w);
    float d = length(ip);
    float r = length(p);
    float3 sclera = mix(float3(1.0,0.98,1.0),float3(0.52,0.48,0.88),
                        0.94*smoothstep(0.28,0.96,-n.y)+0.19*r*r);
    float3 pigment = mix(float3(0.24,0.10,0.68),float3(0.06,0.87,1.0),
                          smoothstep(-0.15,0.69,ip.y));
    float3 iris = float3(0.035,0.025,0.145) + pigment * bell(d-0.70,0.25);
    // Fine radial iris fibres live below the clear cornea; retain Obi's original blue/violet ink.
    float angle = atan(ip.y,ip.x);
    float fibres = 0.5 + 0.5*sin(angle*67.0 + sin(angle*19.0)*1.7 + d*35.0);
    iris += pigment*0.105*fibres*bell(d-0.73,0.18);
    iris += float3(0.71,0.32,0.99)*bell(d-0.79,0.085)*max(0.0,ip.y);
    iris = mix(iris,float3(0.018,0.014,0.087),1.0-smoothstep(0.49,0.58,d));
    iris = mix(iris,float3(0.037,0.021,0.20),smoothstep(0.87,0.99,d));
    float3 rgb = mix(iris,sclera,smoothstep(0.98,1.03,d));
    float3 glint = float3(-0.19,-0.30,0.95)+axis*0.65;
    rgb += float3(0.52,0.66,1.0)*spot(n,glint,36.0);
    rgb = mix(rgb,float3(1.0),smoothstep(0.33,0.62,spot(n,glint,142.0)));
    rgb += float3(0.90,1.0,1.0)*spot(n,glint+float3(0.39,-0.12,0.0),310.0);
    rgb += float3(0.86,0.85,1.0)*spot(n,axis+float3(0.15,0.38,0.0),260.0);
    rgb = mix(rgb,float3(0.048,0.014,0.17),smoothstep(0.945-0.05*max(0.0,-p.y),1.0,r));
    return half4(clamp(rgb,0.0,1.0),1.0);
}
"""

private const val GLOVE = """
uniform float4 palm;
half4 main(float2 coord) {
    float2 p = (coord - palm.zw)/(palm.z == 0.0 ? 58.0 : 25.0);
    float3 n = sphereNormal(p);
    float3 key = normalize(float3(-0.35*palm.x,-0.51,0.81));
    float ndl = max(0.0,dot(n,key));
    float3 rgb = mix(float3(0.10,0.15,0.60),float3(0.22,0.86,1.0),ndl);
    rgb += float3(0.45,0.18,0.37)*smoothstep(0.40,0.85,n.y);
    rgb += float3(0.54,0.72,1.0)*spot(n,key,45.0);
    rgb += float3(0.16,0.24,0.29)*(1.0-n.z+palm.y*0.3);
    return half4(clamp(rgb,0.0,1.0),1.0);
}
"""

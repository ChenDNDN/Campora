package com.campus.assistant

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer

// Input is the Haze-drawn backdrop, not the tabs or an artificial solid fill.
// Coordinates are physical pixels in the full capsule's rectangular layer.
private const val OPTICAL_SHADER = """
uniform shader composable;
uniform float2 extent;
uniform float2 center;
uniform float2 halfSize;
uniform float2 extensionCenter;
uniform float2 extensionSize;
uniform float blendRadius;
uniform float dp;
uniform float refractionStrength;
uniform float dispersion;
uniform float3 materialTint;
uniform float tintAlpha;
uniform float darkMode;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q,float2(0.0))) + min(max(q.x,q.y),0.0) - r;
}
float smin(float a,float b,float k) {
    float h=clamp(0.5+0.5*(b-a)/k,0.0,1.0);
    return mix(b,a,h)-k*h*(1.0-h);
}
float field(float2 p) {
    float a=sdRoundBox(p-center,halfSize,min(halfSize.x,halfSize.y));
    float b=sdRoundBox(p-extensionCenter,extensionSize,min(extensionSize.x,extensionSize.y));
    return smin(a,b,max(blendRadius,0.01));
}
float shell(float2 p) {
    float2 b=extent*0.5;
    return sdRoundBox(p-b,b,min(b.x,b.y));
}
float2 lensNormal(float2 p) {
    float e=max(0.7,dp*0.25);
    float2 g=float2(field(p+float2(e,0.0))-field(p-float2(e,0.0)),
                     field(p+float2(0.0,e))-field(p-float2(0.0,e)));
    return g/max(length(g),0.001);
}
float2 shellNormal(float2 p) {
    float2 b=extent*0.5;
    float2 g=p-b;
    g.x-=clamp(g.x,-max(b.x-b.y,0.0),max(b.x-b.y,0.0));
    return g/max(length(g),0.001);
}
float2 boundUV(float2 p) {
    return clamp(p,float2(0.5),max(extent-float2(0.5),float2(0.5)));
}
float3 straight(half4 c) {
    return float3(c.rgb)/max(float(c.a),0.001);
}
float3 sampleRGB(float2 p) {
    return straight(composable.eval(boundUV(p)));
}
float3 lighting(float3 rgb,float d,float2 n,float strength) {
    // Screen-space top-left and bottom-right light sources.
    float diag=dot(n,float2(-0.7071068,-0.7071068));
    float key=pow(max(diag,0.0),12.0);
    float fill=pow(max(-diag,0.0),16.0);
    float rim=1.0-smoothstep(0.0,1.0*dp,abs(d));
    float fresnel=exp(-max(-d,0.0)/(2.8*dp));
    float white=clamp(strength*(rim*(0.08+0.78*key+0.52*fill)
                 +fresnel*(0.07+0.18*key+0.10*fill)),0.0,0.92);
    float shadow=0.11*exp(-abs(d+2.2*dp)/(1.5*dp))*max(n.y,0.0);
    rgb*=1.0-strength*shadow;
    return mix(rgb,float3(1.0),white);
}

half4 main(float2 p) {
    float shellD=shell(p);
    float2 sn=shellNormal(p);
    half4 base=composable.eval(boundUV(p));
    float3 rgb=straight(base);
    // Weak outer glass edge refraction, preserving the capsule center.
    if(shellD>-9.0*dp && shellD<=0.0) {
        float edge=pow(1.0-clamp(-shellD/(9.0*dp),0.0,1.0),2.0);
        rgb=sampleRGB(p-sn*(1.6*dp*refractionStrength*edge));
    }
    rgb=mix(rgb,materialTint,tintAlpha);
    float d=field(p);
    float mask=1.0-smoothstep(-0.6*dp,0.6*dp,d);
    if(mask>0.0) {
        float2 n=lensNormal(p);
        float depth=max(-d,0.0);
        float band=max(halfSize.y*0.64,1.0);
        float edge=pow(1.0-clamp(depth/band,0.0,1.0),2.35);
        // Sample inward: center magnification plus stronger non-linear edge bend.
        float2 uv=center+(p-center)*(1.0-0.075*refractionStrength)
                 -n*(7.0*dp*refractionStrength*edge);
        float chroma=(1.0-smoothstep(0.0,2.0*dp,abs(d)))*dispersion*dp;
        float3 refracted;
        if(chroma>0.015) {
            float3 red=sampleRGB(uv-n*chroma);
            float3 green=sampleRGB(uv);
            float3 blue=sampleRGB(uv+n*chroma);
            refracted=float3(red.r,green.g,blue.b);
        } else {
            refracted=sampleRGB(uv);
        }
        // Material tint <= 0.12, even when both tint passes overlap.
        float lensTint=min(0.11-tintAlpha,0.045+0.012*darkMode);
        refracted=mix(refracted,materialTint,max(lensTint,0.0));
        refracted=lighting(refracted,d,n,1.0);
        rgb=mix(rgb,refracted,mask);
    }
    rgb=lighting(rgb,shellD,sn,0.90);
    // The Haze backdrop is opaque; preserve premultiplication at layer edges.
    float a=float(base.a);
    return half4(half3(clamp(rgb,0.0,1.0)*a),half(a));
}
"""

@RequiresApi(33)
internal class GlassAgslLens {
    private val shader=RuntimeShader(OPTICAL_SHADER)

    fun modifier(
        position:()->Float,press:()->Float,direction:()->Float,
        last:Int,tint:Color,dark:Boolean,optics:GlassOptics
    ):Modifier=Modifier.graphicsLayer {
        if(size.width<=1f || size.height<=1f) {
            renderEffect=null
        } else {
            val dp=1f.dpPx(density)
            val g=glassGeometry(size.width,size.height,dp,position(),last,press())
            val extX=g.x+direction()*g.slot*.52f*g.tension
            shader.setFloatUniform("extent",size.width,size.height)
            shader.setFloatUniform("center",g.x,g.y)
            shader.setFloatUniform("halfSize",g.width/2f,g.height/2f)
            shader.setFloatUniform("extensionCenter",extX,g.y)
            shader.setFloatUniform("extensionSize",g.width*(.22f+.07f*g.tension),g.height*(.19f+.11f*g.tension))
            shader.setFloatUniform("blendRadius",g.height*.27f*g.tension)
            shader.setFloatUniform("dp",dp)
            shader.setFloatUniform("refractionStrength",optics.refractionStrength)
            shader.setFloatUniform("dispersion",optics.dispersion)
            shader.setFloatUniform("materialTint",tint.red,tint.green,tint.blue)
            shader.setFloatUniform("tintAlpha",optics.tintAlpha)
            shader.setFloatUniform("darkMode",if(dark) 1f else 0f)
            renderEffect=RenderEffect.createRuntimeShaderEffect(shader,"composable").asComposeRenderEffect()
        }
    }
}

private fun Float.dpPx(density:Float)=this*density

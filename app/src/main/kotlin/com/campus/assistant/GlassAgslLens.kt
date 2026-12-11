package com.campus.assistant

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope

// A signed-distance field of two rounded boxes, fused by polynomial smooth min.
// This simulates surface lighting, not a second optical resampling of the page.
private const val LENS_SHADER = """
uniform float2 center;
uniform float2 halfSize;
uniform float2 extensionCenter;
uniform float2 extensionSize;
uniform float blendRadius;
uniform float pixel;
uniform float3 tint;
uniform float darkMode;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}
float smin(float a, float b, float k) {
    float h = clamp(0.5 + 0.5 * (b-a)/k, 0.0, 1.0);
    return mix(b,a,h) - k*h*(1.0-h);
}
float field(float2 p) {
    float a = sdRoundBox(p-center, halfSize, min(halfSize.x,halfSize.y));
    float b = sdRoundBox(p-extensionCenter, extensionSize, min(extensionSize.x,extensionSize.y));
    return smin(a,b,max(blendRadius,0.01));
}
half4 main(float2 p) {
    float d = field(p);
    float alpha = 1.0 - smoothstep(-pixel,pixel,d);
    if (alpha <= 0.0) return half4(0.0);
    float2 gradient = float2(field(p+float2(pixel,0.0))-field(p-float2(pixel,0.0)),
                             field(p+float2(0.0,pixel))-field(p-float2(0.0,pixel)));
    float2 n = gradient / max(length(gradient),0.001);
    float lip = exp(-abs(d)/(1.5*pixel));
    float light = max(0.0,dot(n,normalize(float2(-0.35,-1.0))));
    float top = clamp(0.5-(p.y-center.y)/(2.0*halfSize.y),0.0,1.0);
    float halo = pow(top,4.0)*0.20;
    float specular = lip*(0.12+0.68*pow(light,2.0))+halo;
    float3 rgb = mix(tint,float3(1.0),clamp(specular,0.0,0.95));
    rgb *= 0.90 + 0.10*top;
    float opacity = alpha * clamp(0.60+0.25*top+lip*0.18+darkMode*0.04,0.0,1.0);
    return half4(half3(rgb*opacity),half(opacity));
}
"""

@RequiresApi(33)
internal class GlassAgslLens {
    private val shader=RuntimeShader(LENS_SHADER)
    private val brush=ShaderBrush(shader)

    fun draw(scope:DrawScope,center:Offset,width:Float,height:Float,slot:Float,
             tension:Float,direction:Float,tint:Color,dark:Boolean) = with(scope) {
        val extensionX=center.x+direction*slot*.43f*tension
        shader.setFloatUniform("center",center.x,center.y)
        shader.setFloatUniform("halfSize",width/2f,height/2f)
        shader.setFloatUniform("extensionCenter",extensionX,center.y)
        shader.setFloatUniform("extensionSize",width*(.25f+.06f*tension),height*(.18f+.12f*tension))
        shader.setFloatUniform("blendRadius",height*.27f*tension)
        shader.setFloatUniform("pixel",1f)
        shader.setFloatUniform("tint",tint.red,tint.green,tint.blue)
        shader.setFloatUniform("darkMode",if(dark) 1f else 0f)
        drawRect(brush)
    }
}

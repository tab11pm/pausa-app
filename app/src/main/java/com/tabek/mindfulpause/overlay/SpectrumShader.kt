package com.tabek.mindfulpause.overlay

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import com.tabek.mindfulpause.ui.motion.lowMemoryDevice
import com.tabek.mindfulpause.ui.motion.smooth
import com.tabek.mindfulpause.ui.theme.Ice
import com.tabek.mindfulpause.ui.theme.Lagoon
import kotlin.random.Random
import kotlin.math.*

// Camera and flow rotate at different speeds. The near wall travels farther than the aperture.
@RequiresApi(33)
@Composable
internal fun drawSpectrumShader(
    area: Modifier, travel: State<Float>, breath: State<Float>, flight: State<Float>, displacement: () -> Offset,
): Boolean {
    val shader = remember { runCatching { RuntimeShader(FIELD) }.getOrNull() } ?: return false
    val brush = remember(shader) { ShaderBrush(shader) }
    Canvas(area) {
        val t = travel.value
        val u = flight.value
        val settle = ((u-.52f)/.48f).smooth()
        val hand = displacement() / size.minDimension
        val angle = t*2f + .42f*sin(4f*t) + hand.x*2.8f - hand.y*.85f
        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("direction", cos(angle), sin(angle))
        shader.setFloatUniform("drift", .14f*sin(4*t)*settle+hand.x, .125f*cos(3*t)*settle+hand.y*.85f)
        shader.setFloatUniform("flight", u, settle)
        shader.setFloatUniform("flow", sin(5*t), cos(2*t), sin(3*t), cos(4*t))
        shader.setFloatUniform("breath", breath.value)
        shader.setFloatUniform("distanceTravelled", t*10f)
        shader.setFloatUniform("warmth", .5f+.5f*cos(2*t-.75f))
        drawRect(brush)
    }
    return true
}

private const val FIELD = """
uniform float2 resolution;
uniform float2 flight;
uniform float2 direction;
uniform float2 drift;
uniform float4 flow;
uniform float breath;
uniform float distanceTravelled;
uniform float warmth;

half4 main(float2 frag) {
    float2 uv = frag / resolution;
    float2 p = (frag - resolution*float2(.5,.5-.175*flight.y))/min(resolution.x,resolution.y);
    float2 q = p - drift;
    float depth = inversesqrt(.034 + dot(q,q));
    q += drift*(.92 - .17*depth);
    q = float2(dot(q,direction),dot(q,float2(-direction.y,direction.x)));
    float radius = length(q);
    // Advect successive curved sheets toward the eye. Log depth accelerates the near field.
    float z = log(.074+radius)*4.3 - distanceTravelled;
    float2 axis = q*inversesqrt(.003+dot(q,q));
    float wave = z + 1.7*axis.x + 1.2*axis.y*flow.w;
    float pass = sin(wave);
    float nearField = smoothstep(.04,.35,radius);
    float bend = (.16+.31*flow.y)*depth - .35*radius + .38*flow.x + .48*pass*nearField;
    float2 turn = float2(cos(bend),sin(bend));
    float2 wall = float2(dot(turn,q),dot(float2(-turn.y,turn.x),q));
    wall.y += .16*flow.z*wall.x + .32*radius*radius*flow.w;
    wall *= inversesqrt(.009 + dot(wall,wall));
    float folds = wall.y*wall.x*1.9 + .23*wall.y;
    float farWall = smoothstep(-.78,.88,folds);
    float side = smoothstep(-.64,.82,wall.x+.42*flow.z);
    float3 shade = mix(float3(.023,.047,.10),float3(.105,.028,.094),warmth);
    float3 left = mix(float3(.03,.47,.54),float3(.34,.39,.23),warmth);
    float3 right = mix(float3(.48,.27,.79),float3(.55,.18,.39),warmth);
    float3 field = mix(shade,mix(left,right,side),farWall);
    field += mix(float3(.048,.084,.21),float3(.125,.054,.08),warmth)
        * smoothstep(.07,.56,radius);
    float beam = .5+.5*cos(wave + 1.3*wall.y);
    float lip = smoothstep(.54,.97,beam);
    float shoulder = smoothstep(-.83,.75,wall.x*flow.x + wall.y*flow.z);
    field *= 1. - .36*nearField*(1.-beam);
    field += mix(left,right,shoulder) * nearField*lip*(.08+.37*shoulder);
    field += mix(float3(.17,.28,.54),float3(.49,.17,.11),warmth)
        * nearField*pow(beam,12.)*shoulder*.28;
    float size = .078+.045*breath + .016*cos(distanceTravelled);
    float2 lens = (q+float2(-.018,.022))/size;
    lens.x -= .23*lens.y+.15*lens.y*clamp(lens.y,-1.,1.)*flow.x;
    lens.y *= .88;
    float front = length(lens);
    float scatter = smoothstep(-.84,.92,lens.y+.38*lens.x);
    float edge = .025 + scatter*1.21;
    float cap = 1.-smoothstep(.88-edge,.88+edge,front);
    float plume = exp(-.78*length(lens*float2(1.16,.53)-float2(-.28,.24)));
    float3 fire = mix(float3(.34,.31,.98),float3(1.,.185,.29),warmth);
    float3 hot = mix(float3(.98,.88,1.),float3(1.,.83,.59),warmth);
    field += fire*(.85*plume+.29*exp(-radius*5.));
    field = mix(field,hot,cap*(.93-.55*scatter));
    field += float3(.14,.089,.035)*exp(-1.8*length(lens+float2(.37,.24)));
    // A luminous aperture approaches the camera, crossing it at the peak of the rush.
    float approach = max(.05,1.0-1.68*flight.x);
    float aperture = .060/approach;
    float rim = radius/aperture + .036*sin(wave+wall.x*3.);
    float halo = exp(-5.*abs(rim-1.));
    float pulse = smoothstep(.08,.53,flight.x)*(1.-smoothstep(.56,.84,flight.x));
    float entrance = 1.-smoothstep(.50,.70,flight.x);
    float3 violet = float3(.52,.39,1.);
    float3 glow = mix(violet,float3(.30,.95,1.),side);
    field = mix(field, field.bgr*.56+glow*.22, entrance);
    field += entrance*(halo*(glow*.77+float3(.22)) + .32*glow*beam*beam);
    field += pulse*(.14+.28*farWall)*glow;
    float veil = .94*smoothstep(.39,.79,uv.y)*flight.y;
    return half4(mix(field,float3(.031,.039,.078),veil),1.);
}
"""

// Project short light trails along the tunnel walls, with the nearest trails moving fastest.
@Composable
internal fun PortalTrails(flight: State<Float>) {
    val count = if (lowMemoryDevice()) 38 else 92
    val rays = remember(count) {
        val random = Random(17)
        List(count) {
            val angle = random.nextFloat()*2f*PI.toFloat()
            Offset(cos(angle),sin(angle)) to random.nextFloat()
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val u = flight.value
        val speed = (u/.48f).smooth() * ((.90f-u)/.35f).smooth()
        val origin = center - Offset(0f,size.height*.175f*((u-.52f)/.48f).smooth())
        rotate(30f*u.smooth(),origin) {
            rays.forEachIndexed { i, (direction, start) ->
                val depth = (start + u.smooth()*1.45f)%1f
                val d = .068f/(1.025f-depth)
                val tail = origin + direction*(size.minDimension*d)
                val head = origin + direction*(size.minDimension*d*(1f+speed*(.06f+.48f*depth)))
                val alpha = speed * depth * depth * .78f
                drawLine(if (i%4==0) Lagoon else Ice, tail, head, density*(.36f+d),
                    cap = StrokeCap.Round, alpha = alpha)
            }
        }
    }
}

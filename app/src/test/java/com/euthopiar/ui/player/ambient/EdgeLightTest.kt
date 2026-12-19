package com.euthopiar.ui.player.ambient

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class EdgeLightTest {
    private fun split(sides: Boolean) = FloatArray(EdgeLight.W*EdgeLight.H*3) { i ->
        val red = if (sides) i/3%EdgeLight.W < EdgeLight.W/2 else i/3/EdgeLight.W < EdgeLight.H/2
        if (i%3 == (if (red) 0 else 2)) 1f else 0f
    }

    @Test fun cornersAndRotation() {
        val light = EdgeLight()
        for (sides in listOf(true, false, true)) {
            light.sample(split(sides), sides)
            for (k in 0..100) {
                val p = k/100f
                assertTrue(light.channel(0,p,0,.75f) > .1f)
                assertEquals(0f, light.channel(0,p,2,.75f),0f)
                assertTrue(light.channel(1,p,2,.75f) > .1f)
                assertEquals(0f, light.channel(1,p,0,.75f),0f)
            }
        }
        assertEquals(10f,EdgeLight.radius(20f,100f,48f),0f)
        assertEquals(0f,EdgeLight.radius(20f,0f,8f),0f)
        assertEquals(16f,EdgeLight.radius(100f,200f,16f),0f)
    }

    @Test fun flashingAndBlackFrames() {
        val light = EdgeLight()
        val off = FloatArray(EdgeLight.W*EdgeLight.H*3)
        light.sample(off,true)
        light.sample(FloatArray(off.size){1f},true)
        assertTrue(light.colors.max() < .1f)
        repeat(25) { light.sample(off, true) }
        assertTrue(light.colors.max() < .0001f)
        light.clear()
        assertTrue(light.colors.all { it == 0f })
    }

    @Test fun tenThousandFrames() {
        val light = EdgeLight()
        val random = Random(192)
        val bank = Array(60) { FloatArray(EdgeLight.W*EdgeLight.H*3) { random.nextFloat()*3f } }
        bank[0].fill(Float.NaN)
        bank[1].fill(Float.NEGATIVE_INFINITY)
        repeat(10000) { n ->
            if (n % 113 == 0) light.clear()
            light.sample(bank[n%bank.size], n%37<20, n%4 != 0)
            assertTrue(light.colors.all { it.isFinite() && it in 0f..1.5f })
        }
    }
}

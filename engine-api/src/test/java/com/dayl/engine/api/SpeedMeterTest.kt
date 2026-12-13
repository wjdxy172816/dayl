package com.dayl.engine.api

import kotlin.test.Test
import kotlin.test.assertEquals

class SpeedMeterTest {

    @Test
    fun computesSpeedFromTwoSamples() {
        val meter = SpeedMeter()
        meter.sample(0, 0)
        meter.sample(1000, 1_000_000)
        assertEquals(1_000_000, meter.speedBps())
        assertEquals(3, meter.etaSeconds(3_000_000))
    }

    @Test
    fun singleSampleHasNoSpeed() {
        val meter = SpeedMeter()
        meter.sample(0, 500)
        assertEquals(0, meter.speedBps())
        assertEquals(0, meter.etaSeconds(1000))
    }

    @Test
    fun oldSamplesAreDroppedFromWindow() {
        val meter = SpeedMeter(windowMs = 2_000)
        meter.sample(0, 0)
        meter.sample(500, 100)
        meter.sample(5_000, 2_100)
        assertEquals(444, meter.speedBps())
    }

    @Test
    fun backwardsClockResetsWindow() {
        val meter = SpeedMeter()
        meter.sample(1_000, 5_000)
        meter.sample(10, 100)
        assertEquals(0, meter.speedBps())
    }
}
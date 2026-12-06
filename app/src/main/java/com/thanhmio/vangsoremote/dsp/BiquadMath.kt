package com.thanhmio.vangsoremote.dsp

import kotlin.math.*

object BiquadMath {
    private const val SAMPLE_RATE = 48000.0

    fun peakingMagnitudeDb(freq: Double, f0: Double, gainDb: Double, q: Double): Double {
        if (abs(gainDb) < 0.01) return 0.0
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * f0 / SAMPLE_RATE
        val alpha = sin(w0) / (2.0 * q.coerceAtLeast(0.2))

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cos(w0)
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cos(w0)
        val a2 = 1.0 - alpha / a

        return evalBiquadDb(freq, b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }

    fun hpfMagnitudeDb(freq: Double, cutoffHz: Double): Double {
        val ratio = cutoffHz / freq.coerceAtLeast(1.0)
        val mag = 1.0 / sqrt(1.0 + ratio.pow(4.0))
        return (20.0 * log10(mag.coerceAtLeast(1e-5))).coerceAtLeast(-24.0)
    }

    fun lpfMagnitudeDb(freq: Double, cutoffHz: Double): Double {
        val ratio = freq / cutoffHz.coerceAtLeast(1.0)
        val mag = 1.0 / sqrt(1.0 + ratio.pow(4.0))
        return (20.0 * log10(mag.coerceAtLeast(1e-5))).coerceAtLeast(-24.0)
    }

    fun totalResponseDb(freq: Double, eq: ChannelEqState): Double {
        if (eq.bypass) return 0.0
        var sum = 0.0
        if (eq.hpfEnabled) sum += hpfMagnitudeDb(freq, eq.hpfHz.toDouble())
        if (eq.lpfEnabled) sum += lpfMagnitudeDb(freq, eq.lpfHz.toDouble())
        for (band in eq.bands) {
            if (band.enabled) {
                sum += peakingMagnitudeDb(freq, band.freqHz.toDouble(), band.gainDb.toDouble(), band.q.toDouble())
            }
        }
        return sum.coerceIn(-20.0, 20.0)
    }

    private fun evalBiquadDb(
        freq: Double,
        b0: Double, b1: Double, b2: Double,
        a1: Double, a2: Double
    ): Double {
        val w = 2.0 * PI * freq / SAMPLE_RATE
        val cosW = cos(w)
        val cos2W = cos(2.0 * w)
        val sinW = sin(w)
        val sin2W = sin(2.0 * w)

        val numRe = b0 + b1 * cosW + b2 * cos2W
        val numIm = -(b1 * sinW + b2 * sin2W)
        val denRe = 1.0 + a1 * cosW + a2 * cos2W
        val denIm = -(a1 * sinW + a2 * sin2W)

        val magSq = (numRe * numRe + numIm * numIm) / (denRe * denRe + denIm * denIm).coerceAtLeast(1e-12)
        return 10.0 * log10(magSq.coerceAtLeast(1e-12))
    }

    fun freqToX(freqHz: Float, width: Float): Float {
        val minLog = log10(20.0)
        val maxLog = log10(20000.0)
        val fLog = log10(freqHz.toDouble().coerceIn(20.0, 20000.0))
        return (((fLog - minLog) / (maxLog - minLog)) * width).toFloat()
    }

    fun xToFreq(x: Float, width: Float): Float {
        val norm = (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val minLog = log10(20.0)
        val maxLog = log10(20000.0)
        return 10.0.pow(minLog + norm * (maxLog - minLog)).toFloat()
    }

    fun gainToY(gainDb: Float, height: Float): Float {
        val norm = (15f - gainDb.coerceIn(-15f, 15f)) / 30f
        return norm * height
    }

    fun yToGain(y: Float, height: Float): Float {
        val norm = (y / height.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return (15f - norm * 30f).coerceIn(-15f, 15f)
    }
}

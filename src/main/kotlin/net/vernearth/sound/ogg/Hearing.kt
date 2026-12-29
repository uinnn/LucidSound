package net.vernearth.sound.ogg

import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/** How big the mistakes of each note can be, in dB, before the ear hears them behind the sound itself. */
internal class Hearing(private val notes: Int, rate: Int, quality: Double) {
  private val bark = DoubleArray(notes) { bark((it + 0.5) * rate / 2 / notes) }
  private val quiet = DoubleArray(notes) { silence((it + 0.5) * rate / 2 / notes) - 100 }
  private val bands = (bark.last() * 2).toInt() + 1
  private val bandOf = IntArray(notes) { (bark[it] * 2).toInt() }
  private val more = (quality - 0.5) * 24 + 9.6
  private val power = DoubleArray(bands)
  private val logs = DoubleArray(bands)
  private val count = IntArray(bands)
  private val tone = DoubleArray(bands)
  private val limit = DoubleArray(bands)

  fun limits(x: DoubleArray, out: DoubleArray) {
    power.fill(0.0); logs.fill(0.0); count.fill(0)
    for (k in 0 until notes) {
      // Two neighbours together: one alone goes up and down with the position of the wave.
      val e = x[k] * x[k] + 0.5 * (x[max(0, k - 1)].let { it * it } + x[minOf(notes - 1, k + 1)].let { it * it }) + 1e-18
      val band = bandOf[k]
      power[band] += e / 2; logs[band] += ln(e / 2); count[band]++
    }
    for (b in 0 until bands) if (count[b] > 0) {
      val mean = power[b] / count[b]
      tone[b] = (-10 * log10(exp(logs[b] / count[b]) / mean) / 18 - 0.15).coerceIn(0.0, 1.0)
      // With so few notes together there is no way to know, and a mistake there is easy to hear.
      tone[b] = max(tone[b], 0.9 - count[b] / 8.0)
      power[b] = mean
    }
    for (b in 0 until bands) {
      var sum = 0.0
      for (from in 0 until bands) if (count[from] > 0) {
        // A strong note hides more what is above it than what is below. Notes hide more than hiss lets hide.
        val away = (b - from) / 2.0
        val slope = if (away < 0) 25 * away else -11 * away
        if (slope > -70) sum += power[from] * 10.0.pow((slope - (6.0 + TONE * tone[from]) - more) / 10)
      }
      limit[b] = 10 * log10(sum + 1e-20)
    }
    for (k in 0 until notes) {
      val at = bark[k] * 2 - 0.5
      val low = at.toInt().coerceIn(0, bands - 1)
      val high = minOf(low + 1, bands - 1)
      val between = (at - low).coerceIn(0.0, 1.0)
      // A mistake is spread over the whole step, so the step can be 10.8 dB above the noise that it makes.
      out[k] = max(limit[low] * (1 - between) + limit[high] * between, quiet[k] - more) + 10.8
    }
  }

  companion object {
    /** Hiss hides hiss, but behind a clean note even a little of it is heard, as an old game of few bits. */
    private const val TONE = 25.0
    fun bark(hz: Double) = 13 * atan(0.00076 * hz) + 3.5 * atan((hz / 7500).pow(2))
    /** The weakest sound that a person hears at each note. */
    fun silence(hz: Double): Double {
      val k = max(hz, 40.0) / 1000
      return (3.64 * k.pow(-0.8) - 6.5 * exp(-0.6 * (k - 3.3).pow(2)) + 0.001 * k.pow(4)).coerceAtMost(60.0)
    }
  }
}

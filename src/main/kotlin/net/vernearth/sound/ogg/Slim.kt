package net.vernearth.sound.ogg

import net.vernearth.sound.Fourier
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A file, and how it was made. [difference] is how much an ear can tell it from the sound without loss: 0 is nothing. */
class Slim internal constructor(val file: ByteArray, val seconds: Double, val rate: Int, val quality: Double, val difference: Double) {
  companion object {
    val RATES = listOf(44100, 32000, 22050, 16000)
    private const val STEPS = 6

    /**
     * The smallest file that still sounds the same up to [difference], or the best one that fits in [most] bytes.
     * Hiss and thunder accept much more loss than a bell or a voice, so each sound gets its own quality and its own top of high notes.
     */
    fun of(samples: FloatArray, difference: Double, rates: List<Int> = RATES, quality: Double? = null, most: Int = Int.MAX_VALUE, loop: Boolean = false): Slim {
      val ear = Ear(samples)
      class Try(val coded: Ogg.Coded, val rate: Int, val quality: Double, val size: Int, val away: Double) {
        fun done() = Slim(coded.file(), samples.size / 44100.0, this.rate, this.quality, away)
      }
      val sources = rates.associateWith { resampled(samples, 44100, it, loop) }
      fun attempt(rate: Int, quality: Double): Try {
        val coded = Ogg.coded(sources[rate]!!, rate, quality)
        return Try(coded, rate, quality, coded.about(), ear.away(resampled(coded.heard(), rate, 44100, loop)))
      }
      /** The quality where [value] gets to [goal]. Both go almost in a line, so few tries are enough. */
      fun search(rate: Int, first: Double, goal: Double, near: Double, up: Boolean, value: (Try) -> Double): Try? {
        var low = 0.0; var high = 1.0
        var lowValue = Double.NaN; var highValue = Double.NaN
        var best: Try? = null
        var next = first
        repeat(STEPS) {
          val now = attempt(rate, next)
          val v = value(now)
          val good = v <= goal
          // Up: more quality is less difference. Down: more quality is more bytes.
          if (good && (best == null || (if (up) now.quality < best!!.quality else now.quality > best!!.quality))) best = now
          if (good && v >= goal * near) return best
          if (good == up) { high = next; highValue = v } else { low = next; lowValue = v }
          if (high <= 0.0 || low >= 1.0) return best
          val guess = when {
            lowValue.isNaN() -> if (high < 0.1) 0.0 else high - 0.12 * (if (it == 0) 1.0 else 2.5)
            highValue.isNaN() -> if (low > 0.9) 1.0 else low + 0.12 * (if (it == 0) 1.0 else 2.5)
            else -> low + (high - low) * ((goal * (1 + near) / 2 - lowValue) / (highValue - lowValue)).coerceIn(0.1, 0.9)
          }
          next = guess.coerceIn(0.0, 1.0)
        }
        return best
      }
      var last = (0.62 - difference * 0.12).coerceIn(0.0, 1.0)
      val found = if (quality != null) rates.map { attempt(it, quality) }.let { all -> listOf(if (rates.size == 1) all[0] else all.filter { it.away <= all[0].away * 1.15 }.minBy { it.size }) }
      else rates.mapNotNull { rate ->
        // The shine of the high notes is little in numbers and much for the ear, so it has a limit of its own.
        if (rate < 44100 && ear.above(rate * 0.48) > difference * 0.008) null else search(rate, last, difference, 0.95, up = true) { it.away }?.also { last = it.quality }
      }
      val best = found.minByOrNull { it.size } ?: attempt(rates.max(), 1.0)
      if (best.size <= most) return best.done()
      return (rates.mapNotNull { rate -> search(rate, 0.3, most.toDouble(), 0.95, up = false) { it.size.toDouble() } }.minByOrNull { it.away } ?: rates.map { attempt(it, 0.0) }.minBy { it.size }).done()
    }

    internal fun resampled(x: FloatArray, from: Int, to: Int, loop: Boolean): FloatArray {
      if (from == to) return x
      var a = from; var b = to
      while (b != 0) { val c = a % b; a = b; b = c }
      val up = to / a; val down = from / a
      val cut = min(1.0, to.toDouble() / from) * 0.96
      val reach = (24 / cut).toInt()
      val curves = arrayOfNulls<FloatArray>(up)
      return FloatArray(maxOf(1, ((x.size.toLong() * to + from - 1) / from).toInt())) { i ->
        val place = i.toLong() * down
        val at = (place / up).toInt(); val phase = (place % up).toInt()
        val curve = curves[phase] ?: FloatArray(reach * 2 + 1) { j ->
          val d = j - reach - phase.toDouble() / up
          ((if (abs(d) < 1e-9) cut else sin(PI * cut * d) / (PI * d)) * (0.5 + 0.5 * cos(PI * (d / (reach + 1)).coerceIn(-1.0, 1.0)))).toFloat()
        }.also { curves[phase] = it }
        var sum = 0f
        for (j in curve.indices) { val k = at + j - reach; sum += curve[j] * if (k in x.indices) x[k] else if (loop) x[Math.floorMod(k, x.size)] else 0f }
        sum
      }
    }
  }
}

/** Compares a sound with the original, as an ear would: what is hidden behind the sound itself does not count. */
internal class Ear(private val original: FloatArray) {
  private val size = 1024
  private val notes = size / 2
  private val window = DoubleArray(size) { 0.5 - 0.5 * cos(2 * PI * it / size) }
  private val band = IntArray(notes) { (Hearing.bark((it + 0.5) * 44100 / size) * 2).toInt() }
  private val bands = band.last() + 1
  private val frames = original.size / (size / 2) + 2
  private val re = arrayOfNulls<DoubleArray>(frames)
  private val im = arrayOfNulls<DoubleArray>(frames)
  private val limit = arrayOfNulls<DoubleArray>(frames)
  private val power = arrayOfNulls<DoubleArray>(frames)

  init {
    val hearing = Hearing(notes, 44100, 0.1)
    val out = DoubleArray(notes)
    for (f in 0 until frames) {
      val (r, i) = notes(original, f)
      hearing.limits(DoubleArray(notes) { sqrt(r[it] * r[it] + i[it] * i[it]) }, out)
      re[f] = r; im[f] = i
      power[f] = byBand { r[it] * r[it] + i[it] * i[it] }
      limit[f] = byBand { 10.0.pow((out[it] - 10.8) / 10) }
    }
  }

  private fun notes(x: FloatArray, frame: Int): Pair<DoubleArray, DoubleArray> {
    val start = (frame - 1) * size / 2
    val r = DoubleArray(size) { x.getOrElse(start + it) { 0f } * window[it] * 4 / size }
    val i = DoubleArray(size)
    Fourier.of(size).run(r, i)
    return r to i
  }
  private inline fun byBand(value: (Int) -> Double): DoubleArray { val out = DoubleArray(bands); for (k in 0 until notes) out[band[k]] += value(k); return out }

  /** How much of what is heard is above [hz], from 0 to 1. */
  fun above(hz: Double): Double {
    val first = band[min(notes - 1, (hz * size / 44100).toInt())]
    var sum = 0.0; var all = 1e-12
    for (f in 0 until frames) for (k in 0 until bands) if (power[f]!![k] > limit[f]!![k]) { val w = power[f]!![k].pow(0.3); all += w; if (k >= first) sum += w }
    return sum / all
  }

  fun away(other: FloatArray): Double {
    var sum = 0.0
    var all = 1e-12
    for (f in 0 until frames) {
      val (r, i) = notes(other, f)
      val a = re[f]!!; val b = im[f]!!
      val now = byBand { r[it] * r[it] + i[it] * i[it] }
      val wrong = byBand { (r[it] - a[it]).let { d -> d * d } + (i[it] - b[it]).let { d -> d * d } }
      for (k in 0 until bands) {
        val hidden = limit[f]!![k]
        val was = power[f]!![k]
        val loud = maxOf(was, now[k])
        if (loud <= hidden) continue
        // The ear feels ten times the power as about twice as loud.
        val weight = loud.pow(0.3)
        sum += weight * (min(12.0, abs(10 * log10((was + hidden) / (now[k] + hidden)))) + 10 * log10(1 + wrong[k] / hidden))
        all += weight
      }
    }
    return sum / all
  }
}

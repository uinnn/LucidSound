package net.vernearth.sound

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** Samples in each second, the same of the game. */
internal const val RATE = 44100
internal fun samples(seconds: Double) = (seconds * RATE).toInt()

private val SINE = DoubleArray(8193) { sin(2 * PI * it / 8192) }
/** The sine of a number of turns. */
internal fun wave(turns: Double): Double {
  val at = (turns - floor(turns)) * 8192
  val i = at.toInt()
  return SINE[i] + (SINE[i + 1] - SINE[i]) * (at - i)
}

/** Goes to the notes of a sound and back. */
internal class Fourier private constructor(val size: Int) {
  private val cos = DoubleArray(size / 2) { cos(2 * PI * it / size) }
  private val sin = DoubleArray(size / 2) { sin(2 * PI * it / size) }

  fun run(re: DoubleArray, im: DoubleArray, back: Boolean = false) {
    var j = 0
    for (i in 1 until size) {
      var bit = size shr 1
      while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
      j = j or bit
      if (i < j) { val a = re[i]; re[i] = re[j]; re[j] = a; val b = im[i]; im[i] = im[j]; im[j] = b }
    }
    val sign = if (back) 1 else -1
    var half = 1
    while (half < size) {
      val jump = size / (half * 2)
      for (start in 0 until size step half * 2) for (k in 0 until half) {
        val a = start + k
        val b = a + half
        val wr = cos[k * jump]
        val wi = sign * sin[k * jump]
        val r = re[b] * wr - im[b] * wi
        val i = re[b] * wi + im[b] * wr
        re[b] = re[a] - r; im[b] = im[a] - i
        re[a] += r; im[a] += i
      }
      half *= 2
    }
    if (back) for (i in 0 until size) { re[i] /= size.toDouble(); im[i] /= size.toDouble() }
  }

  companion object {
    private val known = ConcurrentHashMap<Int, Fourier>()
    private val windows = ConcurrentHashMap<Int, DoubleArray>()
    fun of(size: Int): Fourier = known.computeIfAbsent(size) { Fourier(it) }
    fun atLeast(size: Int): Fourier = of(if (size <= 2) 2 else Integer.highestOneBit(size - 1) * 2)
    fun window(size: Int): DoubleArray = windows.computeIfAbsent(size) { n -> DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / n) } }
  }
}

/** Fills in the other half, that in a real sound mirrors the first one. */
internal fun mirror(re: DoubleArray, im: DoubleArray) {
  val n = re.size
  im[0] = 0.0; im[n / 2] = 0.0
  for (k in 1 until n / 2) { re[n - k] = re[k]; im[n - k] = -im[k] }
}

/** Changes the strength of each note along the time: [gain] gets the note, in Hz, and the sample. */
internal inline fun DoubleArray.shape(size: Int = 1024, gain: (hz: Double, at: Int) -> Double): DoubleArray {
  val fourier = Fourier.of(size)
  val window = Fourier.window(size)
  val out = DoubleArray(this.size)
  val re = DoubleArray(size)
  val im = DoubleArray(size)
  var start = -size + size / 4
  while (start < this.size) {
    for (i in 0 until size) { val at = start + i; re[i] = if (at in indices) this[at] * window[i] else 0.0; im[i] = 0.0 }
    fourier.run(re, im)
    val middle = (start + size / 2).coerceIn(0, this.size - 1)
    for (k in 0..size / 2) { val g = gain(k * RATE.toDouble() / size, middle); re[k] *= g; im[k] *= g }
    mirror(re, im)
    fourier.run(re, im, back = true)
    for (i in max(0, -start) until min(size, this.size - start)) out[start + i] += re[i] * window[i] / 1.5
    start += size / 4
  }
  return out
}

/** Keeps only the notes between two that can move. */
internal inline fun DoubleArray.band(size: Int = 1024, low: (Int) -> Double, high: (Int) -> Double): DoubleArray {
  var last = -1
  var a = 0.0
  var b = 0.0
  return shape(size) { hz, at ->
    if (at != last) { last = at; a = low(at); b = high(at) }
    val f = max(hz, 1.0)
    1 / sqrt((1 + (a / f).pow(6)) * (1 + (f / b).pow(5)))
  }
}
internal fun DoubleArray.band(low: Double, high: Double) = band(low = { low }, high = { high })

/** The notes of each instant, to be changed or mixed with others, and then heard again. */
internal class Frames(val size: Int, val length: Int, val re: Array<DoubleArray>, val im: Array<DoubleArray>) {
  val count get() = re.size
  fun strength(frame: Int, k: Int) = sqrt(re[frame][k] * re[frame][k] + im[frame][k] * im[frame][k])

  fun sound(length: Int): DoubleArray {
    val fourier = Fourier.of(size)
    val window = Fourier.window(size)
    val out = DoubleArray(length)
    val weight = DoubleArray(length)
    val r = DoubleArray(size)
    val i = DoubleArray(size)
    for (frame in 0 until count) {
      re[frame].copyInto(r); im[frame].copyInto(i)
      mirror(r, i)
      fourier.run(r, i, back = true)
      val start = frame * (size / 4) - size / 2
      for (k in max(0, -start) until min(size, length - start)) { out[start + k] += r[k] * window[k] * size / 2; weight[start + k] += window[k] * window[k] }
    }
    for (k in out.indices) if (weight[k] > 1e-3) out[k] /= weight[k]
    return out
  }

  companion object {
    fun of(sound: DoubleArray, size: Int): Frames {
      val fourier = Fourier.of(size)
      val window = Fourier.window(size)
      val count = sound.size / (size / 4) + 2
      val re = Array(count) { DoubleArray(size / 2 + 1) }
      val im = Array(count) { DoubleArray(size / 2 + 1) }
      val r = DoubleArray(size)
      val i = DoubleArray(size)
      for (frame in 0 until count) {
        val start = frame * (size / 4) - size / 2
        for (k in 0 until size) { r[k] = sound.getOrElse(start + k) { 0.0 } * window[k] * 2 / size; i[k] = 0.0 }
        fourier.run(r, i)
        r.copyInto(re[frame], 0, 0, size / 2 + 1); i.copyInto(im[frame], 0, 0, size / 2 + 1)
      }
      return Frames(size, sound.size, re, im)
    }
  }
}

/** Every sample of one passes through the other: a hit through a body, or a voice through a cave. */
internal fun DoubleArray.through(body: DoubleArray): DoubleArray {
  val fourier = Fourier.atLeast(size + body.size)
  val re = copyOf(fourier.size); val im = DoubleArray(fourier.size)
  // Two real sounds at once: one in each part of the numbers.
  body.copyInto(im)
  fourier.run(re, im)
  val n = fourier.size
  val r = DoubleArray(n); val i = DoubleArray(n)
  for (k in 0 until n) {
    val m = (n - k) and (n - 1)
    val ar = (re[k] + re[m]) / 2; val ai = (im[k] - im[m]) / 2
    val br = (im[k] + im[m]) / 2; val bi = (re[m] - re[k]) / 2
    r[k] = ar * br - ai * bi; i[k] = ar * bi + ai * br
  }
  fourier.run(r, i, back = true)
  return r.copyOf(size + body.size)
}

private inline fun DoubleArray.passes(order: Int, hz: Double, high: Boolean): DoubleArray {
  val w = tan(PI * hz.coerceIn(1.0, RATE * 0.49) / RATE)
  var out = this
  for (k in 1..order / 2) {
    val q = 2 * sin((2 * k - 1) * PI / (2 * order))
    val a0 = 1 + q * w + w * w
    val b0 = (if (high) 1.0 else w * w) / a0
    val b1 = if (high) -2 * b0 else 2 * b0
    val a1 = 2 * (w * w - 1) / a0
    val a2 = (1 - q * w + w * w) / a0
    val from = out
    var z1 = 0.0; var z2 = 0.0
    out = DoubleArray(size) { i -> val x = from[i]; val y = b0 * x + z1; z1 = b1 * x - a1 * y + z2; z2 = b0 * x - a2 * y; y }
  }
  if (order % 2 == 1) {
    val b0 = (if (high) 1.0 else w) / (1 + w)
    val b1 = if (high) -b0 else b0
    val a1 = (w - 1) / (1 + w)
    val from = out
    var z = 0.0
    out = DoubleArray(size) { i -> val x = from[i]; val y = b0 * x + z; z = b1 * x - a1 * y; y }
  }
  return out
}
internal fun DoubleArray.below(hz: Double, order: Int = 2) = passes(order, hz, high = false)
internal fun DoubleArray.above(hz: Double, order: Int = 2) = passes(order, hz, high = true)

// --- numbers along the time
internal inline fun sound(size: Int, make: (Int) -> Double) = DoubleArray(size) { make(it) }
internal inline fun DoubleArray.change(make: (Double, Int) -> Double) = DoubleArray(size) { make(this[it], it) }
internal fun DoubleArray.peak(): Double { var most = 0.0; for (v in this) most = max(most, abs(v)); return most }
internal fun DoubleArray.strength(): Double { var sum = 0.0; for (v in this) sum += v * v; return sqrt(sum / max(1, size)) }
internal fun DoubleArray.scaled(by: Double) = change { v, _ -> v * by }
internal fun DoubleArray.even() = scaled(1 / max(peak(), 1e-12))
internal fun DoubleArray.steady() = scaled(1 / max(strength(), 1e-12))
internal fun DoubleArray.add(other: DoubleArray, at: Int = 0, by: Double = 1.0) { for (i in max(0, -at) until min(other.size, size - at)) this[at + i] += other[i] * by }
internal fun DoubleArray.repeated(length: Int) = if (isEmpty()) DoubleArray(length) else DoubleArray(length) { this[it % size] }

/** The mean of the [wide] samples around each one. */
internal fun DoubleArray.mean(wide: Int): DoubleArray {
  val before = wide / 2
  val sums = DoubleArray(size + 1)
  for (i in indices) sums[i + 1] = sums[i] + this[i]
  return DoubleArray(size) { (sums[min(size, it - before + wide)] - sums[max(0, it - before)]) / wide }
}
/** How loud the sound is in each instant. */
internal fun DoubleArray.envelope(): DoubleArray {
  val wide = samples(0.012) or 1
  return change { v, _ -> v * v }.mean(wide).mean(wide).mean(wide).let { e -> e.change { v, _ -> sqrt(max(0.0, v)) } }
}
/** The biggest value from [reach] before to [reach] after. */
internal fun DoubleArray.highest(reach: Int): DoubleArray {
  val queue = IntArray(size + 1)
  var head = 0; var tail = 0
  var next = 0
  return DoubleArray(size) { i ->
    while (next < size && next <= i + reach) { while (tail > head && this[queue[tail - 1]] <= this[next]) tail--; queue[tail++] = next++ }
    while (queue[head] < i - reach) head++
    this[queue[head]]
  }
}

/** Passes softly through the values, without going over them. With [notes], each octave takes the same time. */
internal fun curve(values: DoubleArray, size: Int, notes: Boolean): DoubleArray {
  if (values.size == 1 || size < 2) return DoubleArray(size) { values[0] }
  val v = if (notes) DoubleArray(values.size) { ln(max(values[it], 1e-3)) } else values
  val last = v.size - 1
  val d = DoubleArray(v.size)
  val s = DoubleArray(last) { v[it + 1] - v[it] }
  if (last == 1) d.fill(s[0]) else {
    for (i in 1 until last) d[i] = if (s[i - 1] * s[i] <= 0) 0.0 else 2 * s[i - 1] * s[i] / (s[i - 1] + s[i])
    fun end(a: Double, b: Double): Double { val e = (3 * a - b) / 2; return if (e * a <= 0) 0.0 else if (a * b <= 0 && abs(e) > 3 * abs(a)) 3 * a else e }
    d[0] = end(s[0], s[1]); d[last] = end(s[last - 1], s[last - 2])
  }
  return DoubleArray(size) { n ->
    val x = n.toDouble() / (size - 1) * last
    val i = min(x.toInt(), last - 1)
    val t = x - i
    val y = v[i] * (1 + 2 * t) * (1 - t) * (1 - t) + d[i] * t * (1 - t) * (1 - t) + v[i + 1] * t * t * (3 - 2 * t) + d[i + 1] * t * t * (t - 1)
    if (notes) exp(y) else y
  }
}

/** A value that wanders around 0, [rate] times each second. */
internal fun drift(size: Int, rate: Double, dice: Dice): DoubleArray {
  val count = max(4, (size.toDouble() / RATE * rate).toInt() + 4)
  val v = DoubleArray(count) { dice.normal() }
  // A smooth line through all the points.
  val bend = DoubleArray(count); val c = DoubleArray(count)
  for (i in 1 until count - 1) { val k = 1 / (4 - c[i - 1]); c[i] = k; bend[i] = (6 * (v[i - 1] - 2 * v[i] + v[i + 1]) - bend[i - 1]) * k }
  for (i in count - 2 downTo 1) bend[i] -= c[i] * bend[i + 1]
  return DoubleArray(size) { n ->
    val x = n.toDouble() / RATE * rate
    val i = min(x.toInt(), count - 2)
    val b = x - i
    val a = 1 - b
    a * v[i] + b * v[i + 1] + ((a * a * a - a) * bend[i] + (b * b * b - b) * bend[i + 1]) / 6
  }
}

internal enum class Hiss { WHITE, PINK, BROWN }
internal fun hiss(size: Int, dice: Dice, kind: Hiss = Hiss.WHITE): DoubleArray {
  if (kind == Hiss.WHITE) return DoubleArray(size) { dice.normal() }
  val fourier = Fourier.atLeast(size)
  val re = DoubleArray(fourier.size) { dice.normal() }; val im = DoubleArray(fourier.size)
  fourier.run(re, im)
  for (k in 0..fourier.size / 2) { val f = max(k * RATE.toDouble() / fourier.size, 20.0); val g = if (kind == Hiss.PINK) 1 / sqrt(f) else 1 / f; re[k] *= g; im[k] *= g }
  mirror(re, im)
  fourier.run(re, im, back = true)
  return re.copyOf(size)
}

/** Reads the sound faster or slower: the note and the time change together. */
internal fun DoubleArray.faster(times: Double): DoubleArray {
  if (abs(times - 1) < 1e-3) return this
  val from = if (times > 1.05) below(RATE / 2 / times * 0.9, 4) else this
  return DoubleArray(max(1, (size / times).toInt())) { from.at(it * times) }
}
internal fun DoubleArray.at(place: Double): Double {
  val i = place.toInt()
  if (place < 0 || i >= size) return 0.0
  val next = if (i + 1 < size) this[i + 1] else this[i]
  return this[i] + (next - this[i]) * (place - i)
}
/** Bends the note by some semitones at each instant. */
internal inline fun DoubleArray.bent(by: (Int) -> Double): DoubleArray {
  var place = 0.0
  return DoubleArray(size) { i -> place += 2.0.pow(by(i) / 12); at(place) }
}
/** Longer, with the same note. */
internal fun DoubleArray.stretched(times: Double): DoubleArray {
  val from = Frames.of(this, 2048)
  val bins = 1025
  val count = ((from.count - 1.001) * times).toInt() + 1
  val turn = DoubleArray(bins)
  val re = Array(count) { DoubleArray(bins) }; val im = Array(count) { DoubleArray(bins) }
  for (j in 0 until count) {
    val place = min(j / times, from.count - 1.001)
    val i = place.toInt()
    val f = place - i
    for (k in 0 until bins) {
      val angle = kotlin.math.atan2(from.im[i][k], from.re[i][k])
      if (j == 0) turn[k] = angle
      val strong = (1 - f) * from.strength(i, k) + f * from.strength(i + 1, k)
      re[j][k] = strong * cos(turn[k]); im[j][k] = strong * sin(turn[k])
      val normal = 2 * PI * k * 512 / 2048
      var d = kotlin.math.atan2(from.im[i + 1][k], from.re[i + 1][k]) - angle - normal
      d -= 2 * PI * Math.rint(d / 2 / PI)
      turn[k] += normal + d
    }
  }
  return Frames(2048, size, re, im).sound(max(1, (size * times).toInt()))
}
/** Another note, with the same time. */
internal fun DoubleArray.tuned(semitones: Double): DoubleArray {
  val times = 2.0.pow(semitones / 12)
  return copyOf(size + 2048).stretched(times).faster(times).copyOf(size + 400)
}
/** Raises or lowers, in dB, the low, the middle and the high notes. */
internal fun DoubleArray.balanced(low: Double, middle: Double, high: Double): DoubleArray {
  val fourier = Fourier.atLeast(size + 4096)
  val re = copyOf(fourier.size); val im = DoubleArray(fourier.size)
  fourier.run(re, im)
  for (k in 0..fourier.size / 2) {
    val f = max(k * RATE.toDouble() / fourier.size, 1.0)
    val l = 1 / (1 + (f / 220).pow(2)); val h = 1 / (1 + (3000 / f).pow(2))
    val g = 10.0.pow((low * l + high * h + middle * (1 - l) * (1 - h)) / 20)
    re[k] *= g; im[k] *= g
  }
  mirror(re, im)
  fourier.run(re, im, back = true)
  return re.copyOf(size)
}

/** Lowers only what goes over [top], a bit before it comes, so that it does not crack. */
internal fun DoubleArray.limited(top: Double = 0.89): DoubleArray {
  val reach = samples(0.004)
  val need = change { v, _ -> max(abs(v), 1e-9) }.highest(reach).let { h -> h.change { v, _ -> min(1.0, top / v) } }
  val wide = reach / 2 or 1
  val quick = need.change { v, _ -> v - 1 }.mean(wide).mean(wide).mean(wide)
  val keep = exp(-1 / (0.05 * RATE))
  var slow = 0.0
  return change { v, i -> slow = slow * keep + (need[i] - 1) * (1 - keep); (v * (1 + min(slow, quick[i]))).coerceIn(-top, top) }
}
/** How loud a person feels it: the lows count less, and what counts is the strongest third of a second. */
internal fun DoubleArray.loudness(): Double {
  val body = above(120.0, 1); val air = above(2000.0, 1)
  return sqrt(max(1e-18, body.change { v, i -> (v + 0.5 * air[i]).let { it * it } }.mean(min(size, samples(0.3))).max()))
}
/** The last touch, the same for all: no rumble that only takes room, the same loudness, and no crack. */
internal fun DoubleArray.finished(): DoubleArray {
  val clean = above(28.0).reversedArray().above(28.0).reversedArray()
  var by = 0.2 / clean.loudness()
  val peak = clean.peak() * by
  if (peak > 2.6) by *= 2.6 / peak
  return (if (peak > 1.2) clean.change { v, _ -> kotlin.math.tanh(v * by * 0.8) / 0.8 } else clean.scaled(by)).limited()
}

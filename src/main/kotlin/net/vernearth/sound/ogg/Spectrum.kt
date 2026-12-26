package net.vernearth.sound.ogg

import net.vernearth.sound.Fourier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Turns [size] samples into size / 2 notes, so that neighbours that overlap by half give the sound back. */
internal class Spectrum(val size: Int) {
  private val turnRe = DoubleArray(size) { cos(PI * it / size) }
  private val turnIm = DoubleArray(size) { -sin(PI * it / size) }
  private val lastRe = DoubleArray(size / 2) { cos(2 * PI / size * (0.5 + size / 4) * (it + 0.5)) }
  private val lastIm = DoubleArray(size / 2) { -sin(2 * PI / size * (0.5 + size / 4) * (it + 0.5)) }
  private val rootRe = DoubleArray(size / 2) { cos(2 * PI * it / size) }
  private val rootIm = DoubleArray(size / 2) { -sin(2 * PI * it / size) }
  private val bits = 31 - size.countLeadingZeroBits()
  private val re = DoubleArray(size)
  private val im = DoubleArray(size)

  fun of(samples: DoubleArray, out: DoubleArray) {
    for (i in 0 until size) {
      val to = Integer.reverse(i) ushr (32 - bits)
      re[to] = samples[i] * turnRe[i]
      im[to] = samples[i] * turnIm[i]
    }
    var half = 1
    while (half < size) {
      val jump = size / (half * 2)
      for (start in 0 until size step half * 2) for (k in 0 until half) {
        val a = start + k
        val b = a + half
        val wr = rootRe[k * jump]
        val wi = rootIm[k * jump]
        val r = re[b] * wr - im[b] * wi
        val i = re[b] * wi + im[b] * wr
        re[b] = re[a] - r
        im[b] = im[a] - i
        re[a] += r
        im[a] += i
      }
      half *= 2
    }
    for (k in 0 until size / 2) out[k] = (re[k] * lastRe[k] - im[k] * lastIm[k]) * 4 / size
  }

  /** The way back, as the reader of the file does it, still without the window. */
  fun back(notes: DoubleArray): DoubleArray {
    val first = 0.5 + size / 4
    val r = DoubleArray(size); val i = DoubleArray(size)
    for (k in 0 until size / 2) { val a = 2 * PI / size * first * k; r[k] = notes[k] * cos(a); i[k] = notes[k] * sin(a) }
    Fourier.of(size).run(r, i, back = true)
    return DoubleArray(size) { val a = PI * (it + first) / size; (r[it] * cos(a) - i[it] * sin(a)) * size }
  }
}

package net.vernearth.sound.ogg

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Writes sounds as `.ogg` Vorbis, the only format that the game plays, with nothing from outside.
 * Always one channel: a sound of two channels does not get weaker with distance in the game.
 */
object Ogg {
  private const val SHORT = 256
  private const val LONG = 2048
  private const val EMPTY = 1e-7

  private class Block(val size: Int, val curve: Floor.Curve?, val numbers: IntArray)

  /**
   * [samples] go from -1 to 1. [quality] goes from 0, small and rough, to 1, big and faithful.
   * The same samples always give the same bytes, so the resource pack only changes when the sound does.
   */
  fun encode(samples: FloatArray, rate: Int = 44100, quality: Double = 0.5): ByteArray {
    require(samples.isNotEmpty()) { "The sound is empty." }
    require(rate in 8000..192000) { "A sound cannot have $rate samples per second. Use 8000 to 192000, such as 44100." }
    require(quality in 0.0..1.0) { "The quality goes from 0 to 1, not $quality." }
    for (i in samples.indices) require(samples[i].isFinite()) { "The sample $i is not a number." }

    val sizes = sizes(samples, rate)
    val floors = arrayOf(Floor(SHORT / 2, rate, 8), Floor(LONG / 2, rate, 32))
    val notes = arrayOf(Notes(SHORT / 2, 8), Notes(LONG / 2, 16))
    val blocks = blocks(samples, rate, quality, sizes, floors)
    for (block in blocks) block.curve?.let {
      val kind = if (block.size == LONG) 1 else 0
      floors[kind].count(it)
      notes[kind].count(block.numbers)
    }
    val books = floors.map { it.book } + notes.flatMap { it.books }
    books.forEach { it.build() }

    val pages = Pages(samples.contentHashCode())
    pages.packet(start(rate), 0)
    pages.page(false)
    pages.packet(Bits().apply { put(3, 8); text("vorbis"); put(VENDOR.length, 32); text(VENDOR); put(0, 32); flag(true) }.bytes(), 0)
    pages.packet(setup(floors, notes, books), 0)
    pages.page(false)
    var time = 0L
    for ((i, block) in blocks.withIndex()) {
      val before = blocks.getOrNull(i - 1)?.size ?: block.size
      val after = blocks.getOrNull(i + 1)?.size ?: block.size
      if (i > 0) time += before / 4 + block.size / 4
      val kind = if (block.size == LONG) 1 else 0
      val bits = Bits()
      bits.put(0, 1)
      bits.put(kind, 1)
      if (kind == 1) { bits.flag(before == LONG); bits.flag(after == LONG) }
      bits.flag(block.curve != null)
      if (block.curve != null) {
        floors[kind].put(bits, block.curve)
        notes[kind].put(bits, block.numbers)
      }
      pages.packet(bits.bytes(), minOf(time, samples.size.toLong()))
      // The reader of the game only cuts what is left at the end if it learned the time in a page before the last.
      if (i == 0) pages.page(false)
    }
    pages.page(true)
    return pages.bytes()
  }

  /** Long blocks hear the notes better. Short ones, around each hit, keep its noise from being heard before it. */
  private fun sizes(samples: FloatArray, rate: Int): IntArray {
    val hop = 64
    val energy = DoubleArray(samples.size / hop + 2)
    for (i in 1 until samples.size) { val d = (samples[i] - samples[i - 1]).toDouble(); energy[i / hop + 1] += d * d }
    val hits = BooleanArray(energy.size) { i ->
      var past = 1e-6
      for (back in 1..12) past = maxOf(past, energy.getOrElse(i - back) { 0.0 } * (1 - back * 0.04))
      energy[i] > past * 7 && i > 0
    }
    val out = ArrayList<Int>()
    var center = 0
    var end = 0
    while (end < samples.size) {
      val before = out.lastOrNull()
      val next = if (before == null) 0 else center + before / 4 + LONG / 4
      val from = (next - LONG / 2) / hop + 1
      val hit = (from..(next + LONG / 2) / hop + 1).any { it > 0 && it < hits.size && hits[it] }
      // The reader of the game plays part of a first long block that should not be heard.
      val size = if (hit || before == null) SHORT else LONG
      if (before != null) center += before / 4 + size / 4
      end = center
      out += size
    }
    return out.toIntArray()
  }

  private fun blocks(samples: FloatArray, rate: Int, quality: Double, sizes: IntArray, floors: Array<Floor>): List<Block> {
    val spectra = arrayOf(Spectrum(SHORT), Spectrum(LONG))
    val hearing = arrayOf(Hearing(SHORT / 2, rate, quality), Hearing(LONG / 2, rate, quality))
    val slopes = arrayOf(slope(SHORT / 2), slope(LONG / 2))
    val limits = DoubleArray(LONG / 2)
    val x = DoubleArray(LONG / 2)
    val piece = arrayOf(DoubleArray(SHORT), DoubleArray(LONG))
    var center = 0
    return sizes.indices.map { i ->
      val size = sizes[i]
      if (i > 0) center += sizes[i - 1] / 4 + size / 4
      val kind = if (size == LONG) 1 else 0
      val left = minOf(size, sizes.getOrElse(i - 1) { size }) / 2
      val right = minOf(size, sizes.getOrElse(i + 1) { size }) / 2
      val part = piece[kind]
      var loudest = 0.0
      for (k in 0 until size) {
        val sample = samples.getOrElse(center - size / 2 + k) { 0f }.toDouble()
        loudest = maxOf(loudest, abs(sample))
        part[k] = sample * rise(slopes, k - (size / 4 - left / 2), left) * rise(slopes, size * 3 / 4 + right / 2 - 1 - k, right)
      }
      if (loudest < EMPTY) return@map Block(size, null, IntArray(0))
      spectra[kind].of(part, x)
      hearing[kind].limits(x, limits)
      val curve = floors[kind].curve(limits)
      Block(size, curve, numbers(x, curve.steps, size / 2, if (kind == 1) 16 else 8, minOf(size / 2, (size.toLong() * 17500 / rate).toInt())))
    }
  }

  private fun slope(length: Int) = DoubleArray(length) { val s = sin((it + 0.5) / length * PI / 2); sin(PI / 2 * s * s) }

  private fun rise(slopes: Array<DoubleArray>, at: Int, length: Int): Double =
    if (at < 0) 0.0 else if (at >= length) 1.0 else slopes[if (length == LONG / 2) 1 else 0][at]

  /** Whole numbers of steps. Where all the hiss would turn into silence, its strongest notes stay, so that it does not blink. */
  private fun numbers(x: DoubleArray, steps: DoubleArray, notes: Int, part: Int, top: Int): IntArray {
    val out = IntArray(notes)
    for (start in 0 until notes step part) {
      var real = 0.0
      var kept = 0.0
      for (k in start until minOf(start + part, top)) {
        val value = x[k] / steps[k]
        val number = (abs(value) + 0.42).toInt()
        out[k] = (if (value < 0) -number else number).coerceIn(-Notes.MOST, Notes.MOST)
        if (abs(value) < 1.5) { real += value * value; kept += number.toDouble() * number }
      }
      while (real > kept + 0.75) {
        var best = -1
        var most = 0.25
        for (k in start until minOf(start + part, top)) if (out[k] == 0 && abs(x[k] / steps[k]) > most) { best = k; most = abs(x[k] / steps[k]) }
        if (best < 0) break
        out[best] = if (x[best] < 0) -1 else 1
        kept++
      }
    }
    return out
  }

  private fun start(rate: Int) = Bits().apply {
    put(1, 8); text("vorbis"); put(0, 32); put(1, 8); put(rate, 32)
    put(0, 32); put(0, 32); put(0, 32)
    put(8, 4); put(11, 4); flag(true)
  }.bytes()

  private fun setup(floors: Array<Floor>, notes: Array<Notes>, books: List<Book>) = Bits().apply {
    put(5, 8); text("vorbis")
    put(books.size - 1, 8)
    books.forEach { it.write(this) }
    put(0, 6); put(0, 16)
    put(1, 6)
    floors.forEachIndexed { i, floor -> floor.write(this, i) }
    put(1, 6)
    notes.forEachIndexed { i, it -> it.write(this, 2 + i * notes[0].books.size) }
    put(1, 6)
    for (i in 0..1) { put(0, 16); flag(false); flag(false); put(0, 2); put(0, 8); put(i, 8); put(i, 8) }
    put(1, 6)
    for (i in 0..1) { put(i, 1); put(0, 16); put(0, 16); put(i, 8) }
    flag(true)
  }.bytes()

  private const val VENDOR = "SoundLibrary"
}

package net.vernearth.sound.ogg

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

/** The curve of steps of a block, drawn with a few points joined by lines, in units of [UNIT] dB. */
internal class Floor(private val notes: Int, rate: Int, wanted: Int) {
  /** The two ends and then the points, from the ones that split the curve in half to the small ones. */
  val points: IntArray
  private val low: IntArray
  private val high: IntArray
  private val order: IntArray

  init {
    val top = Hearing.bark(rate / 2.0)
    val inside = (1 until notes).filter { k -> val f = { n: Int -> (Hearing.bark(n * rate / 2.0 / notes) / top * (wanted + 1)).toInt() }; f(k) != f(k - 1) }.take(wanted)
    val ranked = ArrayList<Int>()
    fun split(from: Int, to: Int): List<List<Int>> {
      val levels = ArrayList<List<Int>>()
      var now = listOf(from to to)
      while (now.isNotEmpty()) {
        val next = ArrayList<Pair<Int, Int>>()
        levels += now.map { (a, b) -> val m = (a + b) / 2; if (a < m) next += a to m; if (m + 1 < b) next += m + 1 to b; inside[m] }
        now = next
      }
      return levels
    }
    split(0, inside.size).forEach { ranked += it }
    points = intArrayOf(0, notes) + ranked
    low = IntArray(points.size) { i -> (0 until i).filter { points[it] < points[i] }.maxByOrNull { points[it] } ?: 0 }
    high = IntArray(points.size) { i -> (0 until i).filter { points[it] > points[i] }.minByOrNull { points[it] } ?: 1 }
    order = points.indices.sortedBy { points[it] }.toIntArray()
  }

  class Curve(val coded: IntArray, val steps: DoubleArray)

  fun curve(limits: DoubleArray): Curve {
    val coded = IntArray(points.size)
    val at = IntArray(points.size)
    val drawn = BooleanArray(points.size)
    for (i in points.indices) {
      val from = (points[i] - reach(i)).coerceIn(0, notes - 1)
      val to = (points[i] + reach(i)).coerceIn(from, notes - 1)
      var sum = 0.0
      for (k in from..to) sum += limits[k]
      val want = ((sum / (to - from + 1) + 139.453) / UNIT).roundToInt().coerceIn(0, RANGE - 1)
      if (i < 2) { at[i] = want; coded[i] = want; drawn[i] = true; continue }
      val guess = between(points[low[i]], at[low[i]], points[high[i]], at[high[i]], points[i])
      if (abs(want - guess) <= 1) { at[i] = guess; continue }
      val up = RANGE - guess
      val room = minOf(up, guess) * 2
      val away = want - guess
      coded[i] = when {
        away > 0 && away * 2 < room -> away * 2
        away < 0 && -away * 2 - 1 < room -> -away * 2 - 1
        up > guess -> want
        else -> RANGE - 1 - want
      }
      at[i] = want
      drawn[i] = true; drawn[low[i]] = true; drawn[high[i]] = true
    }
    val steps = DoubleArray(notes)
    var x = 0
    var y = at[0] * MULTIPLIER
    for (i in order) if (drawn[i] && i != 0) { line(x, y, points[i], at[i] * MULTIPLIER, steps); x = points[i]; y = at[i] * MULTIPLIER }
    return Curve(coded, steps)
  }

  private fun reach(i: Int): Int {
    val place = order.indexOf(i)
    val before = if (place > 0) points[i] - points[order[place - 1]] else 0
    val after = if (place < order.size - 1) points[order[place + 1]] - points[i] else 0
    return maxOf(before, after) / 3
  }

  private fun between(x0: Int, y0: Int, x1: Int, y1: Int, x: Int): Int {
    val away = abs(y1 - y0) * (x - x0) / (x1 - x0)
    return if (y1 < y0) y0 - away else y0 + away
  }

  /** The line of the format, drawn only with whole numbers so that every reader gets the same one. */
  private fun line(x0: Int, y0: Int, x1: Int, y1: Int, out: DoubleArray) {
    val dx = x1 - x0
    val base = (y1 - y0) / dx
    val extra = abs(y1 - y0) - abs(base) * dx
    var y = y0
    var error = 0
    for (x in x0 until minOf(x1, notes)) {
      out[x] = LEVELS[y]
      error += extra
      y += base
      if (error >= dx) { error -= dx; y += if (y1 < y0) -1 else 1 }
    }
  }

  fun write(bits: Bits, book: Int) {
    val groups = (points.size - 2) / 8
    bits.put(1, 16)
    bits.put(groups, 5)
    repeat(groups) { bits.put(0, 4) }
    bits.put(7, 3)
    bits.put(0, 2)
    bits.put(book + 1, 8)
    bits.put(MULTIPLIER - 1, 2)
    val width = 31 - notes.countLeadingZeroBits()
    bits.put(width, 4)
    for (i in 2 until points.size) bits.put(points[i], width)
  }

  fun count(curve: Curve, book: Book) { for (i in 2 until points.size) book.count(curve.coded[i]) }

  fun put(bits: Bits, curve: Curve, book: Book) {
    bits.put(curve.coded[0], 7)
    bits.put(curve.coded[1], 7)
    for (i in 2 until points.size) book.put(bits, curve.coded[i])
  }

  companion object {
    const val MULTIPLIER = 2
    const val RANGE = 128
    fun book() = Book(RANGE)
    const val UNIT = 0.546875 * MULTIPLIER
    val LEVELS = DoubleArray(256) { 10.0.pow((it - 255) * 0.546875 / 20) }
  }
}

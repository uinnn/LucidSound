package net.vernearth.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Ways of playing with a bow. Most follow the real thing: hair that grabs the string and lets it go, once each turn, and a box that rings. */
internal object Bows {
  /**
   * [real] is how much comes from the bow that grabs, and the rest from added harmonics. [press] is the weight of the hand, [place] how far from the
   * bridge, [hair] the noise, [rise] the start, [top] where the shine ends, [vibrato] in semitones and [swell] how much each note grows.
   */
  class Way(val real: Double, val press: Double, val place: Double, val hair: Double, val rise: Double, val top: Double, val vibrato: Double, val swell: Double, val air: Double)
  val WAYS = linkedMapOf(
    "wood" to Way(0.0, 0.5, 0.13, 0.10, 0.10, 6000.0, 0.22, 0.25, 1.0),
    "string" to Way(1.0, 0.74, 0.135, 0.05, 0.07, 6500.0, 0.20, 0.15, 1.0),
    "soft" to Way(1.0, 0.5, 0.17, 0.035, 0.16, 2900.0, 0.16, 0.35, 1.3),
    "singing" to Way(0.5, 0.74, 0.14, 0.04, 0.11, 5000.0, 0.34, 0.5, 1.5),
    "close" to Way(1.0, 0.75, 0.10, 0.16, 0.045, 8000.0, 0.18, 0.15, 0.35),
  )
  /** The first notes of each box, as note, strength and how long it rings, and where the bridge shines. */
  private class Box(val shine: Double, val notes: List<Triple<Double, Double, Double>>)
  private val BOXES = mapOf(
    "violin" to Box(2600.0, listOf(Triple(275.0, 0.9, 14.0), Triple(405.0, 0.35, 20.0), Triple(465.0, 1.0, 26.0), Triple(545.0, 1.1, 28.0), Triple(700.0, 0.4, 25.0), Triple(890.0, 0.55, 28.0), Triple(1150.0, 0.5, 28.0))),
    "viola" to Box(1900.0, listOf(Triple(218.0, 0.9, 14.0), Triple(345.0, 0.9, 22.0), Triple(425.0, 1.0, 26.0), Triple(560.0, 0.5, 25.0), Triple(740.0, 0.55, 26.0), Triple(980.0, 0.5, 28.0))),
    "cello" to Box(1350.0, listOf(Triple(98.0, 0.9, 12.0), Triple(145.0, 0.5, 18.0), Triple(176.0, 1.0, 22.0), Triple(203.0, 1.0, 22.0), Triple(300.0, 0.6, 22.0), Triple(430.0, 0.55, 24.0), Triple(620.0, 0.5, 26.0))),
  )
  private val RINGS = BOXES.mapValues { (name, box) ->
    val random = java.util.Random(name.hashCode().toLong())
    val y = DoubleArray(samples(0.16))
    for ((hz, loud, sharp) in box.notes) Material.ring(y, hz, loud * hz / 500, sharp / (PI * hz), 0.25, y.size)
    var hz = box.notes.last().first * 1.15
    while (hz < 9000) {
      val near = exp(-(ln(hz / box.shine) / 0.55).pow(2))
      Material.ring(y, hz, (0.12 + (when (name) { "violin" -> 0.42; "viola" -> 0.32; else -> 0.2 }) * near) * (0.75 + 0.5 * random.nextDouble()) * (if (random.nextBoolean()) 1 else -1) * (hz / 500).pow(0.6), 15 / (PI * hz), 0.25, y.size)
      hz *= 1.035 + 0.05 * random.nextDouble()
    }
    y.scaled(1 / sqrt(y.sumOf { it * it })).also { it[0] += 0.22 }
  }

  fun box(work: Work, name: String, y: DoubleArray): DoubleArray {
    val way = WAYS[work.options["bow"]]!!
    return y.through(RINGS[name]!!).below(way.top).below(min(16000.0, way.top * 2.2), 1)
  }
  fun air(work: Work): Double? = WAYS[work.options["bow"]]?.air

  fun play(work: Work, hz: Double, held: Double): DoubleArray = with(work) {
    val style = WAYS[options["bow"]]!!
    val fall = 0.22
    val size = samples(held + fall)
    val path = way
    val (much, rate) = options["vibrato"]?.split('x')?.map { it.toDouble() } ?: listOf(style.vibrato, dice.between(5.2, 5.8))
    // When each note starts: the hand waits before it shakes, and the bow gives each one a shape.
    val since = DoubleArray(size)
    var last = 0
    for (i in 0 until size) { if (path != null && i > 400 && abs(path[min(i, path.size - 1)] - path[min(i - 400, path.size - 1)]) > 0.25) last = i; since[i] = (i - last).toDouble() / RATE }
    val slow = drift(3.0, size); val quick = drift(30.0, size)
    var shake = 0.0; var depth = 0.0
    val note = sound(size) {
      shake += rate * (1 + 0.07 * slow[it]) / RATE
      depth += (((since[it] - 0.12) / 0.3).coerceIn(0.0, 1.0) - depth) * 0.0004
      hz * 2.0.pow(((path?.get(min(it, path.size - 1)) ?: 0.0) + much * depth * (1 + 0.2 * slow[it]) * sin(2 * PI * shake) + 0.03 * slow[it] + 0.02 * quick[it]) / 12)
    }
    val loud = sound(size) {
      val t = it.toDouble() / RATE
      val grow = 1 - style.swell + style.swell * sin(PI * (0.15 + 0.7 * min(1.0, since[it] / 0.7)))
      val touch = 1 - 0.22 * exp(-since[it] / 0.03) * (if (last > 0 && t > 0.1) 1.0 else 0.0)
      min(1.0, t / style.rise).let { x -> x * x * (3 - 2 * x) } * grow * touch * (1 + 0.05 * slow[it])
    }
    val out = DoubleArray(size)
    if (style.real > 0) out.add(grabbed(note, loud, held, style).steady(), by = style.real)
    if (style.real < 1) out.add(added(note, loud, held, style).steady(), by = 1 - style.real)
    val end = samples(fall * 0.8)
    out.change { v, i -> v * min(1.0, (size - 1 - i).toDouble() / end) }
  }

  /** Two waves go along the string, one to each side of the bow. While the hair is slower than it can hold, both move together; then it slips. */
  private fun Work.grabbed(note: DoubleArray, loud: DoubleArray, held: Double, style: Way): DoubleArray {
    val more = 2
    val speed = RATE * more
    val room = 8192
    val neck = DoubleArray(room); val bridge = DoubleArray(room)
    // Thick strings lose their high notes sooner.
    val lose = (0.55 + 0.13 * ln(440 / note.average()) / ln(2.0)).coerceIn(0.5, 0.86)
    val slope = 5 - 4 * (style.press * (0.75 + 0.5 * hard)).coerceIn(0.05, 0.95)
    val hiss = hiss(size = note.size).band(300.0, 9000.0).steady()
    var kept = 0.0
    val full = DoubleArray(note.size * more)
    fun read(line: DoubleArray, at: Int, away: Double): Double { val p = at - away; val i = kotlin.math.floor(p).toInt(); val a = line[i and (room - 1)]; return a + (line[(i + 1) and (room - 1)] - a) * (p - i) }
    for (n in full.indices) {
      val i = n / more
      val all = (speed / note[i] - lose / (1 - lose)).coerceIn(8.0, room - 4.0)
      kept = (1 - lose) * read(bridge, n, max(1.0, all * style.place)) + lose * kept
      val fromBridge = -0.965 * kept
      val fromNeck = -read(neck, n, max(1.0, all * (1 - style.place)))
      val lifted = ((held - i.toDouble() / RATE) / 0.05).coerceIn(0.0, 1.0)
      val pull = loud[i] * (0.03 + 0.2 * (0.5 + 0.5 * hard)) * (1 + style.hair * hiss[i])
      val away = pull - (fromBridge + fromNeck)
      val grip = (abs(away * slope) + 0.75).pow(-4).coerceAtMost(1.0) * lifted
      val push = away * grip
      neck[n and (room - 1)] = fromBridge + push
      bridge[n and (room - 1)] = fromNeck + push
      full[n] = fromNeck + push
    }
    val clean = full.below(18000.0 / more, 4)
    return DoubleArray(note.size) { clean[it * more] }
  }

  /** The same movement written as harmonics, where each one breathes by itself. */
  private fun Work.added(note: DoubleArray, loud: DoubleArray, held: Double, style: Way): DoubleArray {
    val turn = turns(note.size) { note[it] }
    val out = DoubleArray(note.size)
    val alive = Array(7) { drift(4.0 + 2.0 * it, note.size) }
    val top = note.max()
    var h = 1
    while (h <= 45 && top * h < 15000) {
      val much = abs(sin(PI * h * style.place)).coerceAtLeast(0.15) / h
      val start = dice.next(); val own = alive[h % 7]
      for (i in out.indices) { val l = loud[i]; out[i] += much * wave(turn[i] * h + start) * (if (h < 4) l else l * l) * (1 + 0.3 * own[i]) }
      h++
    }
    val level = out.strength()
    val hiss = hiss(size = note.size).band(500.0, 7000.0).steady()
    return out.change { v, i -> (v + hiss[i] * level * style.hair * loud[i] * (0.4 + max(0.0, wave(turn[i])))) * ((held + 0.08 - i.toDouble() / RATE) / 0.1).coerceIn(0.0, 1.0) }
  }
}

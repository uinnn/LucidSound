package net.vernearth.sound

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Voices of animals and monsters. The cords are never regular, and the mouth moves. */
internal object Voice {
  /** The four notes that each position of the mouth makes stronger. */
  val MOUTH = mapOf("a" to doubleArrayOf(730.0, 1090.0, 2440.0, 3400.0), "o" to doubleArrayOf(520.0, 840.0, 2410.0, 3300.0), "u" to doubleArrayOf(310.0, 780.0, 2240.0, 3200.0),
    "e" to doubleArrayOf(530.0, 1840.0, 2480.0, 3500.0), "i" to doubleArrayOf(280.0, 2250.0, 2950.0, 3600.0), "m" to doubleArrayOf(240.0, 800.0, 2100.0, 3100.0))

  fun Work.throat(): DoubleArray {
    val rough = number("rough", 0.0) / 100
    val breath = number("breath", 15.0) / 100
    val head = number("size", 1.0)
    val jitter = number("jitter", 2.0) / 100
    val slow = drift(7.0); val quick = drift(55.0)
    val f = along("pitch", "90", true).change { v, i -> v * tune * max(0.2, 1 + 0.012 * slow[i] + jitter * quick[i]) }
    options["vibrato"]?.split('x')?.map { it.toDouble() }?.let { (much, rate) -> val d = drift(2.0); for (i in f.indices) f[i] *= 2.0.pow(much / 12 * wave(rate * i / RATE + d[i] * 0.5 / (2 * PI))) }

    val turn = turns { f[it] }
    val push = DoubleArray(turn.last().toInt() + 2) { ((1 + dice.normal() * (0.05 + 0.3 * rough)) * if (it % 2 == 0) 1 - 0.45 * rough else 1.0).coerceIn(0.1, 2.0) }
    val open = 0.62 - 0.15 * rough
    val flow = sound(size) { val p = turn[it] - turn[it].toInt(); if (p < open * 0.7) 0.5 - 0.5 * cos(PI * p / (open * 0.7)) else if (p < open) cos(PI / 2 * (p - open * 0.7) / (open * 0.3)) else 0.0 }
    var before = 0.0
    var source = sound(size) { val now = flow[it] * push[turn[it].toInt()]; (now - before).also { before = now } }.steady()
    if (rough > 0) {
      // The false cords flap over the voice: the growl.
      val d = drift(12.0)
      val flaps = turns { f[it] * 0.37 + 9 * d[it] }
      source = source.change { v, i -> v * (1 - rough * 0.75 * (0.5 + 0.5 * wave(flaps[i])).pow(1.5)) }
    }
    val air = hiss().above(300.0)
    source = source.change { v, i -> v * (1 - breath * 0.6) + air[i] * (0.25 + 0.75 * flow[i]) * breath * 0.9 }

    val shapes = (options["mouth"] ?: "a").split('>').map { MOUTH[it]!! }
    val rooms = Array(4) { k -> val d = drift(3.0); sound(size) { i ->
      val x = i.toDouble() / size * (shapes.size - 1); val s = min(x.toInt(), max(0, shapes.size - 2))
      (shapes[s][k] + (shapes[min(s + 1, shapes.size - 1)][k] - shapes[s][k]) * (x - s)) / head * (1 + 0.02 * d[i])
    } }
    var out = source
    for (k in 0..3) {
      val wide = WIDE[k] * (1 + rough) / head.pow(0.5)
      val from = out
      val c = -exp(-2 * PI * wide / RATE)
      var b = 0.0
      var y1 = 0.0; var y2 = 0.0
      out = sound(size) { if (it % 64 == 0) b = 2 * exp(-PI * wide / RATE) * cos(2 * PI * min(rooms[k][it], 20000.0) / RATE); val y = (1 - b - c) * from[it] + b * y1 + c * y2; y2 = y1; y1 = y; y }
    }
    // The lips throw the high notes forward, more than the cords lose them.
    val lips = out.above(900.0, 1); val teeth = out.above(2200.0, 1)
    out = out.change { v, i -> v + 2.6 * lips[i] + 5 * teeth[i] }.even()
    out.add(source.band(low = { rooms[1][it] * 1.6 }, high = { rooms[3][it] * 1.25 }).even(), by = 0.10 + 0.25 * rough + 0.2 * breath)
    if (head > 1.2) out.add(source.below(220 / head.pow(1.0 / 3)).even(), by = 0.35)
    return out
  }
  private val WIDE = doubleArrayOf(90.0, 110.0, 170.0, 260.0)

  internal class Who(val pitch: Double, val song: String, val mouth: String, val size: Double, val rough: Int, val breath: Int, val long: Double, val vibrato: String? = null, val jitter: Int = 2, val extra: List<String> = emptyList())
  internal class Mood(val song: String? = null, val rough: Int = 0, val breath: Int = 0, val long: Double = 1.0, val level: String = "0>0.8>1>0.9>0.5>0", val mouth: String? = null, val vibrato: String? = null, val jitter: Int = 0, val drive: Int = 0)
  val WHO = mapOf(
    "wolf" to Who(290.0, "1>1.9>2.1>2.05>1.9>1.2", "u>o>u>u", 0.95, 4, 18, 2.6, "0.25x5"),
    "beast" to Who(95.0, "0.8>1.2>1.1>0.7", "m>o>a>o>u", 1.6, 70, 35, 1.6),
    "dragon" to Who(52.0, "0.8>1.5>1.8>1.4>0.7", "m>a>a>e>o", 2.3, 88, 45, 3.0, extra = listOf(
      "throat for 2.8 pitch 160>300>330>210>140 mouth a>e>a size 1.7 rough 95 breath 70 jitter 9 level 0>0.6>1>0.5>0 volume 38",
      "flame for 2.6 at 0.5 level 0>1>0.9>0.3>0 drive 22 volume 55", "noise pink for 2.6 at 0.45 band 300..5000 level 0>0.8>1>0.3>0 volume 30")),
    "zombie" to Who(88.0, "0.8>1.05>0.95>1.1>0.7", "m>e>a>e>m", 1.12, 62, 62, 2.1, jitter = 13, extra = listOf("bubbles for 1.8 at 0.2 rate 38 size 180..600 level 0.3>1>0.4>0.8>0 volume 26")),
    "cat" to Who(430.0, "0.8>1.5>1.7>1.35>0.9", "m>i>a>o>u", 0.55, 6, 16, 0.95, "0.15x7"))
  val MOOD = mapOf(
    "calm" to Mood(), "angry" to Mood("1.05>1.35>1.25>0.95", 30, 5, 0.85, "0.6>1>1>0.7>0", drive = 26), "hurt" to Mood("1.35>2.1>1.5>0.95", 12, 10, 0.5, "1>1>0.5>0", "e>i>e>u"),
    "scared" to Mood("1.5>1.8>1.55>1.85>1.5>1.7", -25, 28, 0.75, "0.5>1>0.6>1>0.5>0.8>0", vibrato = "1.1x10"), "tired" to Mood("0.8>0.85>0.7", -30, 45, 1.25, "0>0.8>0.6>0.2>0", "m>u>m"),
    "dying" to Mood("1>1.1>0.75>0.5>0.33", 15, 40, 2.0, "0.9>1>0.6>0.45>0.2>0", jitter = 9))

  /** The lines of a creature with a mood. */
  fun lines(who: String, mood: String): List<String> {
    val w = WHO[who]!!
    val m = MOOD[mood]!!
    val song = (m.song ?: w.song).split('>').joinToString(">") { (Math.round(w.pitch * it.toDouble() * 10) / 10.0).toString() }
    val main = "throat for ${w.long * m.long} pitch $song mouth ${m.mouth ?: w.mouth} size ${w.size} rough ${(w.rough + m.rough).coerceIn(0, 96)} breath ${(w.breath + m.breath).coerceIn(0, 95)}" +
      " jitter ${w.jitter + m.jitter} level ${m.level}" + ((m.vibrato ?: w.vibrato)?.let { " vibrato $it" } ?: "") + (if (m.drive > 0) " drive ${m.drive}" else "")
    return listOf(main) + if (mood == "calm" || mood == "angry") w.extra else emptyList()
  }
}

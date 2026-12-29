package net.vernearth.sound

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SingerTest {
  private fun play(line: String): FloatArray { val book = SoundBook(mapOf("it" to line)); assertEquals(emptyList(), book.problems, line); return book.play("it")!! }
  private fun FloatArray.at(hz: Double, from: Int, count: Int): Double {
    var x = 0.0; var y = 0.0
    for (i in 0 until count) { val v = getOrElse(from + i) { 0f } * (0.5 - 0.5 * wave(i.toDouble() / count + 0.25)); x += v * wave(hz * i / RATE); y += v * wave(hz * i / RATE + 0.25) }
    return sqrt(x * x + y * y)
  }
  private fun FloatArray.between(low: Double, high: Double, from: Int, count: Int): Double { val y = DoubleArray(count) { getOrElse(from + it) { 0f }.toDouble() }.band(low, high); return y.strength() }

  @Test
  fun `each person sings in tune`() {
    for ((who, note) in mapOf("man" to "A3", "deep" to "A2", "woman" to "A4", "light" to "A4")) {
      val hz = note(note)!!
      val sound = play("sing $note:la ~ ~ every 0.4 voice $who vibrato 0x5")
      val best = (-80..80 step 4).maxBy { c -> (1..4).sumOf { sound.at(hz * it * Math.pow(2.0, c / 1200.0), 17640, 22050) } }
      assertTrue(abs(best) <= 16, "$who is $best cents away")
    }
  }

  @Test
  fun `the vowels are different mouths`() {
    fun bright(vowel: String) = play("sing A2:$vowel ~ ~ every 0.4").let { it.between(1800.0, 3200.0, 13230, 26460) / it.between(200.0, 1300.0, 13230, 26460) }
    assertTrue(bright("i") > 3 * bright("u")); assertTrue(bright("e") > 1.5 * bright("aw"))
    fun open(vowel: String) = play("sing A2:$vowel ~ ~ every 0.4").let { it.between(600.0, 1000.0, 13230, 26460) / it.between(200.0, 450.0, 13230, 26460) }
    assertTrue(open("a") > 3 * open("i"))
  }

  @Test
  fun `an s hisses, a t closes, and the vowel falls on the beat`() {
    val s = play("sing A3:a ~ A3:sa ~ every 0.4")
    val hiss = s.between(5000.0, 12000.0, (0.73 * RATE).toInt(), 2200); val vowel = s.between(5000.0, 12000.0, (0.5 * RATE).toInt(), 4400)
    assertTrue(hiss > 3 * vowel, "$hiss $vowel")
    val t = play("sing A3:a ~ A3:ta ~ every 0.4")
    val closed = t.between(100.0, 4000.0, (0.72 * RATE).toInt(), 1100); val open = t.between(100.0, 4000.0, (0.5 * RATE).toInt(), 4400)
    assertTrue(closed < 0.35 * open, "$closed $open")
  }

  @Test
  fun `a syllable that cannot be said is explained`() {
    for (line in listOf("sing A3:str", "sing A3:qa", "sing H3:la", "sing A3:la voice robot")) assertEquals(1, SoundBook(mapOf("it" to line)).problems.size, line)
  }
}

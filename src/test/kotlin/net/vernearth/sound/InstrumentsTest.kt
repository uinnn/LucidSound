package net.vernearth.sound

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InstrumentsTest {
  private fun play(line: String): FloatArray { val book = SoundBook(mapOf("it" to line)); assertEquals(emptyList(), book.problems, line); return book.play("it")!! }
  private fun FloatArray.strength(from: Double, to: Double): Double { var sum = 0.0; val a = (from * RATE).toInt(); val b = minOf(size, (to * RATE).toInt()); for (i in a until b) sum += this[i] * this[i]; return sqrt(sum / max(1, b - a)) }
  /** How strong one note is, with a window so that the ones beside it do not leak. */
  private fun FloatArray.at(hz: Double, from: Int = 8000, count: Int = 32768): Double {
    var x = 0.0; var y = 0.0; val n = minOf(count, size - from)
    for (i in 0 until n) { val v = this[from + i] * (0.5 - 0.5 * wave(i.toDouble() / n + 0.25)); x += v * wave(hz * i / RATE); y += v * wave(hz * i / RATE + 0.25) }
    return sqrt(x * x + y * y)
  }

  @Test
  fun `every instrument is in tune`() {
    val wrong = Instruments.ALL.parallelStream().map { one ->
      val still = if ("vibrato" in one.options) " vibrato 0x5" else ""
      val sound = play("${one.name} A3 ~ every 0.6$still")
      val best = (-60..60 step 2).maxBy { sound.at(220 * Math.pow(2.0, it / 1200.0)) }
      if (abs(best) <= (if (one.name == "strings" || one.name == "choir") 20 else 10) && sound.at(220.0) > 5 * sound.at(233.08)) "" else "${one.name}: $best cents, ${sound.at(220.0) / sound.at(233.08)} times"
    }.toList().filter { it.isNotEmpty() }
    assertEquals(emptyList(), wrong)
  }

  @Test
  fun `a chord has its notes, and silence and held notes are respected`() {
    for (one in Instruments.ALL) {
      val chord = play("${one.name} A3+C#4+E4 ~ every 0.6")
      for (hz in listOf(220.0, 277.18, 329.63)) assertTrue(chord.at(hz) > 3 * chord.at(246.94), "${one.name} $hz")
    }
    val violin = play("violin A4 ~ ~ - A4 every 0.4")
    assertTrue(violin.strength(0.9, 1.15) > 10 * violin.strength(1.4, 1.55))
    val cut = play("violin A4 A4 A4 - A4 every 0.4")
    assertTrue(violin.strength(0.395, 0.42) > 0.05 && cut.any { it != 0f })
  }

  @Test
  fun `the guitar changes with its amplifier, chorus and mute`() {
    val clean = play("guitar A3 ~ every 0.8")
    val burst = play("guitar A3 ~ every 0.8 amp burst")
    assertTrue(burst.strength(1.0, 1.4) / burst.strength(0.0, 0.2) > 1.5 * clean.strength(1.0, 1.4) / clean.strength(0.0, 0.2), "burst holds the note")
    val muted = play("guitar A3 ~ every 0.8 mute 90")
    assertTrue(muted.strength(0.6, 0.9) < 0.2 * clean.strength(0.6, 0.9), "mute stops it")
    assertTrue(!play("guitar A3 every 0.8 chorus 80").contentEquals(play("guitar A3 every 0.8")))
  }

  @Test
  fun `a wrong note or amplifier is explained`() {
    for (line in listOf("piano H4", "piano C4+X3", "guitar A4 amp loud", "flute A4 chorus 20")) assertEquals(1, SoundBook(mapOf("it" to line)).problems.size, line)
  }

  @Test
  fun `a slide joins the notes and gets to the right one`() {
    val apart = play("violin A3 ~ E4 ~ every 0.4 vibrato 0x5")
    val joined = play("violin A3 ~ E4 ~ every 0.4 vibrato 0x5 slide 0.4")
    val between = listOf(apart, joined).map { it.at(262.0, (0.87 * RATE).toInt(), 6000) }
    assertTrue(between[1] > 2 * between[0], "$between")
    val from = (1.35 * RATE).toInt()
    assertTrue(joined.at(329.63, from, 10000) > 3 * joined.at(220.0, from, 10000))
  }

  @Test
  fun `every drum has its own sound`() {
    val all = Things.DRUM.map { it to play("drum $it X... every 0.3") }
    for ((name, sound) in all) assertTrue(sound.any { abs(it) > 0.1f } && sound.all { it.isFinite() }, name)
    assertTrue(all.toMap()["crash"]!!.strength(0.6, 0.9) > 0.002)
  }

  @Test
  fun `every way of the bow is in tune and does not squeak`() {
    val wrong = listOf("violin" to "A4", "viola" to "A3", "cello" to "A2").flatMap { (name, note) -> Bows.WAYS.keys.map { Triple(name, note, it) } }.parallelStream().map { (name, note, way) ->
      val hz = note(note)!!
      val sound = play("$name $note ~ ~ every 0.5 vibrato 0x5 bow $way")
      // The box may make the second harmonic stronger than the first, so both are looked at together.
      fun near(cents: Int) = (1..3).sumOf { sound.at(hz * it * Math.pow(2.0, cents / 1200.0), 17640) }
      val best = (-60..60 step 2).maxBy { near(it) }
      if (abs(best) <= 10 && near(0) > 4 * near(100)) "" else "$name $way: $best cents, ${near(0) / near(100)}"
    }.toList().filter { it.isNotEmpty() }
    assertEquals(emptyList(), wrong)
  }

  @Test
  fun `the bow does not slip many times in a turn, that is a squeak on a high harmonic`() {
    val wrong = listOf("violin" to "D5 A4", "viola" to "D4 A4 F4", "cello" to "D3 G3 E3").flatMap { (name, notes) -> notes.split(' ').flatMap { n -> Bows.WAYS.keys.map { Triple(name, n, it) } } }.parallelStream().map { (name, n, way) ->
      val hz = note(n)!!
      val sound = play("$name $n ~ ~ every 0.4 vibrato 0x5 bow $way")
      val low = (1..5).sumOf { sound.at(hz * it, 13000, 17640).let { v -> v * v } }
      val high = (6..12).sumOf { sound.at(hz * it, 13000, 17640).let { v -> v * v } }
      if (high < low) "" else "$name $n $way: ${high / low}"
    }.toList().filter { it.isNotEmpty() }
    assertEquals(emptyList(), wrong)
  }
}

package net.vernearth.sound

import net.vernearth.sound.ogg.Ogg
import java.io.File
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class OggTest {
  private fun sound(size: Int, wave: (Double) -> Double) = FloatArray(size) { wave(it / 44100.0).toFloat() }
  private fun note(hz: Double, loud: Double = 0.5) = { t: Double -> loud * sin(2 * PI * hz * t) }

  /** How many dB the sound is above the mistakes. */
  private fun clean(from: FloatArray, to: FloatArray): Double {
    var sound = 0.0
    var wrong = 0.0
    for (i in from.indices) { sound += from[i] * from[i]; val d = from[i] - to[i]; wrong += d * d }
    return 10 * log10(sound / wrong)
  }

  @Test
  fun `a note comes back as it was, with the same length`() {
    for (hz in listOf(60.0, 440.0, 3000.0, 11000.0)) {
      val sound = sound(44100, note(hz))
      val back = Player(Ogg.encode(sound))
      assertEquals(44100, back.rate); assertEquals(1, back.channels)
      assertEquals(sound.size, back.samples.size)
      assertTrue(clean(sound, back.samples) > 15, "$hz: ${clean(sound, back.samples)}")
    }
  }

  @Test
  fun `any length works`() {
    for (size in listOf(1, 2, 63, 64, 128, 500, 1023, 1024, 1025, 2048, 2049, 5000, 44100 * 3 + 7)) {
      val back = Player(Ogg.encode(sound(size, note(700.0))))
      assertEquals(size, back.samples.size)
    }
  }

  @Test
  fun `silence, noise, clicks and full volume work`() {
    val random = Random(4)
    val sounds = mapOf(
      "silence" to FloatArray(20000), "noise" to FloatArray(50000) { random.nextGaussian().toFloat() * 0.3f },
      "square" to FloatArray(50000) { if (it / 50 % 2 == 0) 1f else -1f }, "click" to FloatArray(9000) { if (it == 4000) 1f else 0f },
      "too loud" to FloatArray(20000) { random.nextFloat() * 40 - 20 }, "weak" to sound(20000, note(500.0, 0.00002)),
      "in the end" to FloatArray(9000) { if (it == 8999) 1f else 0f }, "with silence inside" to FloatArray(60000) { if (it in 20000..40000) 0f else random.nextFloat() - 0.5f })
    for ((name, sound) in sounds) for (quality in listOf(0.0, 0.5, 1.0)) {
      val back = Player(Ogg.encode(sound, quality = quality)).samples
      assertEquals(sound.size, back.size, name)
      assertTrue(back.all { it.isFinite() && abs(it) < 60 }, name)
    }
    assertTrue(Player(Ogg.encode(sounds["silence"]!!)).samples.all { it == 0f })
  }

  @Test
  fun `a hit is not heard before it happens`() {
    val hit = FloatArray(44100) { val t = (it - 20000) / 44100.0; if (t < 0) 0f else (0.9 * sin(2 * PI * 1800 * t) * exp(-t * 12)).toFloat() }
    val back = Player(Ogg.encode(hit)).samples
    assertTrue((0 until 19700).maxOf { abs(back[it]) } < 0.002, "early: ${(0 until 19700).maxOf { abs(back[it]) }}")
  }

  @Test
  fun `more quality is more faithful and bigger, and the same sound gives the same file`() {
    val random = Random(1)
    val sound = sound(44100) { t -> 0.4 * sin(2 * PI * 300 * t) * exp(-t) + 0.1 * random.nextGaussian() * exp(-t * 4) }
    val files = listOf(0.0, 0.5, 1.0).map { Ogg.encode(sound, quality = it) }
    assertTrue(files[0].size < files[1].size && files[1].size < files[2].size)
    val clean = files.map { clean(sound, Player(it).samples) }
    assertTrue(clean[0] < clean[1] && clean[1] < clean[2], "$clean")
    assertContentEquals(files[1], Ogg.encode(sound))
  }

  @Test
  fun `other rates work, and wrong values are explained`() {
    for (rate in listOf(8000, 22050, 48000)) assertEquals(rate, Player(Ogg.encode(sound(9000, note(400.0)), rate)).rate)
    assertFailsWith<IllegalArgumentException> { Ogg.encode(FloatArray(0)) }
    assertFailsWith<IllegalArgumentException> { Ogg.encode(floatArrayOf(Float.NaN)) }
    assertFailsWith<IllegalArgumentException> { Ogg.encode(FloatArray(9), quality = 2.0) }
  }

  /** Not a test: with -Dwavs=folder, turns every .wav of 16 bits and one channel into .ogg, to compare with other programs. */
  @Test
  fun `folder of wavs`() {
    val folder = File(System.getProperty("wavs") ?: return)
    val out = File(folder, "ours").apply { mkdirs() }
    val quality = System.getProperty("quality")?.toDouble() ?: 0.5
    var time = 0L
    var long = 0
    folder.listFiles { file -> file.extension == "wav" }!!.forEach { file ->
      val bytes = file.readBytes()
      val sound = FloatArray((bytes.size - 44) / 2) { ((bytes[45 + it * 2].toInt() shl 8) or (bytes[44 + it * 2].toInt() and 255)) / 32768f }
      val start = System.nanoTime()
      val ogg = Ogg.encode(sound, quality = quality)
      time += System.nanoTime() - start; long += sound.size
      assertEquals(sound.size, Player(ogg).samples.size, file.name)
      File(out, file.nameWithoutExtension + ".ogg").writeBytes(ogg)
    }
    File(out, "time.txt").writeText("${long / 44100} s of sound in ${time / 1000000} ms")
  }
}

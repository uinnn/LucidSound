package net.vernearth.sound

import net.vernearth.sound.ogg.Lessen
import net.vernearth.sound.ogg.Lessen.Level
import net.vernearth.sound.ogg.Ogg
import net.vernearth.sound.ogg.Unreadable
import org.junit.jupiter.api.assertThrows
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LessenTest {
  private val sound = FloatArray(44100 * 2) { (0.4 * sin(2 * PI * 440 * it / 44100) + if (it % 9000 < 300) 0.3 * sin(it * 1.7) else 0.0).toFloat() }
  private val file = Ogg.encode(sound, 44100, 0.7)

  private fun compare(bytes: ByteArray, name: String) {
    val game = Player(bytes)
    val ours = Lessen.read(bytes)
    assertEquals(game.rate, ours.rate, name)
    assertEquals(game.channels, ours.channels.size, name)
    // The reader of the game may not cut the very end.
    assertTrue(abs(game.samples.size - ours.channels[0].size) <= 8192, "$name: ${game.samples.size} and ${ours.channels[0].size}")
    var worst = 0f
    for (i in 0 until minOf(game.samples.size, ours.channels[0].size)) worst = maxOf(worst, abs(game.samples[i] - ours.channels[0][i]))
    assertTrue(worst < 0.001f, "$name is $worst away")
  }

  @Test
  fun `reads the same as the game`() = compare(file, "ours")

  /** Files of other programs: `-Dsounds=folder`. */
  @Test
  fun `reads the files of a folder as the game does`() {
    val folder = System.getProperty("sounds")?.let(Path::of) ?: return
    val files = Files.walk(folder).use { all -> all.filter { it.toString().endsWith(".ogg") }.toList() }
    val report = StringBuilder()
    for (file in files) {
      val bytes = Files.readAllBytes(file)
      compare(bytes, file.toString())
      val clean = Lessen.clean(bytes)
      assertContentEquals(Player(bytes).samples, Player(clean).samples, "$file clean")
      report.append("%-40s %d ch %5d KB clean %5d".format(file.fileName, Lessen.channels(bytes), bytes.size / 1024, clean.size / 1024))
      for (level in Level.entries) {
        val start = System.nanoTime()
        val less = Lessen.of(bytes, level, true)
        report.append("  %s %s (%d ms)".format(level, less?.let { Player(it); it.size / 1024 }, (System.nanoTime() - start) / 1000000))
      }
      report.append('\n')
    }
    System.getProperty("report")?.let { Files.writeString(Path.of(it), report) }
  }

  @Test
  fun `each level is smaller and stays as long`() {
    var last = file.size
    for (level in listOf(Level.HIGH, Level.MEDIUM, Level.LOW)) {
      val less = assertNotNull(Lessen.of(file, level, false), "$level")
      assertTrue(less.size < last, "$level has ${less.size} and the one before $last")
      assertEquals(2.0, Lessen.read(less).seconds, 0.01)
      assertEquals(1, Player(less).channels)
      last = less.size
    }
    assertNull(Lessen.of(file, Level.LOSSLESS, false))
  }

  @Test
  fun `takes the tags out and nothing of the sound`() {
    val tagged = tagged(file, 9000)
    assertTrue(tagged.size > file.size + 9000)
    assertContentEquals(Player(file).samples, Player(tagged).samples)
    val clean = Lessen.clean(tagged)
    assertTrue(clean.size <= file.size)
    assertContentEquals(Player(file).samples, Player(clean).samples)
    assertContentEquals(clean, Lessen.clean(clean))
  }

  @Test
  fun `what is not a sound stays as it is`() {
    val text = "hello".toByteArray()
    assertThrows<Unreadable> { Lessen.read(text) }
    assertNull(Lessen.of(text, Level.LOW, true))
    assertContentEquals(text, Lessen.clean(text))
    assertEquals(0, Lessen.channels(text))
  }

  /** Any broken byte is either read or said, never an error of the program. */
  @Test
  fun `a broken file never breaks the program`() {
    val random = java.util.Random(7)
    repeat(300) {
      val broken = file.copyOf(if (it % 3 == 0) random.nextInt(file.size) else file.size)
      repeat(1 + it % 5) { if (broken.isNotEmpty()) broken[random.nextInt(minOf(broken.size, if (it % 2 == 0) 5000 else broken.size))] = random.nextInt().toByte() }
      try { Lessen.read(broken, 60.0) } catch (_: Unreadable) {}
      Lessen.clean(broken)
    }
  }

  @Test
  fun `a sound too long is left alone`() {
    assertThrows<Unreadable> { Lessen.read(file, 1.0) }
    assertNull(Lessen.of(file, Level.LOW, true, 1.0))
  }

  private fun tagged(bytes: ByteArray, size: Int): ByteArray = Tags.add(bytes, "x".repeat(size))
}

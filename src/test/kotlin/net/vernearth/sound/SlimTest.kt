package net.vernearth.sound

import net.vernearth.sound.ogg.Ear
import net.vernearth.sound.ogg.Ogg
import net.vernearth.sound.ogg.Slim
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SlimTest {
  private val book = SoundBook.of(File("examples/sounds.txt").readText())

  @Test
  fun `what the search hears is what the game plays`() {
    val sound = book.play("sword") ?: book.play(book.names.first())!!
    for (rate in Slim.RATES) {
      val x = Slim.resampled(sound, 44100, rate, false)
      val coded = Ogg.coded(x, rate, 0.3)
      val game = Player(coded.file()).samples
      val ours = coded.heard()
      assertEquals(game.size, ours.size)
      assertTrue(ours.indices.maxOf { abs(ours[it] - game[it]) } < 2e-3, "$rate")
    }
  }

  private fun pack(vararg sounds: Pair<String, String>) = SoundBook(mapOf(*sounds)).also { assertEquals(emptyList(), it.problems) }.pack()

  @Test
  fun `each quality is smaller than the one before, and stays under its difference`() {
    val made = SoundBook.QUALITY.map { (name, most) -> SoundBook(mapOf("it" to "creature beast\nquality $name")).slim("it")!!.also { assertTrue(it.difference <= most, name) } }
    for (i in 1 until made.size) assertTrue(made[i].file.size < made[i - 1].file.size)
    for (slim in made) assertEquals(slim.seconds, Player(slim.file).let { it.samples.size.toDouble() / slim.rate }, 0.001)
    assertTrue(SoundBook(mapOf("it" to "hit bell 900 for 1\nquality 20\nrate 22050")).slim("it")!!.let { it.quality == 0.2 && it.rate == 22050 })
    assertTrue(SoundBook(mapOf("it" to "tone 90 for 1")).slim("it")!!.rate == 16000, "a low sound has no high notes to keep")
    assertTrue(SoundBook(mapOf("it" to "noise white for 1")).slim("it")!!.rate == 44100, "a sharp sound keeps them")
  }

  @Test
  fun `a limit is kept, and told when it cannot be`() {
    val text = "noise white for 2\nquality best"
    val small = SoundBook(mapOf("it" to "$text\nlimit 10kb")).slim("it")!!
    assertTrue(small.file.size in 7000..10240, "${small.file.size}")
    assertTrue("also with the lowest quality" in pack("it" to "$text\nlimit 1kb").warnings.single())
  }

  @Test
  fun `takes are files, and vary is not`() {
    val pack = pack("step" to "crunch for 0.3\ntakes 2\nvary 0.9..1.1 0.8..1")
    assertEquals(setOf("step", "step_2"), pack.files.keys)
    assertEquals(10, pack.events["step"]!!.choices.size)
    assertTrue("{\"name\": \"moon:step\", \"pitch\": 0.9, \"volume\": 0.9}" in pack.json("moon"), pack.json("moon"))
    assertEquals("{\n  \"a\": {\"sounds\": [\"moon:a\"]}\n}\n", pack("a" to "tone 200 for 0.1").json("moon"))
  }

  @Test
  fun `a shared sound is in one file`() {
    val book = SoundBook(mapOf("boom" to "hit metal 90 for 0.4", "fire" to "tone 300 for 0.2\nplay boom at 0.1,0.3 volume 60 pitch 0.9", "ice" to "play boom"))
    assertEquals(emptyList(), book.problems)
    val pack = book.pack()
    assertEquals(setOf("fire", "boom"), pack.files.keys)
    assertEquals(listOf(0.1, 0.3), pack.events["fire"]!!.parts.map { it.at })
    assertTrue(pack.events["ice"]!!.choices.isEmpty() && "ice" !in pack.json("moon"))
    assertTrue(book.play("fire")!!.size > 0.5 * RATE, "the preview has all of it")
    assertTrue(book.ogg("fire")!!.size < book.ogg("boom")!!.size * 2)
    assertEquals(1, SoundBook(mapOf("a" to "tone 200", "b" to "play a\nplay b")).problems.size)
  }

  @Test
  fun `only what changed is made again`() {
    val folder = java.nio.file.Files.createTempDirectory("sounds")
    fun files() = java.nio.file.Files.list(folder).use { all -> all.map { it.fileName.toString() }.toList().toSet() }
    fun pack(hz: Int) = SoundCache(folder).let { cache -> SoundBook(mapOf("a" to "tone $hz for 0.1", "b" to "use a", "c" to "hit wood 90 for 0.1")).pack(listOf("a", "b", "c"), cache).also { cache.sweep() } }
    val first = pack(200); val kept = files()
    assertEquals(3, kept.size)
    val same = pack(200)
    for ((name, file) in first.files) assertTrue(file.contentEquals(same.files[name]!!))
    assertEquals(first.weights.map { it.quality }, same.weights.map { it.quality })
    pack(300)
    assertEquals(1, files().intersect(kept).size, "a and b changed, c did not")
    assertEquals(3, files().size)
    folder.toFile().deleteRecursively()
  }

  @Test
  fun `a short loop has no seam`() {
    val long = SoundBook(mapOf("it" to "wind for 9\nloop 1")).play("it")!!
    val short = SoundBook(mapOf("it" to "wind for 9\nloop 1 for 4")).play("it")!!
    assertEquals(4 * RATE, short.size)
    assertTrue(long.size > 7 * RATE)
    val step = (1 until short.size).maxOf { abs(short[it] - short[it - 1]) }
    assertTrue(abs(short.first() - short.last()) <= step)
  }

  @Test
  fun `the words of size explain their mistakes`() {
    fun wrong(line: String) = SoundBook(mapOf("it" to "noise\n$line", "boom" to "noise")).problems.single().message
    assertTrue("Did you mean light?" in wrong("quality ligt")); assertTrue("0 to 100" in wrong("quality 300")); assertTrue("22050" in wrong("rate 9"))
    assertTrue("limit 20kb" in wrong("limit big")); assertTrue("1 to 16" in wrong("takes 90")); assertTrue("0.5 to 2" in wrong("vary 0.1..3")); assertTrue("wants a value" in wrong("vary"))
    assertTrue("Did you mean boom?" in wrong("play bom")); assertTrue("0.5 to 2" in wrong("play boom pitch 9")); assertTrue("use boom" in wrong("play boom shake 3x5")); assertTrue("loop 1s for 5s" in wrong("loop 1 5"))
  }
}

package net.vernearth.sound

import java.io.File
import java.nio.file.Files
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import net.vernearth.sound.ogg.Ogg

/** Runs the examples of the pages. `./gradlew test -Ddocs=write` makes the sounds and their pictures again. */
class PagesTest {
  private val isWriting = System.getProperty("docs") == "write"
  private fun page(path: String) = File(path).readText().replace("\r", "")
  private val readme = page("README.md")
  private val pages = readme + page("docs/guide.md")

  /** The sounds written in the page. */
  private val shown = Regex("```\n(sound (\\w+)\n[\\s\\S]*?)```").findAll(readme).associate { it.groupValues[2] to it.groupValues[1] }

  @Test fun `the code of the pages is the code that runs`() {
    val source = page("src/test/kotlin/net/vernearth/sound/PagesTest.kt")
    val parts = Regex("(?m)^ *// docs: (?!end)\\w+\\n([\\s\\S]*?)^ *// docs: end").findAll(source).map { it.groupValues[1].trimIndent().trim() }.toList()
    assertTrue(parts.size >= 5)
    for (part in parts) assertContains(pages, part)
  }

  @Test fun `each sound of the page is what its words make`() {
    assertTrue(shown.size >= 5, "${shown.keys}")
    shown.entries.parallelStream().forEach { (name, text) ->
      val book = SoundBook.of(text)
      assertEquals(emptyList(), book.problems, name)
      val ogg = book.ogg(name)!!
      val file = File("docs/sounds/$name.ogg"); val picture = File("docs/sounds/$name.svg")
      if (isWriting) { file.parentFile.mkdirs(); file.writeBytes(ogg); picture.writeText(wave(book.play(name)!!)) }
      val kept = Player(file.readBytes()).samples
      assertEquals(book.play(name)!!.size.toDouble() / 44100, kept.size.toDouble() / book.slim(name)!!.rate, 0.01, "$name is old. Run ./gradlew test -Ddocs=write")
      assertEquals(ogg.size.toDouble(), file.length().toDouble(), ogg.size * 0.03, "$name is old. Run ./gradlew test -Ddocs=write")
      assertTrue(picture.isFile)
      assertContains(readme, "docs/sounds/$name.ogg"); assertContains(readme, "docs/sounds/$name.svg")
    }
  }

  @Test fun `the first example`() {
    // docs: first
    val book = SoundBook.of(File("examples/sounds.txt").readText())
    val file: ByteArray = book.ogg("coin")!!               // the .ogg
    val samples: FloatArray = book.play("coin", seed = 2)!!  // another take, from -1 to 1, 44100 each second
    // docs: end
    assertEquals("OggS", String(file, 0, 4))
    assertTrue(samples.all { abs(it) <= 1 })
  }

  @Test fun `mistakes are the ones of the page`() {
    // docs: mistakes
    val book = SoundBook.of("""
      sound door
        creek wood 330 for 2
        hit wood 130 at 2 hard 900
        hit wood at soon
        feel darker 60
    """.trimIndent())
    val told = book.problems.joinToString("\n")
    // docs: end
    println("MISTAKES\n$told\nEND")
    assertContains(pages, "```\n$told\n```")
  }

  @Test fun packs() {
    val folder = Files.createTempDirectory("sounds")
    val book = SoundBook.of("sound coin\n  hit coin 2350 for 0.35 hard 90\n  takes 3\n\nsound click\n  hit wood 820 for 0.09")
    // docs: pack
    val pack = book.pack(listOf("coin", "click"), SoundCache(folder))
    pack.files              // name to bytes, for assets/<namespace>/sounds/<name>.ogg, never two alike
    pack.json("moon")       // sounds.json
    pack.events["coin"]!!.parts   // what the server has to play together, and when
    pack.report()           // what each file weighs, and what to do with the heavy ones
    // docs: end
    assertEquals(setOf("coin", "coin_2", "coin_3", "click"), pack.files.keys)
    println("REPORT\n${pack.report()}\nJSON\n${pack.json("moon")}")
    folder.toFile().deleteRecursively()
  }

  @Test fun editors() {
    val book = SoundBook.of("sound beast\n  use step\n\nsound step\n  crunch for 0.3")
    // docs: editor
    SoundBook.layers; SoundBook.filters; SoundBook.feelings   // names, groups, limits and examples
    book.names                                                // the sounds of the file
    book.needs("beast")                                       // the sounds inside it: when one changes, this one changes
    book.isLoop("beast")                                      // it repeats without a seam
    // docs: end
    assertEquals(setOf("step"), book.needs("beast"))
    println("COUNT layers ${SoundBook.layers.size} filters ${SoundBook.filters.size} feelings ${SoundBook.feelings.size}")
  }

  @Test fun `only the writer`() {
    // docs: writer
    val samples = FloatArray(44100) { sin(it * 440 * 2 * Math.PI / 44100).toFloat() * 0.5f }
    val file: ByteArray = Ogg.encode(samples, rate = 44100, quality = 0.5)
    // docs: end
    assertEquals(44100, Player(file).samples.size)
  }

  /** The strongest point of each part, as bars. */
  private fun wave(sound: FloatArray): String {
    val bars = 160; val top = sound.maxOf { abs(it) }
    return buildString {
      append("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 960 120" role="img"><rect width="960" height="120" rx="10" fill="#0b2226"/><g fill="#4fd6c4">""")
      for (i in 0 until bars) {
        val from = (i.toLong() * sound.size / bars).toInt(); val to = ((i + 1L) * sound.size / bars).toInt().coerceAtLeast(from + 1)
        val tall = ((from until to).maxOf { abs(sound[it]) } / top * 96).coerceAtLeast(2f)
        append("""<rect x="${8 + i * 5.9f}" y="%.1f" width="3.6" height="%.1f" rx="1.8"/>""".format(Locale.ROOT, 60 - tall / 2, tall))
      }
      append("</g></svg>\n")
    }
  }
}

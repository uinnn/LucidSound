package net.vernearth.sound

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SoundBookTest {
  private fun one(text: String) = SoundBook(mapOf("it" to text))
  private fun wrong(text: String) = one(text).problems.single().message

  @Test
  fun `all the approved sounds play`() {
    val book = SoundBook.of(File("examples/sounds.txt").readText())
    assertEquals(emptyList(), book.problems)
    val out = System.getProperty("out")?.let { File(it).apply { mkdirs() } }
    fun keep(file: String, sound: FloatArray) = File(out, "$file.f32").writeBytes(ByteBuffer.allocate(sound.size * 4).order(ByteOrder.LITTLE_ENDIAN).also { b -> sound.forEach { b.putFloat(it) } }.array())
    System.getProperty("takes")?.let { all -> all.split(',').flatMap { n -> (1..6).map { n to it } }.parallelStream().forEach { (n, k) -> keep("${n}_$k", book.play(n, k)!!) }; return }
    val times = java.util.concurrent.ConcurrentHashMap<String, Long>()
    book.names.toList().parallelStream().forEach { name ->
      val start = System.nanoTime()
      val sound = book.play(name)!!
      times[name] = (System.nanoTime() - start) / 1000000
      assertTrue(sound.all { it.isFinite() && abs(it) <= 0.9f }, name)
      assertTrue(sound.maxOf { abs(it) } > 0.1f, name)
      if (out != null) keep(name, sound)
    }
    if (out != null) File(out, "times.txt").writeText(times.entries.sortedByDescending { it.value }.joinToString("\n") { "${it.key} ${it.value} ms" })
  }

  @Test
  fun `every kind of line, filter, place and feeling works as in its example`() {
    for (layer in SoundBook.layers) {
      val book = SoundBook(mapOf("it" to layer.example, "snow_step" to "crunch for 0.3", "wind" to "wind for 1", "scream" to "throat for 1", "start" to "tone 90 for 0.3", "hold" to "tone 90 for 0.3", "end" to "hit wood 90"))
      assertEquals(emptyList(), book.problems, layer.name)
      assertTrue(book.play("it")!!.any { abs(it) > 0.1f }, layer.name)
    }
    // Three different sizes, one of them smaller than any window of the filters.
    listOf("hit metal 600 for 0.6", "hit wood 500 for 0.05", "tone 200 for 0.004").parallelStream().forEach { source ->
      for (filter in SoundBook.filters) for (much in listOf(0, 50, 100)) {
        val sound = one("$source\nfilter ${filter.name} $much").also { assertEquals(emptyList(), it.problems) }.play("it")!!
        assertTrue(sound.all { it.isFinite() }, "${filter.name} $much")
      }
      for (feeling in SoundBook.feelings) assertTrue(one("$source\nfeel ${feeling.name} 80").play("it")!!.all { it.isFinite() }, feeling.name)
      for (place in Place.entries) assertTrue(one("$source\nin ${place.name.lowercase()} 80").play("it")!!.all { it.isFinite() })
    }
    assertEquals(50, SoundBook.filters.size)
    for (who in Voice.WHO.keys) for (mood in Voice.MOOD.keys) assertEquals(emptyList(), one("creature $who mood $mood at 0.1 volume 50 +cave:20").also { it.play("it")!! }.problems)
  }

  @Test
  fun `the same seed is the same sound, another seed is another take, and a line does not change the others`() {
    val book = one("crunch for 0.3\nhit metal 500")
    assertContentEquals(book.play("it"), book.play("it"))
    assertFalse(book.play("it")!!.contentEquals(book.play("it", 2)!!))
    assertContentEquals(book.ogg("it"), book.ogg("it"))
    assertEquals(book.play("it")!!.size, Player(book.ogg("it")!!).samples.size)
  }

  @Test
  fun `louder and quieter change the whole sound`() {
    fun loud(text: String) = one(text).play("it")!!.let { s -> Math.sqrt(s.sumOf { it * it.toDouble() } / s.size) }
    for (loop in listOf("", "\nloop 0.2")) {
      val normal = loud("wind for 1$loop")
      assertTrue(loud("wind for 1$loop\nfilter quieter 70") < normal * 0.5)
      assertTrue(loud("wind for 1$loop\nfilter louder 70") > normal * 1.3)
    }
  }

  @Test
  fun `a loop has no seam`() {
    val book = one("tone 200 for 2\nloop 0.3")
    assertTrue(book.isLoop("it"))
    val sound = book.play("it")!!
    val step = (1 until sound.size).maxOf { abs(sound[it] - sound[it - 1]) }
    assertTrue(abs(sound.first() - sound.last()) < step * 1.5)
  }

  @Test
  fun `mistakes are explained with the line, and the other lines still play`() {
    assertEquals("\"hitt\" is not a kind of line. Did you mean hit?", wrong("noise\nhitt metal 90").let { it })
    val book = one("noise\n\nhit metal 90 volum 30")
    assertEquals(3, book.problems.single().line); assertTrue("Did you mean volume?" in book.problems.single().message); assertTrue(book.play("it") != null)
    assertTrue("goes from" in wrong("noise volume 9000")); assertTrue("wants a value" in wrong("noise volume")); assertTrue("twice" in wrong("noise volume 3 volume 4"))
    assertTrue("wants more" in wrong("hit metal")); assertTrue("metal, coin" in wrong("hit rock 90")); assertTrue("Did you mean cave?" in wrong("noise\nin cav"))
    assertTrue("Did you mean echo?" in wrong("noise\nfilter eco 30")); assertTrue("0 to 100" in wrong("noise\nfilter echo 900")); assertTrue("no sound named" in wrong("noise\nuse other"))
    assertTrue("longer than" in wrong("notes A4 A4 A4 A4 every 50")); assertTrue("cannot be 0" in wrong("notes A4 A4 every 0"))
    assertTrue("does not know" in wrong("noise pitch 3")); assertTrue("such as" in wrong("noise for NaN")); assertTrue("nothing plays" in wrong("in cave"))
    assertNull(one("in cave").play("it")); assertNull(one("noise").play("other"))
  }

  @Test
  fun `a sound that would never end is found`() {
    val book = SoundBook(mapOf("a" to "use b\nnoise", "b" to "use c", "c" to "use a", "d" to "use d"))
    assertEquals(2, book.problems.size, "${book.problems}")
    for (name in "abcd") book.play(name.toString())
    assertEquals(setOf("snow", "dirt"), SoundBook(mapOf("beast" to "use snow", "snow" to "grains dirt", "dirt" to "noise")).needs("beast"))
  }

  @Test
  fun `the guide has all the words of the code`() {
    val file = File("docs/sounds.md")
    if (System.getProperty("guide") == "write") { file.parentFile.mkdirs(); file.writeText(Guide.markdown()) }
    assertEquals(file.readText().replace("\r", ""), Guide.markdown(), "Run ./gradlew test -Dguide=write")
  }
}

package net.vernearth.sound

import java.nio.ByteBuffer

/**
 * The files of many sounds, without two alike, and how the game and the server play them.
 * Write each of [files] as `assets/<namespace>/sounds/<name>.ogg`, and [json] as `assets/<namespace>/sounds.json`.
 */
class SoundPack internal constructor(book: SoundBook, names: Collection<String>, cache: SoundCache? = null) {
  /** One of the ways that the game may play a sound: it picks one each time. */
  class Choice(val file: String, val pitch: Double, val volume: Double)
  /** Another sound that the server plays together, [at] seconds after. */
  class Part(val name: String, val at: Double, val volume: Double, val pitch: Double)
  class Event(val name: String, val seconds: Double, val isLoop: Boolean, val choices: List<Choice>, val parts: List<Part>)
  class Weight(val file: String, val bytes: Int, val seconds: Double, val rate: Int, val quality: Double, val difference: Double)

  val files: Map<String, ByteArray>
  val events: Map<String, Event>
  /** From the heaviest. */
  val weights: List<Weight>
  val bytes: Int get() = files.values.sumOf { it.size }
  /** The ones too big for their limit, and the heavy ones, with what to do. */
  val warnings: List<String>

  init {
    val all = LinkedHashSet<String>()
    fun add(name: String) { if (name in book.names && all.add(name)) book.plays(name).forEach { add(it.name) } }
    names.forEach { add(it) }
    val made = all.flatMap { name -> (1..book.size(name).takes).map { name to it } }.parallelStream().map { (name, take) -> Triple(name, take, if (cache == null) book.slim(name, take) else cache.of("$take\n${book.words(name)}") { book.slim(name, take) }) }.toList()
    val files = LinkedHashMap<String, ByteArray>()
    val same = HashMap<ByteBuffer, String>()
    val weights = ArrayList<Weight>()
    val chosen = HashMap<String, MutableList<Pair<String, Double>>>()
    val warnings = ArrayList<String>()
    for ((name, take, slim) in made) {
      if (slim == null) continue
      val file = if (take == 1) name else "${name}_$take"
      val seconds = slim.seconds
      val kept = same.getOrPut(ByteBuffer.wrap(slim.file)) {
        files[file] = slim.file
        weights += Weight(file, slim.file.size, seconds, slim.rate, slim.quality, slim.difference)
        val limit = book.size(name).most
        if (slim.file.size > limit) warnings += "$name has ${kb(slim.file.size)}, more than its limit of ${kb(limit)}, also with the lowest quality. Make it shorter."
        else if (slim.file.size > HEAVY && limit == Int.MAX_VALUE) warnings += "$name has ${kb(slim.file.size)}, for ${"%.1f".format(java.util.Locale.ROOT, seconds)} s. " + if (book.isLoop(name)) "Try: loop 1 for ${maxOf(2, Math.round(seconds / 2))}" else "Try: quality light"
        file
      }
      chosen.getOrPut(name) { ArrayList() } += kept to seconds
    }
    this.files = files
    this.weights = weights.sortedByDescending { it.bytes }
    this.warnings = warnings
    events = all.associateWith { name ->
      val size = book.size(name)
      val pitches = size.pitch?.let { (low, high) -> if (low == high) listOf(low) else List(VARIED) { low * Math.pow(high / low, it / (VARIED - 1.0)) } } ?: listOf(1.0)
      // The volumes do not go with the notes, or the low ones would always be the quiet ones.
      val volumes = size.volume?.let { (low, high) -> MIXED.map { low + (high - low) * it / (MIXED.size - 1) } } ?: listOf(1.0)
      val ways = if (size.pitch == null) 1 else pitches.size
      Event(name, chosen[name]?.maxOf { it.second } ?: 0.0, book.isLoop(name),
        chosen[name].orEmpty().flatMap { (file, _) -> List(ways) { Choice(file, round(pitches[it % pitches.size]), round(volumes[it % volumes.size])) } },
        book.plays(name).flatMap { play -> play.at.map { Part(play.name, it, play.volume, play.pitch) } })
    }
  }

  /** `sounds.json`. A sound that only plays others is not there: only the server knows it. */
  fun json(namespace: String): String = events.values.filter { it.choices.isNotEmpty() }.joinToString(",\n", "{\n", "\n}\n") { event ->
    val simple = event.choices.all { it.pitch == 1.0 && it.volume == 1.0 }
    "  \"${event.name}\": {\"sounds\": [" + event.choices.joinToString(", ") { c ->
      val id = "\"$namespace:${c.file}\""
      if (simple) id else "{\"name\": $id" + (if (c.pitch != 1.0) ", \"pitch\": ${c.pitch}" else "") + (if (c.volume != 1.0) ", \"volume\": ${c.volume}" else "") + "}"
    } + "]}"
  }

  fun report(most: Int = 10): String = buildString {
    append("${files.size} files, ${kb(bytes)}")
    for (w in weights.take(most)) append("\n${kb(w.bytes).padStart(9)}  ${w.file}  ${"%.1f".format(java.util.Locale.ROOT, w.seconds)} s, rate ${w.rate}, quality ${Math.round(w.quality * 100)}")
    for (warning in warnings) append("\n! $warning")
  }

  private companion object {
    const val HEAVY = 60 * 1024
    const val VARIED = 5
    val MIXED = listOf(2, 4, 0, 3, 1)
    fun kb(bytes: Int) = "%.1f KB".format(java.util.Locale.ROOT, bytes / 1024.0)
    fun round(value: Double) = Math.round(value * 1000) / 1000.0
  }
}

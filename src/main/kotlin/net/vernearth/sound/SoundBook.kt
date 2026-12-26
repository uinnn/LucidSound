package net.vernearth.sound

import net.vernearth.sound.ogg.Slim
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.tanh

/** Something wrong in a text, with the line, counted from 1 inside the sound, and what to do. */
data class Problem(val sound: String, val line: Int, val message: String) { override fun toString() = "$sound, line $line: $message" }

/**
 * Sounds made of lines of words, that can use one another. A line with something wrong is left out and told in [problems]; the others play.
 *
 * ```
 * throat for 2 pitch 58>118>50 mouth m>o>a>u size 1.8 rough 85
 * grains snow_step for 2 rate 110 volume 30
 * filter bright 30
 * in cave 70
 * ```
 */
class SoundBook(private val texts: Map<String, String>) {
  private class Line(val number: Int, val layer: Layer, val words: List<String>, val options: Map<String, String>, val filters: List<Pair<Filter, Double>>, val reverse: Boolean) {
    fun with(words: List<String> = this.words, options: Map<String, String>) = Line(number, layer, words, options, emptyList(), reverse)
  }
  private class After(val word: String, val name: String, val amount: Double, val short: Double = 0.0)
  internal class Play(val number: Int, val name: String, val at: List<Double>, val volume: Double, val pitch: Double)
  /** What the words of size chose. */
  internal class Size { var difference = QUALITY["good"]!!; var quality: Double? = null; var rates = Slim.RATES; var most = Int.MAX_VALUE; var takes = 1; var pitch: Pair<Double, Double>? = null; var volume: Pair<Double, Double>? = null }
  private class Page(val lines: List<Line>, val after: List<After>, val plays: List<Play>, val size: Size)

  private val found = ArrayList<Problem>()
  val problems: List<Problem> get() = found
  private val pages: Map<String, Page>
  val names: Set<String> get() = pages.keys

  init {
    val read = LinkedHashMap<String, Page>()
    for ((name, text) in texts) read[name] = read(name, text, texts.keys)
    // A sound inside itself would never end.
    val state = HashMap<String, Int>()
    fun closed(name: String): Boolean {
      when (state[name]) { 1 -> return true; 2 -> return false }
      state[name] = 1
      val page = read[name]!!
      val good = page.lines.filter { line -> val loop = line.uses().firstOrNull { closed(it) }; if (loop != null) found += Problem(name, line.number, "$loop also uses $name, so it would never end."); loop == null }
      val plays = page.plays.filter { play -> val loop = closed(play.name); if (loop) found += Problem(name, play.number, "${play.name} also uses $name, so it would never end."); !loop }
      if (good.size < page.lines.size || plays.size < page.plays.size) read[name] = Page(good, page.after, plays, page.size)
      state[name] = 2
      return false
    }
    read.keys.toList().forEach { closed(it) }
    pages = read
  }

  /** If the sound was made to repeat without a seam. */
  fun isLoop(name: String) = pages[name]?.after?.any { it.word == "loop" } == true
  /** The other sounds that this one needs, also through others: when one changes, this one changes too. */
  fun needs(name: String): Set<String> {
    val all = LinkedHashSet<String>()
    fun add(from: String) { val page = pages[from] ?: return; (page.lines.flatMap { it.uses() } + page.plays.map { it.name }).forEach { if (all.add(it)) add(it) } }
    add(name)
    return all
  }

  /** Samples from -1 to 1, 44100 each second, or null without a line that plays. Another [seed] gives another take of the same sound. */
  fun play(name: String, seed: Int = 1): FloatArray? {
    val sound = make(name, seed, HashMap(), inside = false) ?: return null
    return FloatArray(sound.size) { sound[it].toFloat() }
  }
  /** The file for the resource pack, as small as its words of size ask. The sounds that it only plays are not inside. */
  fun ogg(name: String, seed: Int = 1): ByteArray? = slim(name, seed)?.file

  /** The same as [ogg], with how it was made. */
  fun slim(name: String, seed: Int = 1): Slim? {
    val size = pages[name]?.size ?: return null
    val sound = make(name, seed, HashMap(), inside = false, plays = false) ?: return null
    return Slim.of(FloatArray(sound.size) { sound[it].toFloat() }, size.difference, size.rates, size.quality, size.most, isLoop(name))
  }

  /** All that the resource pack needs for these sounds, or for the ones that no other uses. */
  fun pack(names: Collection<String> = names().let { all -> val inside = all.flatMapTo(HashSet()) { needs(it) }; all.filter { it !in inside } }, cache: SoundCache? = null): SoundPack = SoundPack(this, names, cache)
  /** The words of a sound and of all inside it. */
  internal fun words(name: String) = (listOf(name) + needs(name)).joinToString("\n\n") { "$it\n${texts[it]}" }
  private fun names() = pages.keys
  internal fun size(name: String) = pages[name]!!.size
  internal fun plays(name: String) = pages[name]?.plays.orEmpty()

  private fun make(name: String, seed: Int, known: HashMap<String, DoubleArray>, inside: Boolean, plays: Boolean = true): DoubleArray? {
    val page = pages[name] ?: return null
    if (plays && page.plays.isNotEmpty()) {
      // The server plays these together. Here they are put in one, to hear how it will be or to use it in another sound.
      val parts = ArrayList<Pair<Int, DoubleArray>>()
      make(name, seed, known, inside = false, plays = false)?.let { parts += 0 to it }
      for (play in page.plays) { val sound = make(play.name, seed, known, inside = false)?.faster(play.pitch)?.scaled(play.volume) ?: continue; play.at.forEach { parts += samples(it) to sound } }
      if (parts.isEmpty()) return null
      val out = DoubleArray(parts.maxOf { (at, sound) -> at + sound.size }.coerceIn(64, LONGEST))
      for ((at, sound) in parts) out.add(sound, at)
      return if (inside) out.scaled(1 / max(1e-9, out.peak())) else out.limited()
    }
    if (page.lines.isEmpty()) return null
    val root = name.hashCode() * 31L + seed * 7919L
    val parts = ArrayList<Pair<Int, DoubleArray>>()
    // Each line has its own luck, so changing one does not change the others.
    for (line in page.lines) parts += layers(line, Dice(root * 1_000_003L + line.number)) { other -> known.getOrPut(other) { make(other, seed, known, inside = true) ?: DoubleArray(64) } }
    var out = DoubleArray(parts.maxOf { (at, sound) -> at + sound.size }.coerceIn(64, LONGEST))
    for ((at, sound) in parts) out.add(sound, at)
    val dice = Dice(root)
    var loop = false
    // Every sound ends with the same loudness, so the ones that change it have to come after that.
    val last = ArrayList<After>()
    fun DoubleArray.last() = last.fold(this) { sound, after -> Filters.ALL[after.name]!!.change(sound, after.amount, dice) }
    for (after in page.after) when (after.word) {
      "in" -> out = Place.valueOf(after.name.uppercase()).hear(out, dice, after.amount)
      "filter" -> if (Filters.ALL[after.name]!!.loud) last += after else out = Filters.ALL[after.name]!!.change(out, after.amount, dice)
      "feel" -> for ((filter, much) in Filters.FEELINGS[after.name]!!.filters) out = Filters.ALL[filter]!!.change(out, if (after.amount <= 0.5) much * after.amount * 2 else (much * (0.5 + after.amount)).coerceAtMost(1.0), dice)
      "loop" -> {
        loop = true
        val long = page.lines.maxOf { line -> line.options["for"]?.let { samples(time(it)!!) } ?: 0 }
        val end = if (long > 0) min(out.size, long - 900) else out.size
        val wanted = if (after.short > 0) samples(after.short) else end
        val cross = min(samples(after.amount), min(end, wanted) / 2)
        val keep = min(wanted, end - cross)
        if (cross > 0) {
          val from = out
          val start = if (keep < end - cross) calm(from, end, keep, cross) else 0
          out = sound(keep) { val i = start + it; if (it < cross) { val m = Math.PI / 2 * it / cross; from[i] * kotlin.math.sin(m) + from[i + keep] * kotlin.math.cos(m) } else from[i] }
        }
      }
    }
    val peak = out.peak()
    if (peak < 1e-9) return DoubleArray(64)
    if (!loop) {
      out = out.copyOf(out.indexOfLast { abs(it) > peak * 0.0015 } + 1)
      val end = min(900, out.size / 3)
      for (i in 0 until end) out[out.size - 1 - i] *= i.toDouble() / end
    }
    if (inside) return out.scaled(1 / peak)
    if (!loop) return out.finished().last()
    // The last filters have to hear the loop going around, or its first instant would be different from its last.
    val from = out
    val round = samples(0.3)
    return sound(from.size + 2 * round) { from[Math.floorMod(it - round, from.size)] }.finished().copyOfRange(round, round + from.size).last()
  }

  /** Where a short loop can start: its two ends are alike, and it is as strong as the whole. */
  private fun calm(sound: DoubleArray, end: Int, keep: Int, cross: Int): Int {
    val strong = sound.change { v, _ -> v * v }.mean(max(64, cross))
    fun level(i: Int) = kotlin.math.log10(max(1e-12, strong[min(i, sound.size - 1)]))
    val whole = kotlin.math.log10(max(1e-12, strong.average()))
    val room = end - cross - keep
    return (0..60).map { room * it / 60 }.minBy { start -> abs(level(start + cross / 2) - level(start + keep + cross / 2)) + 0.5 * abs((0 until 20).sumOf { level(start + keep * it / 20) } / 20 - whole) }
  }

  private fun layers(line: Line, dice: Dice, book: (String) -> DoubleArray): List<Pair<Int, DoubleArray>> {
    val out = ArrayList<Pair<Int, DoubleArray>>()
    val volume = line.options["volume"]?.toDouble()?.div(100) ?: 1.0
    val simple = if (line.layer.name == "creature") Voice.lines(line.words[0], line.options["mood"] ?: "calm").map { parse(line.number, it) } else heavy(line)
    val (low, high) = line.options["times"]?.split("..")?.map { it.toInt() }?.let { it.first() to it.last() } ?: (1 to 1)
    val (short, long) = line.options["gap"]?.let { range(it) } ?: (0.1 to 0.4)
    val starts = (line.options["at"] ?: "0").split(',').map { samples(time(it)!!) }
    var t = 0.0
    repeat(low + dice.int(max(1, high - low + 1))) { turn ->
      for (part in simple) {
        // A creature is many lines: they start together where the creature starts.
        val inner = line.layer.name == "creature"
        var sound = one(part, dice, book)
        if (turn > 0) sound = sound.scaled(dice.between(0.6, 1.0))
        if (inner) sound = sound.scaled(volume)
        for ((filter, amount) in line.filters) sound = filter.change(sound, amount, dice)
        val own = if (inner) samples(time(part.options["at"] ?: "0")!!) else 0
        for (start in starts) {
          val at = start + own + samples(t)
          if (at < LONGEST) out += at to (line.options["under"]?.let { under(sound, it, at, book) } ?: sound)
        }
      }
      t += dice.note(short, long)
    }
    return out
  }

  /** The weight changes the note, the time and the hardness, and a heavy thing also shakes the ground. */
  private fun heavy(line: Line): List<Line> {
    val k = Things.WEIGHT[line.options["weight"] ?: return listOf(line)]!!
    val name = line.layer.name
    val words = if (name in setOf("hit", "scrape", "roll", "creak")) listOf(line.words[0], (note(line.words[1])!! / k.pow(0.62)).toString()) else line.words
    val options = HashMap(line.options)
    options["for"]?.let { options["for"] = (time(it)!! * k.pow(0.45)).toString() }
    if (name == "hit") options["hard"] = (70 / k.pow(0.35)).coerceIn(20.0, 95.0).toString()
    val main = line.with(words, options)
    if (name != "hit" || k <= 1) return listOf(main)
    val by = (line.options["volume"]?.toDouble() ?: 100.0) / 100
    return listOf(main, parse(line.number, "tone ${110 / k.pow(0.3)}>${55 / k.pow(0.3)} for ${0.16 * k.pow(0.6)} fall ${0.14 * k.pow(0.6)} volume ${(35 + 12 * k) * by}"))
  }

  private fun one(line: Line, dice: Dice, book: (String) -> DoubleArray): DoubleArray {
    val o = line.options
    val long = max(0.002, time(o["for"] ?: "0.5")!!)
    val name = line.layer.name
    val work = Work(samples(long), long, dice, line.words, o, book)
    var y = line.layer.make(work)
    if (y.isEmpty()) return DoubleArray(1)
    val n = y.size
    if ("band" in o) {
      val (low, high) = o["band"]!!.split("..").map { work.curve(it, n, true) }
      y = y.band(if (n < 9000) 512 else 1024, { low[it] }, { high[it] })
    }
    o["through"]?.let { y = through(y, book(it.substringBefore(':')), it.substringAfter(':', "80").toDouble() / 100) }
    o["shaped"]?.let { text ->
      val e = book(text.substringBefore(':')).envelope().copyOf(n).even()
      val much = text.substringAfter(':', "80").toDouble() / 100
      y = y.change { v, i -> v * (1 - much + much * max(0.0, e[i]).pow(0.7)) }
    }
    o["notch"]?.toDouble()?.let { rate -> val x = y; y = x.shape { hz, at -> kotlin.math.cos(2 * Math.PI * hz * (0.0009 + 0.0007 * wave(rate * at / n))) }.change { v, i -> x[i] + 0.8 * v } }
    if ("shake" in o && name != "tone") { val (much, rate) = o["shake"]!!.split('x').map { it.toDouble() }; val d = drift(n, rate, dice); y = y.change { v, i -> v * (1 + much / 100 * d[i]).coerceIn(0.0, 3.0) } }
    if ("level" in o && name != "crunch") { val c = work.curve(o["level"]!!, n, false); y = y.change { v, i -> v * c[i] } }
    val rise = time(o["rise"] ?: "0")!!
    if (rise > 0) y = y.change { v, i -> v * min(1.0, i / rise / RATE).pow(1.5) }
    o["fall"]?.let { val fall = max(0.001, time(it)!!); y = y.change { v, i -> v * kotlin.math.exp(-max(0.0, i.toDouble() / RATE - rise) * 6.9 / fall) } }
    if (name != "use") { val end = min(n / 4, samples(0.02)); for (i in 0 until end) y[n - 1 - i] *= i.toDouble() / end }
    o["drive"]?.toDouble()?.let { val push = 1 + it / 12; y = y.even().change { v, _ -> tanh(v * push + 0.15) - tanh(0.15) } }
    if (line.reverse) y = y.reversedArray()
    o["in"]?.let { y = Place.valueOf(it.uppercase()).hear(y, dice) }
    // All lines are as loud before the volume of each one, so 50 is always half.
    val strong = kotlin.math.sqrt(max(0.0, y.change { v, _ -> v * v }.mean(min(y.size, samples(0.05))).max()))
    return y.scaled((o["volume"]?.toDouble() ?: 100.0) / 100 / maxOf(strong / 0.25, y.peak(), 1e-9))
  }

  /** The first keeps its movement and takes the body of the second. */
  private fun through(sound: DoubleArray, body: DoubleArray, much: Double): DoubleArray {
    val a = Frames.of(sound, 1024)
    val b = Frames.of(body.repeated(sound.size), 1024)
    val strong = Array(b.count) { j -> val raw = DoubleArray(513) { b.strength(j, it) }; soft(raw, SOFT_NOTES) }
    var top = 0.0
    val even = Array(b.count) { j -> DoubleArray(513) { k -> var sum = 0.0; for (d in -12..12) sum += SOFT_TIME[abs(d)] * strong[(j + d).coerceIn(0, b.count - 1)][k]; top = max(top, sum); sum } }
    for (j in 0 until a.count) { val most = even[j].max() + top * 0.05 + 1e-12; for (k in 0..512) { val g = even[j][k] / most; a.re[j][k] *= g; a.im[j][k] *= g } }
    val out = a.sound(sound.size)
    val by = sound.strength() / (out.strength() + 1e-9)
    return sound(sound.size) { sound[it] * (1 - much) + out[it] * by * much }
  }
  private fun soft(x: DoubleArray, by: DoubleArray) = DoubleArray(x.size) { k -> var sum = 0.0; for (d in 1 - by.size until by.size) sum += by[abs(d)] * x[(k + d).coerceIn(0, x.size - 1)]; sum }

  private fun under(sound: DoubleArray, text: String, at: Int, book: (String) -> DoubleArray): DoubleArray {
    val name = text.substringBefore('@').substringBefore(':')
    val much = text.substringBefore('@').substringAfter(':', "80").toDouble() / 100
    val e = book(name).envelope().even()
    val start = samples(text.substringAfter('@', "0").toDouble()) - at
    var slow = 0.0
    val keep = 1 / (0.25 * RATE)
    return sound.change { v, i -> val now = e.getOrElse(i - start) { 0.0 }; slow += (now - slow) * keep; v * (1 - much * (max(now, slow * 1.5) * 2.2).coerceIn(0.0, 1.0)).coerceAtLeast(0.0) }
  }

  // --- reading
  private fun Line.uses(): List<String> = buildList {
    words.forEachIndexed { i, word -> val kind = layer.words[min(i, layer.words.size - 1)]; if (kind == Kind.SOUND || kind == Kind.MANY_SOUNDS) add(word.substringBefore('*')) }
    for (name in listOf("through", "shaped", "under")) options[name]?.let { add(it.substringBefore('@').substringBefore(':')) }
  }

  private class Wrong(message: String) : Exception(message, null, false, false)
  private fun wrong(message: String): Nothing = throw Wrong(message)

  private fun read(name: String, text: String, known: Set<String>): Page {
    val lines = ArrayList<Line>()
    val after = ArrayList<After>()
    val plays = ArrayList<Play>()
    val size = Size()
    text.lines().forEachIndexed { i, raw ->
      val words = raw.substringBefore("//").trim().split(SPACE).filter { it.isNotEmpty() }
      if (words.isEmpty()) return@forEachIndexed
      try {
        if (words[0] in AFTER) after += after(words)
        else if (words[0] in SIZE) size(size, words)
        else if (words[0] == "play") plays += play(i + 1, words, known)
        else {
          val line = parse(i + 1, words.joinToString(" "))
          line.uses().firstOrNull { it !in known }?.let { wrong("there is no sound named $it.${near(it, known)}") }
          lines += line
        }
      } catch (e: Wrong) { found += Problem(name, i + 1, e.message!!) }
    }
    if (lines.isEmpty() && plays.isEmpty() && found.none { it.sound == name }) found += Problem(name, 1, "nothing plays here. Try: ${Layers.ALL["hit"]!!.example}")
    return Page(lines, after, plays, size)
  }

  private fun after(words: List<String>): After {
    val word = words[0]
    if (word == "loop") {
      val cross = words.getOrNull(1)?.let { time(it) } ?: if (words.size == 1) 0.5 else wrong("loop wants the time of the seam, such as: loop 1s")
      val short = if (words.getOrNull(2) == "for") words.getOrNull(3)?.let { time(it) }?.takeIf { it in 0.2..60.0 } ?: wrong("for wants the time that the loop keeps, such as: loop 1s for 5s") else 0.0
      if (words.size > if (short > 0) 4 else 2) wrong("nothing comes after \"${words.take(if (short > 0) 4 else 2).joinToString(" ")}\". A loop is written as: loop 1s for 5s")
      return After(word, "", cross.coerceIn(if (short > 0) 0.05 else 0.0, 30.0), short)
    }
    val all: Collection<String> = when (word) { "in" -> listed<Place>(); "filter" -> Filters.ALL.keys; else -> Filters.FEELINGS.keys }
    val name = words.getOrNull(1) ?: wrong("$word wants a name: ${all.joinToString()}")
    if (name !in all) wrong("$word does not know $name.${near(name, all)} There are: ${all.joinToString()}")
    val most = if (word == "in") 300.0 else 100.0
    val amount = words.getOrNull(2)?.let { it.toDoubleOrNull()?.takeIf { v -> v in 0.0..most } ?: wrong("the strength of $name goes from 0 to ${most.toInt()}, not $it.") } ?: if (word == "in") 100.0 else 50.0
    if (words.size > 3) wrong("nothing comes after \"${words.take(3).joinToString(" ")}\".")
    return After(word, name, amount / 100)
  }

  private fun size(size: Size, words: List<String>) {
    val word = words[0]
    val value = words.getOrNull(1) ?: wrong("$word wants a value, such as: ${SIZE[word]}")
    fun last(most: Int) { if (words.size > most) wrong("nothing comes after \"${words.take(most).joinToString(" ")}\". Such as: ${SIZE[word]}") }
    fun bad(): Nothing = wrong("$word cannot be $value. Such as: ${SIZE[word]}")
    when (word) {
      "quality" -> {
        last(2)
        val number = value.toDoubleOrNull()
        if (number != null) size.quality = (number.takeIf { it in 0.0..100.0 } ?: wrong("quality goes from 0 to 100, not $value.")) / 100
        else { size.quality = null; size.difference = QUALITY[value] ?: wrong("there is no quality $value.${near(value, QUALITY.keys)} There are: ${QUALITY.keys.joinToString()}, or a number from 0 to 100.") }
      }
      "rate" -> { last(2); size.rates = if (value == "auto") Slim.RATES else listOf(value.toIntOrNull()?.takeIf { it in Slim.RATES } ?: wrong("rate does not know $value. There are: auto, ${Slim.RATES.joinToString()}")) }
      "limit" -> { last(2); size.most = (value.lowercase().removeSuffix("kb").toDoubleOrNull()?.takeIf { it in 1.0..10000.0 } ?: bad()).let { (it * 1024).toInt() } }
      "takes" -> { last(2); size.takes = value.toIntOrNull()?.takeIf { it in 1..16 } ?: wrong("takes goes from 1 to 16, not $value.") }
      "vary" -> {
        last(3)
        size.pitch = range(value)?.takeIf { it.first >= 0.5 && it.second <= 2.0 && it.first <= it.second } ?: wrong("the game only plays from 0.5 to 2 times the note, not $value. Such as: ${SIZE[word]}")
        size.volume = words.getOrNull(2)?.let { text -> range(text)?.takeIf { it.first > 0 && it.second <= 1.0 && it.first <= it.second } ?: wrong("the second one is the volume, up to 1, not $text. Such as: ${SIZE[word]}") }
      }
    }
  }

  private fun play(number: Int, words: List<String>, known: Set<String>): Play {
    val name = words.getOrNull(1) ?: wrong("play wants the name of a sound, such as: $PLAY")
    if (name !in known) wrong("there is no sound named $name.${near(name, known)}")
    var at = listOf(0.0); var volume = 1.0; var pitch = 1.0
    for (i in 2 until words.size step 2) {
      val value = words.getOrNull(i + 1) ?: wrong("${words[i]} wants a value. Such as: $PLAY")
      when (words[i]) {
        "at" -> at = if (Kind.TIMES.accepts(value)) value.split(',').map { time(it)!! } else wrong("at cannot be $value. Such as: at 0.4 or at 0.1,0.5")
        "volume" -> volume = (value.toDoubleOrNull()?.takeIf { it in 0.0..100.0 } ?: wrong("volume goes from 0 to 100, not $value: the game does not play a file louder than it is.")) / 100
        "pitch" -> pitch = value.toDoubleOrNull()?.takeIf { it in 0.5..2.0 } ?: wrong("pitch goes from 0.5 to 2 in the game, not $value.")
        else -> wrong("play does not know ${words[i]}.${near(words[i], listOf("at", "volume", "pitch"))} It knows: at, volume, pitch. To change the sound itself, use: use $name")
      }
    }
    return Play(number, name, at, volume, pitch)
  }

  private fun parse(number: Int, text: String): Line {
    val all = text.split(' ')
    val layer = Layers.ALL[all[0]] ?: wrong("\"${all[0]}\" is not a kind of line.${near(all[0], Layers.ALL.keys + AFTER + SIZE.keys + "play")}")
    val words = ArrayList<String>()
    val options = LinkedHashMap<String, String>()
    val filters = ArrayList<Pair<Filter, Double>>()
    var reverse = false
    var i = 1
    while (i < all.size) {
      val word = all[i++]
      val option = Options.of(layer.name, word)
      when {
        word == "reverse" -> reverse = true
        word.startsWith("+") && word.length > 1 -> {
          val name = word.drop(1).substringBefore(':')
          val filter = Filters.ALL[name] ?: wrong("there is no filter $name.${near(name, Filters.ALL.keys)}")
          val amount = word.substringAfter(':', "50")
          filters += filter to (amount.toDoubleOrNull()?.takeIf { it in 0.0..100.0 } ?: wrong("the strength of $name goes from 0 to 100, not $amount.")) / 100
        }
        option != null -> {
          val value = all.getOrNull(i++) ?: wrong("$word wants a value, such as: $word ${option.example}")
          if (!option.kind.accepts(value)) wrong("$word cannot be $value. ${option.about}, such as: $word ${option.example}")
          if (option.kind == Kind.NUMBER && value.toDouble() !in option.from..option.to) wrong("$word goes from ${plain(option.from)} to ${plain(option.to)}, not $value.")
          if (word in options) wrong("$word is there twice.")
          options[word] = value
        }
        else -> {
          val kind = layer.words.getOrNull(if (layer.repeats) 0 else words.size)
          if (kind == null || !kind.accepts(word)) {
            val known = Options.all(layer.name) + Options.FLAGS.keys
            val hint = near(word, known)
            wrong(if (kind == null || hint.isNotEmpty() || (words.size >= layer.least && !layer.repeats)) "${layer.name} does not know \"$word\".$hint It knows: ${known.joinToString()}" else "\"$word\" is not what comes here: ${kind.example}. Such as: ${layer.example}")
          }
          words += word
        }
      }
    }
    if (words.size < layer.least) wrong("${layer.name} wants more: ${layer.words.drop(words.size).joinToString(", then ") { it.example }}. Such as: ${layer.example}")
    if (options["every"] != null && time(options["every"]!!)!! * max(words.size, words.getOrNull(1)?.length ?: 0) > LONGEST / RATE) wrong("this would be longer than ${LONGEST / RATE} seconds.")
    if (options["every"]?.let { time(it) } == 0.0) wrong("every cannot be 0.")
    return Line(number, layer, words, options, filters, reverse)
  }

  companion object {
    /** Two minutes: more than that is music, and a mistake in a number should not fill the memory. */
    internal const val LONGEST = 120 * RATE
    private val SPACE = Regex("\\s+")
    private val AFTER = listOf("in", "loop", "filter", "feel")
    /** How much an ear may tell the file from the sound without loss. */
    val QUALITY: Map<String, Double> = linkedMapOf("best" to 1.2, "good" to 2.6, "light" to 4.0, "tiny" to 6.0)
    internal const val PLAY = "play boom at 0.4 volume 60 pitch 0.9"
    internal val SIZE = linkedMapOf("quality" to "quality light", "rate" to "rate 22050", "limit" to "limit 20kb", "takes" to "takes 3", "vary" to "vary 0.9..1.1 0.8..1")
    private val SOFT_NOTES = gauss(2.0, 8)
    private val SOFT_TIME = gauss(3.0, 12)
    private fun gauss(wide: Double, reach: Int): DoubleArray { val g = DoubleArray(reach + 1) { kotlin.math.exp(-it * it / (2 * wide * wide)) }; val sum = 2 * g.sum() - g[0]; return DoubleArray(g.size) { g[it] / sum } }
    private fun plain(value: Double) = if (value == Math.rint(value)) value.toInt().toString() else value.toString()

    val layers: List<Layer> get() = Layers.ALL.values.toList()
    val filters: List<Filter> get() = Filters.ALL.values.toList()
    val feelings: List<Feeling> get() = Filters.FEELINGS.values.toList()

    /** Reads many sounds: `sound name` starts each one, and its lines come after. */
    fun of(text: String): SoundBook {
      val texts = LinkedHashMap<String, StringBuilder>()
      var now: StringBuilder? = null
      for (line in text.lines()) {
        val words = line.trim().split(SPACE)
        if (words[0] == "sound" && words.size == 2) now = texts.getOrPut(words[1]) { StringBuilder() } else now?.append(line)?.append('\n')
      }
      return SoundBook(texts.mapValues { it.value.toString() })
    }

    private fun near(word: String, all: Collection<String>): String {
      fun away(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) { val next = IntArray(b.length + 1); next[0] = i; for (j in 1..b.length) next[j] = minOf(next[j - 1] + 1, row[j] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1); row = next }
        return row[b.length]
      }
      val best = all.minByOrNull { away(word, it) } ?: return ""
      return if (away(word, best) <= max(1, min(word.length, best.length) / 3)) " Did you mean $best?" else ""
    }
  }
}

package net.vernearth.sound

/** What can come after a word, how to check it and what to tell who wrote it wrong. */
enum class Kind(val example: String, private val check: (String) -> Boolean) {
  TIME("0.5s", { time(it).let { t -> t != null && t in 0.0..60.0 } }),
  TIMES("0.1,0.5", { it.split(',').all { t -> time(t).let { v -> v != null && v in 0.0..60.0 } } }),
  NUMBER("50", { it.toDoubleOrNull() != null }),
  NOTE("440 or A4", { note(it).let { n -> n != null && n in 1.0..20000.0 } }),
  REST("A4 or -", { it == "-" || note(it).let { n -> n != null && n in 1.0..20000.0 } }),
  PART("A4, D3+A3+F#4, Am, - or ~", { it == "-" || it == "~" || together(it) != null }),
  SUNG("D4:la, E4, - or ~", { Singer.accepts(it) }),
  VOICE(Singer.PEOPLE.keys.joinToString(), { it in Singer.PEOPLE }),
  BOW(Bows.WAYS.keys.joinToString(), { it in Bows.WAYS }),
  AMP(Instruments.AMPS.joinToString(), { it in Instruments.AMPS }),
  CURVE("200>80>120", { it.split('>').all { n -> note(n).let { v -> v != null && v in 0.0..20000.0 } } }),
  RANGE("300..1400", { range(it).let { r -> r != null && r.first > 0 && r.second >= r.first } }),
  BAND("200..3000>800", { text -> text.split("..").let { it.size == 2 && it.all { side -> side.split('>').all { n -> note(n).let { v -> v != null && v > 0 } } } } }),
  SHAKE("30x5", { text -> text.split('x').let { it.size == 2 && it[0].toDoubleOrNull() != null && (it[1].toDoubleOrNull() ?: 0.0) > 0 } }),
  COUNT("3 or 3..5", { text -> text.split("..").let { it.size <= 2 && it.all { n -> (n.toIntOrNull() ?: 0) in 1..200 } } }),
  MATERIAL(names<Material>(), { it in listed<Material>() }),
  PLACE(names<Place>(), { it in listed<Place>() }),
  BREAKS("glass, ice, stone, wood, metal", { it in Things.BREAK }),
  SIZE("small, big, huge", { it in Things.SIZE }),
  WEIGHT("tiny, light, normal, heavy, giant", { it in Things.WEIGHT }),
  SURFACE("metal, leaves, tile, water", { it in Things.SURFACE }),
  HISS("white, pink, brown", { it in listed<Hiss>() }),
  WAVE("sine, saw, wide", { it in listOf("sine", "saw", "wide") }),
  MOUTH("m>o>a, with a, e, i, o, u, m", { it.split('>').all { v -> v in Voice.MOUTH } }),
  CREATURE("wolf, beast, dragon, zombie, cat", { it in Voice.WHO }),
  MOOD("calm, angry, hurt, scared, tired, dying", { it in Voice.MOOD }),
  CHORD("Am, F, C7, Gsus, Bdim", { it == "-" || chord(it, 3) != null }),
  DRUM(Things.DRUM.joinToString(), { it in Things.DRUM }),
  PATTERN("X..xX.x.", { it.all { c -> c in "Xx." } }),
  RING("440:1:0.8", { text -> text.split(':').let { it.size == 3 && it.all { n -> (n.toDoubleOrNull() ?: -1.0) > 0 } } }),
  SOUND("other_sound", { true }), MANY_SOUNDS("other_sound*3", { it.substringAfter('*', "1").toIntOrNull().let { n -> n != null && n in 1..50 } }),
  UNDER("other_sound:80@1.5", { UNDER_FORM.matches(it) }), SOUND_AMOUNT("other_sound:60", { it.substringAfter(':', "1").toDoubleOrNull() != null });

  internal fun accepts(text: String) = check(text)
}

private val UNDER_FORM = Regex("""\w+(:\d+(\.\d+)?)?(@\d+(\.\d+)?)?""")
internal inline fun <reified E : Enum<E>> listed(): List<String> = enumValues<E>().map { it.name.lowercase() }
private inline fun <reified E : Enum<E>> names(): String = listed<E>().joinToString()

internal object Things {
  val BREAK = mapOf("glass" to 1500.0, "ice" to 620.0, "stone" to 300.0, "wood" to 240.0, "metal" to 420.0)
  val SIZE = mapOf("small" to 0.7, "big" to 1.6, "huge" to 2.6)
  val WEIGHT = mapOf("tiny" to 0.35, "light" to 0.6, "normal" to 1.0, "heavy" to 2.2, "giant" to 4.5)
  val SURFACE = mapOf("metal" to Triple(1500.0, 9000.0, 0.05), "leaves" to Triple(500.0, 3200.0, 0.12), "tile" to Triple(1100.0, 8000.0, 0.07), "water" to Triple(900.0, 7000.0, 0.06))
  val DRUM = listOf("kick", "snare", "hat", "tom") + Drums.MORE
}

private val SCALE = mapOf('C' to 0, 'D' to 2, 'E' to 4, 'F' to 5, 'G' to 7, 'A' to 9, 'B' to 11)
private fun key(text: String): Int? = SCALE[text.firstOrNull()]?.let { it + when (text.drop(1)) { "" -> 0; "#", "s" -> 1; "b" -> -1; else -> return null } }
/** A number of Hz, or a note such as A4, C#5, Cs5 or Bb3. */
internal fun note(text: String): Double? {
  text.toDoubleOrNull()?.let { return if (it.isFinite()) it else null }
  val octave = text.lastOrNull()?.digitToIntOrNull() ?: return null
  return key(text.dropLast(1))?.let { 440 * Math.pow(2.0, (it + 12 * (octave + 1) - 69) / 12.0) }
}
internal fun time(text: String): Double? = (if (text.endsWith("ms")) text.dropLast(2).toDoubleOrNull()?.div(1000) else text.removeSuffix("s").toDoubleOrNull())?.takeIf { it.isFinite() }
internal fun range(text: String): Pair<Double, Double>? = text.split("..").let { if (it.size != 2) null else (note(it[0]) ?: return null) to (note(it[1]) ?: return null) }
private val CHORDS = mapOf("" to intArrayOf(0, 4, 7), "m" to intArrayOf(0, 3, 7), "7" to intArrayOf(0, 4, 7, 10), "sus" to intArrayOf(0, 5, 7), "dim" to intArrayOf(0, 3, 6))
internal fun chord(text: String, octave: Int): List<Double>? {
  val root = text.takeWhile { it in "ABCDEFG#" }.let { r -> if (text.drop(r.length).startsWith("b")) r + "b" else r }
  val steps = CHORDS[text.drop(root.length)] ?: return null
  return key(root)?.let { k -> steps.map { 440 * Math.pow(2.0, (k + 12 * (octave + 1) + it - 69) / 12.0) } }
}

/** A word with a value that a layer can have, with what an editor needs to draw it. */
class Option(val name: String, val about: String, val kind: Kind, val from: Double = 0.0, val to: Double = 100.0, val example: String = kind.example)

internal object Options {
  /** The ones that any layer can have. */
  val COMMON = listOf(
    Option("at", "When it starts. More than one time repeats it", Kind.TIMES), Option("for", "How long it is", Kind.TIME),
    Option("volume", "How loud it is beside the others", Kind.NUMBER, 0.0, 400.0), Option("rise", "Time to get to full volume", Kind.TIME),
    Option("fall", "Time to fade away", Kind.TIME), Option("level", "Volume along the time", Kind.CURVE, example = "0>1>0.4>0"),
    Option("band", "Keeps only the notes between two, that can move", Kind.BAND), Option("shake", "How much the volume trembles, and how many times each second", Kind.SHAKE),
    Option("notch", "A hollow that passes through the notes, as a portal", Kind.NUMBER, 0.05, 20.0, "2"), Option("drive", "Pushes until it burns", Kind.NUMBER, 0.0, 200.0),
    Option("through", "Takes the body of another sound", Kind.SOUND_AMOUNT), Option("shaped", "Follows the volume of another sound", Kind.SOUND_AMOUNT),
    Option("in", "Where it is heard", Kind.PLACE), Option("times", "How many times it happens", Kind.COUNT), Option("gap", "Time between the times", Kind.RANGE, example = "0.1..0.4"),
    Option("under", "Gets lower while another sound plays: how much, and when that one starts", Kind.UNDER), Option("weight", "How heavy the thing is: note, time and thump together", Kind.WEIGHT),
  ).associateBy { it.name }
  val FLAGS = mapOf("reverse" to "Backwards")

  private val HARD = Option("hard", "From a finger to a hammer", Kind.NUMBER, 0.0, 100.0)
  private fun rate(about: String = "How many each second", top: Double = 3000.0) = Option("rate", about, Kind.NUMBER, 0.1, top)
  private fun size(example: String) = Option("size", "The smallest and the biggest", Kind.RANGE, example = example)
  private fun speed(example: String) = Option("speed", "How fast it goes along the time", Kind.CURVE, example = example)
  private val EVERY = Option("every", "Time of each one", Kind.TIME)
  private val IRREGULAR = Option("irregular", "How far from a machine it is", Kind.NUMBER, 0.0, 3.0, "0.2")
  private val PLAYED = listOf(EVERY, HARD, Option("last", "How long each note rings", Kind.TIME, example = "2s"), Option("strum", "Time between the notes of a chord", Kind.TIME, example = "0.03"),
    Option("vibrato", "Semitones, and times each second", Kind.SHAKE, example = "0.3x5"), Option("bow", "The way of the bow", Kind.BOW, example = "string"), Option("amp", "The amplifier", Kind.AMP, example = "warm"),
    Option("slide", "Joins the notes that touch, and how long it takes from one to the other", Kind.TIME, example = "0.05"), Option("chorus", "How much it swims", Kind.NUMBER), Option("mute", "The hand over the strings", Kind.NUMBER)).associateBy { it.name }
  /** The ones of each layer. */
  val OWN: Map<String, List<Option>> = mapOf(
    "tone" to listOf(Option("wave", "The shape of the wave", Kind.WAVE)), "hit" to listOf(HARD), "scrape" to listOf(HARD, speed("0.4>1>0.6")),
    "creak" to listOf(HARD, speed("18>60>35>95"), IRREGULAR), "roll" to listOf(HARD, speed("3>5>2")),
    "notes" to listOf(EVERY, HARD, Option("with", "What is played", Kind.MATERIAL)), "pad" to listOf(EVERY, HARD), "bass" to listOf(EVERY), "brass" to listOf(EVERY), "drum" to listOf(EVERY),
    "crunch" to listOf(rate(), size("900..5200")), "crackle" to listOf(rate()), "debris" to listOf(rate(top = 400.0), HARD, Option("last", "How long each piece rings", Kind.TIME)),
    "wind" to listOf(rate("How much it whistles", 100.0)), "bubbles" to listOf(rate(), size("300..1400")), "rain" to listOf(rate()), "chain" to listOf(rate()),
    "insect" to listOf(Option("speed", "Calls each second", Kind.NUMBER, 0.1, 40.0, "5")),
    "use" to listOf(Option("pitch", "Lower and slower, or higher and faster", Kind.NUMBER, 0.05, 8.0, "0.5"), Option("skip", "Time cut from the start", Kind.TIME)),
    "grains" to listOf(rate(), Option("size", "Time of each piece", Kind.TIME), Option("pitch", "The lowest and the highest piece", Kind.RANGE, example = "0.7..1.4")),
    "throat" to listOf(Option("pitch", "The melody of the voice", Kind.CURVE), Option("mouth", "How the mouth moves", Kind.MOUTH), Option("size", "How big the head is: 1 is a person", Kind.NUMBER, 0.2, 5.0, "1.8"),
      Option("rough", "How much it growls", Kind.NUMBER), Option("breath", "How much air", Kind.NUMBER), Option("jitter", "How unsure the voice is", Kind.NUMBER, 0.0, 50.0), Option("vibrato", "Semitones, and times each second", Kind.SHAKE, example = "0.3x5")),
    "sing" to listOf(EVERY, HARD, Option("voice", "Who sings", Kind.VOICE, example = "woman"), Option("breath", "How much air", Kind.NUMBER), Option("double", "Two more takes of the same voice behind it", Kind.NUMBER), Option("vibrato", "Semitones, and times each second", Kind.SHAKE, example = "0.3x5")),
    "creature" to listOf(Option("mood", "How it feels", Kind.MOOD))) + Instruments.ALL.associate { it.name to it.options.map(PLAYED::getValue) }
  private val CREATURE = setOf("at", "volume", "times", "gap", "under", "mood")

  fun of(layer: String, name: String): Option? =
    if (layer == "creature" && name !in CREATURE) null else OWN[layer]?.firstOrNull { it.name == name } ?: COMMON[name]
  fun all(layer: String): List<String> = (OWN[layer].orEmpty().map { it.name } + COMMON.keys).filter { layer != "creature" || it in CREATURE }
}

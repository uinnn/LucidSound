package net.vernearth.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** The notes of one step: `A4`, some together as `D3+A3+F#4`, or a chord as `Am`. A word that is both, as `C7`, is the note. */
internal fun together(text: String): List<Double>? {
  note(text)?.let { return if (it in 20.0..8000.0) listOf(it) else null }
  if ('+' in text) return text.split('+').map { n -> note(n)?.takeIf { it in 20.0..8000.0 } ?: return null }
  return chord(text, 3)
}

/** A place of the body that sounds more: its note, how wide it is in octaves, and how much it adds. */
internal class Peak(val hz: Double, val wide: Double, val much: Double)

/** How an instrument makes one note. [finish] is what all the notes pass through together, such as its wood or an amplifier. */
internal class Instrument(
  val name: String, val about: String, val example: String, val options: List<String>, val last: Double = 0.0,
  val finish: Work.(DoubleArray) -> DoubleArray = { it }, val play: Work.(hz: Double, held: Double, last: Double) -> DoubleArray
)

internal object Instruments {
  val AMPS = listOf("clean", "warm", "burst")

  /** Plays the steps: `-` is silence and `~` keeps the note before it. */
  fun play(work: Work, instrument: Instrument): DoubleArray = with(work) {
    val every = seconds("every", 0.5)
    val last = seconds("last", instrument.last)
    val strum = seconds("strum", 0.012)
    val out = DoubleArray(samples(every * words.size + max(last, 0.5) + strum * 8) + RATE / 10)
    var i = 0
    while (i < words.size) {
      val start = i++
      if (words[start] == "-" || words[start] == "~") continue
      while (i < words.size && words[i] == "~") i++
      way = null
      if ("slide" in options && together(words[start])!!.size == 1) i = slide(start, i, every)
      val loud = dice.between(0.88, 1.05)
      val late = dice.normal() * min(0.004, every * 0.04)
      for ((k, hz) in together(words[start])!!.withIndex())
        out.add(play(instrument, hz, (i - start) * every, last), samples(max(0.0, start * every + late + k * strum)), loud)
    }
    val end = out.indexOfLast { abs(it) > 1e-5 } + 1
    val y = instrument.finish(this, out.copyOf(max(end, 64)))
    if (instrument.name in PLAIN) y else y.breathing(Bows.air(this) ?: 1.0)
  }
  /** These are liked as they are, clean and close. */
  private val PLAIN = setOf("bass_guitar", "pizzicato", "electric_piano", "celesta")
  /** The walls and the air near a player. They mix the harmonics, that otherwise stay in line as in the chip of an old game. */
  private val AIR: DoubleArray = run {
    val random = java.util.Random(26)
    val y = DoubleArray(samples(0.26)) { i -> if (i < 130) 0.0 else random.nextGaussian() * exp(-i / (0.055 * RATE)) * min(1.0, (i - 130) / 500.0) }.below(4200.0).above(140.0)
    y.scaled(0.42 / sqrt(y.sumOf { it * it })).also { it[0] = 1.0 }
  }
  private fun DoubleArray.breathing(much: Double) = through(if (much == 1.0) AIR else AIR.change { v, i -> if (i == 0) v else v * much })

  /** Joins the notes that touch into a single breath: only the first one starts, and the others are reached by sliding. Gives where it ends. */
  private fun Work.slide(start: Int, next: Int, every: Double): Int {
    var end = next
    while (end < words.size && words[end] != "-" && (words[end] == "~" || together(words[end])!!.size == 1)) end++
    val first = together(words[start])!![0]
    val goals = DoubleArray(end - start)
    for (k in goals.indices) goals[k] = if (words[start + k] == "~") goals[k - 1] else 12 * ln(together(words[start + k])!![0] / first) / ln(2.0)
    val size = samples((end - start) * every + 1)
    val quick = exp(-1 / (max(0.002, seconds("slide", 0.05)) / 4 * RATE))
    var a = 0.0
    var b = 0.0
    way = DoubleArray(size) { val goal = goals[min(goals.size - 1, (seconds(it) / every).toInt())]; a = goal + (a - goal) * quick; b = a + (b - a) * quick; b }
    return end
  }
  private fun Work.play(instrument: Instrument, hz: Double, held: Double, last: Double) = instrument.play(this, hz, held, last)

  /**
   * A string that is plucked or struck at one [place] of it. [stiff] pulls the high notes up, as thick steel does; [many] strings a hair apart
   * make the tail of a piano; [damped] stops the note when its time ends.
   */
  private fun Work.string(hz: Double, held: Double, last: Double, place: Double, bright: Double, damp: Double, stiff: Double = 0.0, many: Int = 1, touch: Double = 0.03, damped: Boolean = false, pickup: Double = 0.0, real: Boolean = true): DoubleArray {
    val long = last * (220 / hz).pow(0.35).coerceIn(0.35, 1.8)
    val size = samples(if (damped) min(long * 1.2, held + 0.09) else long * 1.2)
    val out = DoubleArray(size)
    val shine = bright * (0.35 + 1.1 * hard)
    for (s in 0 until many) {
      val away = if (many == 1) 1.0 else 1 + (s - (many - 1) / 2.0) * 0.0007
      var n = 1
      while (n <= 60) {
        val f = hz * away * n * sqrt((1 + stiff * n * n) / (1 + stiff))
        if (f > 15000) break
        val loud = sin(PI * n * place) / n.toDouble().pow(0.8) * exp(-f / shine) * (if (pickup > 0) 0.15 + abs(sin(PI * n * pickup)) else 1.0) * dice.between(0.85, 1.1)
        if (abs(loud) > 1e-4 && !real) Material.ring(out, f, loud, long / 5 / (1 + damp * (f - hz) / 1000) * (if (s == 0) 1.0 else 0.6), 0.0, size)
        else if (abs(loud) > 1e-4) {
          // A string swings up and down, that the wood takes at once, and from side to side, that stays. The high notes go first, and none is equal to another.
          val much = loud * dice.between(0.55, 1.3) / n.toDouble().pow(0.25)
          val time = long / 5 / (1 + damp * (f - hz) / 900 + 0.6 * damp * (f / 2600).pow(2)) * dice.between(0.75, 1.25) * (if (s == 0) 1.0 else 0.7)
          Material.ring(out, f, much * 0.65, time * 0.3, dice.next(), size)
          Material.ring(out, f * (1 + 0.0005 * dice.normal()), much * 0.45, time, dice.next(), size)
        }
        n++
      }
    }
    val tap = samples(0.025)
    out.add(hiss(size = min(size, tap)).below(900 + 6000 * hard).change { v, i -> v * exp(-seconds(i) / 0.004) }, by = touch * out.peak())
    return out.ends(if (real) 0.0018 else 0.0006, if (damped) 0.07 else 0.05)
  }

  /** Air or a bow keeps the note alive. [parts] is how strong each harmonic is; the high ones come after the low ones and grow with `hard`. */
  private fun Work.kept(hz: Double, held: Double, rise: Double, fall: Double, parts: (Int) -> Double, air: Double, airBand: Double = 3.0, vibrato: Double = 0.0, scoop: Double = 0.0, grain: Double = 0.0, players: Int = 1): DoubleArray {
    val size = samples(held + fall)
    if (players > 1) {
      val all = DoubleArray(size + samples(0.06))
      repeat(players) { all.add(kept(hz * 2.0.pow((it - (players - 1) / 2.0) * 0.05 / 12), held, rise * dice.between(0.8, 1.4), fall, parts, air, airBand, vibrato * dice.between(0.6, 1.2), scoop * dice.between(0.3, 1.2), grain), samples(dice.between(0.0, 0.05))) }
      return all
    }
    val path = way
    val (much, rate) = options["vibrato"]?.split('x')?.map { it.toDouble() } ?: listOf(vibrato, dice.between(4.9, 5.7))
    val unsure = drift(6.0, size)
    val nervous = drift(45.0, size)
    val wait = min(0.35, held * 0.3)
    val turn = turns(size) { val t = seconds(it); hz * 2.0.pow(((path?.get(min(it, path.size - 1)) ?: 0.0) + much * sin(2 * PI * rate * t) * ((t - wait) / 0.35).coerceIn(0.0, 1.0) + 0.05 * unsure[it] + 0.035 * nervous[it] - scoop * exp(-t / 0.035)) / 12) }
    // The first harmonics, and nine groups of high ones that grow and fade each on its own, as no bow or breath is steady.
    val groups = Array(10) { DoubleArray(size) }
    val tilt = 0.75 - 0.55 * hard
    val top = hz * 2.0.pow((path?.max() ?: 0.0) / 12)
    var h = 1
    while (h <= 40 && top * h < 15000) {
      val loud = parts(h) * h.toDouble().pow(-tilt)
      val to = groups[if (h <= 3) 0 else 1 + h % 9]
      if (loud > 1e-4) { val start = if (h == 1) 0.0 else dice.next(); for (i in 0 until size) to[i] += loud * wave(turn[i] * h + start) }
      h++
    }
    val alive = Array(9) { drift(5.0 + it * 2.3, size) }
    val breath = if (air > 0) hiss(size = size).band(max(60.0, hz * 0.8), min(16000.0, hz * airBand + 1500)).steady() else null
    val level = max(1e-9, groups[0].strength())
    return sound(size) {
      val t = seconds(it)
      val open = min(1.0, t / rise).let { x -> x * x * (3 - 2 * x) } * (1 + 0.08 * unsure[it])
      val close = ((held + fall - t) / fall).coerceIn(0.0, 1.0)
      val puff = if (breath == null) 0.0 else breath[it] * air * level * (1 + 2.5 * exp(-t / 0.05)) * min(1.0, t / 0.01) * (1 - grain + grain * 2 * max(0.0, wave(turn[it])))
      var high = 0.0
      for (g in 0..8) high += groups[g + 1][it] * max(0.1, 1 + 0.4 * alive[g][it])
      (groups[0][it] * open + high * open * open + puff) * close
    }
  }

  /** A bar, a comb or a bell: each [parts] is note, strength and how long it rings beside the first. */
  private fun Work.bar(hz: Double, last: Double, touch: Double, vararg parts: Triple<Double, Double, Double>): DoubleArray {
    val long = last * (440 / hz).pow(0.4).coerceIn(0.4, 2.0)
    val out = DoubleArray(samples(long * 1.2))
    for ((note, loud, time) in parts) if (hz * note < 16000) Material.ring(out, hz * note, loud * if (note > 1.5) 0.3 + 1.1 * hard else 1.0, long * time / 5, 0.0, out.size)
    out.add(hiss(size = min(out.size, samples(0.02))).below(800 + 5000 * hard).change { v, i -> v * exp(-seconds(i) / 0.003) }, by = touch)
    return out.ends(0.0005, 0.04)
  }

  private fun seconds(i: Int) = i.toDouble() / RATE
  private fun DoubleArray.ends(rise: Double, fall: Double) = change { v, i -> v * min(1.0, seconds(i) / rise) * min(1.0, seconds(size - 1 - i) / fall) }

  private fun body(rest: Double, vararg peaks: Peak): Work.(DoubleArray) -> DoubleArray = { y ->
    val gains = DoubleArray(1025) { k -> val hz = max(20.0, k * RATE / 2048.0); max(0.05, rest + peaks.sumOf { p -> p.much * exp(-(ln(hz / p.hz) / ln(2.0) / p.wide).pow(2)) }) }
    y.shape(2048) { hz, _ -> gains[(hz * 2048 / RATE + 0.5).toInt().coerceAtMost(1024)] }
  }

  /** The many small places where a box of wood sounds more or less. They make a bow sound like a violin, and not like a machine. */
  private fun grained(rest: Double, seed: Int, from: Double, vararg peaks: Peak): Work.(DoubleArray) -> DoubleArray {
    val random = java.util.Random(seed.toLong())
    return body(rest, *peaks, *Array(34) { Peak(from * (6500 / from).pow((it + random.nextDouble()) / 34), 0.07 + 0.05 * random.nextDouble(), if (it % 2 == 0) 0.55 else -0.22) })
  }

  private fun bowed(name: String, plain: Work.(DoubleArray) -> DoubleArray): Work.(DoubleArray) -> DoubleArray = { if ("bow" in options) Bows.box(this, name, it) else plain(it) }

  /** Two copies that come a little late, and never by the same time. */
  private fun DoubleArray.chorus(much: Double): DoubleArray {
    if (much <= 0) return this
    val from = this
    return DoubleArray(size + RATE / 25) { i ->
      val t = seconds(i)
      fun copy(rate: Double, start: Double) = from.at(i - RATE * (0.013 + 0.0035 * sin(2 * PI * (rate * t + start))))
      (if (i < from.size) from[i] else 0.0) + 0.75 * much * (copy(0.63, 0.0) + copy(0.81, 0.4))
    }
  }

  /** Pushes the valves and plays through the paper of a speaker, that has no sub and no shine. */
  private fun DoubleArray.amplifier(kind: String): DoubleArray {
    val (push, top) = when (kind) { "burst" -> 16.0 to 4300.0; "warm" -> 3.5 to 5000.0; else -> 1.2 to 5200.0 }
    val flat = tanh(0.12)
    return above(75.0).even().change { v, _ -> tanh(push * v + 0.12) - flat }
      .shape { hz, _ -> (1 + 0.55 * exp(-(ln(max(20.0, hz) / 2400) / 0.55).pow(2))) / sqrt(1 + (hz / top).pow(8)) }
  }

  private val PLUCK = listOf("every", "hard", "last", "strum")
  private val KEPT = listOf("every", "hard", "vibrato", "slide")
  private fun table(vararg loud: Double): (Int) -> Double = { loud.getOrElse(it - 1) { _ -> loud.last() * (loud.size.toDouble() / it).pow(3) } }
  private val WOODEN = body(0.6, Peak(105.0, 0.35, 0.9), Peak(210.0, 0.35, 0.8), Peak(420.0, 0.4, 0.4), Peak(2600.0, 0.8, 0.35))

  val ALL = listOf(
    Instrument("guitar", "Electric guitar, with its amplifier and a chorus", "D4 F#4 A4 D5 every 0.2 chorus 60 amp clean", PLUCK + listOf("amp", "chorus", "mute"), 2.6,
      { it.amplifier(options["amp"] ?: "clean").chorus(number("chorus", 0.0) / 100) }) { hz, held, last ->
      val mute = number("mute", 0.0) / 100
      string(hz, held, last * (1 - 0.9 * mute), 0.13, 5200 * (1 - 0.7 * mute), 0.5, 0.00004, many = 2, touch = 0.05, pickup = 0.21)
    },
    Instrument("acoustic", "Acoustic guitar", "G Em C D every 0.8 strum 0.03", PLUCK, 2.4, WOODEN) { hz, held, last -> string(hz, held, last, 0.19, 4200.0, 0.9, 0.00003, touch = 0.08) },
    Instrument("ukulele", "Small, with strings of nylon", "C4+E4+G4+C5 - A4 G4 every 0.25", PLUCK, 1.1, body(0.5, Peak(300.0, 0.5, 0.9), Peak(650.0, 0.5, 0.5))) { hz, held, last -> string(hz, held, last, 0.27, 2600.0, 1.1, touch = 0.07) },
    Instrument("banjo", "Dry and bright, over a skin", "G4 B4 D5 G5 D5 B4 every 0.14", PLUCK, 0.9, body(0.35, Peak(420.0, 0.6, 0.8), Peak(1100.0, 0.7, 0.8), Peak(3000.0, 0.7, 0.6))) { hz, held, last -> string(hz, held, last, 0.07, 7000.0, 0.7, touch = 0.14) },
    Instrument("bass_guitar", "Electric bass, that stops with each step", "D2 ~ A2 D2 - D3 A2 C#2 every 0.25", PLUCK, 3.0, { it.above(32.0) }) { hz, held, last -> string(hz, held, last, 0.22, 1300.0, 1.6, 0.00008, touch = 0.05, damped = true, real = false) },
    Instrument("harp", "Each string keeps singing", "C4 E4 G4 C5 E5 G5 every 0.15", PLUCK, 4.0, body(0.7, Peak(240.0, 0.8, 0.6))) { hz, held, last -> string(hz, held, last, 0.38, 2400.0, 0.8, touch = 0.02) },
    Instrument("piano", "Hammers over three strings", "C4+E4+G4 - E5 D5 C5 every 0.3", PLUCK, 5.0, body(0.8, Peak(130.0, 0.9, 0.35), Peak(1900.0, 0.9, 0.2))) { hz, held, last -> string(hz, held, last, 0.12, 2300.0, 0.7, 0.00035, many = 3, touch = 0.06) },
    Instrument("electric_piano", "Soft bells inside an amplifier", "Am F C G every 1", PLUCK, 3.0, { y -> val x = y.even(); x.change { v, i -> tanh(1.3 * v) * (1 + 0.16 * sin(2 * PI * 4.6 * seconds(i))) } }) { hz, _, last ->
      bar(hz, last, 0.02, Triple(1.0, 1.0, 1.0), Triple(2.0, 0.22, 0.6), Triple(3.0, 0.07, 0.4), Triple(7.0, 0.10, 0.12), Triple(14.0, 0.05, 0.05))
    },
    Instrument("harpsichord", "Plucked by a feather, always with the same strength", "D4 F4 A4 D5 C#5 A4 every 0.18", PLUCK, 2.2, body(0.7, Peak(1500.0, 1.0, 0.5))) { hz, held, last -> string(hz, held, last, 0.06, 9500.0, 0.35, 0.00002, many = 2, touch = 0.1) },
    Instrument("violin", "A bow over the smallest strings", "A4 ~ B4 C5 ~ ~ every 0.3 slide 0.05", KEPT + "bow", finish = bowed("violin", grained(0.35, 7, 300.0, Peak(280.0, 0.3, 0.6), Peak(460.0, 0.3, 0.7), Peak(2700.0, 0.6, 0.6)))) { hz, held, _ -> if ("bow" in options) Bows.play(this, hz, held) else kept(hz, held, 0.10, 0.14, { 1.0 / it }, 0.10, 5.0, 0.24, 0.12, 0.7) },
    Instrument("cello", "Deep and close to a voice", "D3 ~ ~ F3 A3 ~ every 0.4 slide 0.06", KEPT + "bow", finish = bowed("cello", grained(0.4, 11, 160.0, Peak(110.0, 0.4, 0.7), Peak(220.0, 0.4, 0.7), Peak(600.0, 0.6, 0.35)))) { hz, held, _ -> if ("bow" in options) Bows.play(this, hz, held) else kept(hz, held, 0.13, 0.18, { 1.0 / it }, 0.08, 6.0, 0.2, 0.1, 0.7) },
    Instrument("contrabass", "The biggest one with a bow", "E2 ~ ~ ~ G2 ~ every 0.4", KEPT, finish = grained(0.45, 13, 110.0, Peak(80.0, 0.5, 0.8), Peak(170.0, 0.4, 0.6))) { hz, held, _ -> kept(hz, held, 0.17, 0.22, { 1.0 / it }, 0.10, 7.0, 0.1, 0.1, 0.7) },
    Instrument("flute", "Air over a hole", "D5 E5 F#5 ~ A5 ~ every 0.3", KEPT) { hz, held, _ -> kept(hz, held, 0.06, 0.09, table(1.0, 0.42, 0.2, 0.06, 0.035), 0.22, 3.0, 0.13, 0.2, 0.3) },
    Instrument("clarinet", "Hollow: almost only the odd harmonics", "E4 ~ G4 A4 ~ ~ every 0.3", KEPT) { hz, held, _ -> kept(hz, held, 0.05, 0.08, table(1.0, 0.04, 0.55, 0.05, 0.32, 0.07, 0.18, 0.07, 0.10), 0.03, vibrato = 0.03) },
    Instrument("oboe", "Thin and nasal", "A4 ~ G4 F4 ~ ~ every 0.3", KEPT, finish = body(0.4, Peak(1150.0, 0.5, 1.4), Peak(2900.0, 0.5, 0.7))) { hz, held, _ -> kept(hz, held, 0.05, 0.08, { 1.0 / it.toDouble().pow(0.7) }, 0.03, vibrato = 0.14) },
    Instrument("trumpet", "The harder, the brighter", "G4 G4 C5 ~ ~ ~ every 0.25", KEPT, finish = body(0.4, Peak(1250.0, 0.9, 1.0), Peak(2600.0, 0.6, 0.5), Peak(200.0, 0.8, -0.2))) { hz, held, _ -> kept(hz, held, 0.055, 0.07, { exp(-(it - 1) / (1.8 + 7.0 * hard)) * if (it == 1) 0.75 else 1.0 }, 0.05, 6.0, 0.06, 0.7, 0.6) },
    Instrument("saxophone", "Hoarse and warm", "F4 ~ A4 C5 ~ ~ every 0.3 slide 0.04", KEPT, finish = { y -> body(0.4, Peak(480.0, 0.5, 0.7), Peak(1350.0, 0.45, 0.8), Peak(2700.0, 0.4, 0.35))(this, y).even().change { v, _ -> tanh(1.8 * v + 0.25) - tanh(0.25) } }) { hz, held, _ -> kept(hz, held, 0.045, 0.1, { (if (it % 2 == 0) 0.75 else 1.0) / it.toDouble().pow(0.95) }, 0.2, 6.0, 0.16, 0.7, 0.8) },
    Instrument("organ", "Pipes that never breathe", "Am ~ F ~ every 0.8", listOf("every", "hard", "vibrato")) { hz, held, _ -> kept(hz, held, 0.03, 0.12, { when (it) { 1 -> 1.0; 2 -> 0.7; 3 -> 0.3; 4 -> 0.45; 6 -> 0.15; 8 -> 0.25; 16 -> 0.06; else -> 0.0 } }, 0.02) },
    Instrument("accordion", "Two reeds that do not agree", "Am ~ E4 F4 E4 ~ every 0.3", KEPT, finish = body(0.6, Peak(800.0, 0.8, 0.5), Peak(2200.0, 0.8, 0.4))) { hz, held, _ ->
      val parts = { h: Int -> 1.0 / h.toDouble().pow(0.9) }
      kept(hz * 0.9975, held, 0.06, 0.08, parts, 0.03).also { it.add(kept(hz * 1.0025, held, 0.06, 0.08, parts, 0.0)) }
    },
    Instrument("marimba", "Bars of wood over pipes", "C4 E4 G4 E4 A4 G4 every 0.2", PLUCK, 1.0) { hz, _, last -> bar(hz, last, 0.12, Triple(1.0, 1.0, 1.0), Triple(3.93, 0.22, 0.25), Triple(9.3, 0.07, 0.08)) },
    Instrument("vibraphone", "Bars of metal, with a fan that turns", "Am ~ E5 C5 every 0.5", PLUCK, 4.0, { y -> y.change { v, i -> v * (0.8 + 0.2 * sin(2 * PI * 5 * seconds(i))) } }) { hz, _, last -> bar(hz, last, 0.03, Triple(1.0, 1.0, 1.0), Triple(3.98, 0.18, 0.4), Triple(10.0, 0.05, 0.12)) },
    Instrument("music_box", "A little comb of steel", "E6 C6 G5 C6 E6 ~ every 0.25", PLUCK, 2.2, { it.above(200.0) }) { hz, _, last -> bar(hz, last, 0.05, Triple(1.0, 1.0, 1.0), Triple(2.0, 0.12, 0.6), Triple(6.27, 0.20, 0.25), Triple(17.5, 0.04, 0.08)) },
    Instrument("viola", "Between the violin and the cello", "D4 ~ F4 E4 ~ ~ every 0.35 slide 0.05", KEPT + "bow", finish = bowed("viola", grained(0.38, 9, 220.0, Peak(220.0, 0.3, 0.6), Peak(380.0, 0.3, 0.7)))) { hz, held, _ -> if ("bow" in options) Bows.play(this, hz, held) else kept(hz, held, 0.11, 0.15, { 1.0 / it }, 0.09, 5.0, 0.22, 0.1, 0.7) },
    Instrument("strings", "Many bows together", "Dm ~ Bb ~ F ~ C ~ every 0.7", KEPT, finish = grained(0.45, 17, 200.0, Peak(300.0, 0.6, 0.5))) { hz, held, _ -> kept(hz, held, 0.28, 0.4, { 1.0 / it }, 0.05, 5.0, 0.2, 0.05, 0.4, 5) },
    Instrument("pizzicato", "The violin played with a finger", "D4 A4 F4 A4 E4 A4 every 0.2", PLUCK, 0.55, grained(0.4, 7, 300.0, Peak(280.0, 0.3, 0.8), Peak(460.0, 0.3, 0.7))) { hz, held, last -> string(hz, held, last, 0.24, 2600.0, 1.4, touch = 0.08, real = false) },
    Instrument("mandolin", "Pairs of steel strings", "A4 ~ C5 A4 G4 E4 every 0.18", PLUCK, 1.2, body(0.5, Peak(350.0, 0.5, 0.7), Peak(900.0, 0.6, 0.5))) { hz, held, last -> string(hz, held, last, 0.11, 6000.0, 0.8, 0.00003, 2, 0.1) },
    Instrument("lute", "Old and soft", "D3+A3 D4 F4 E4 D4 A3 every 0.3", PLUCK, 1.8, body(0.6, Peak(180.0, 0.5, 0.6), Peak(500.0, 0.6, 0.4))) { hz, held, last -> string(hz, held, last, 0.21, 2900.0, 1.0, many = 2, touch = 0.06) },
    Instrument("sitar", "The bridge buzzes with the string", "D4 ~ E4 F4 ~ D4 every 0.3", PLUCK, 3.0, { y -> val x = y.even(); body(0.5, Peak(1800.0, 0.8, 0.8))(this, x.change { v, _ -> tanh(4 * v + 0.3) - tanh(0.3) }) }) { hz, held, last -> string(hz, held, last, 0.05, 9000.0, 0.25, many = 2, touch = 0.12) },
    Instrument("koto", "Silk over a long box", "D4 E4 G4 A4 C5 ~ every 0.25", PLUCK, 2.0, body(0.6, Peak(400.0, 0.7, 0.5), Peak(1500.0, 0.6, 0.4))) { hz, held, last -> string(hz, held, last, 0.09, 5200.0, 0.75, touch = 0.14) },
    Instrument("recorder", "A simple pipe of wood", "D5 F5 E5 D5 C5 ~ every 0.28", KEPT) { hz, held, _ -> kept(hz, held, 0.035, 0.05, table(1.0, 0.08, 0.22, 0.03, 0.05), 0.10, 4.0, 0.05, 0.25, 0.2) },
    Instrument("pan_flute", "More air than note", "A4 C5 D5 ~ C5 A4 every 0.35", KEPT) { hz, held, _ -> kept(hz, held, 0.05, 0.14, table(1.0, 0.06, 0.25, 0.02, 0.05), 0.5, 2.5, 0.18, 0.4, 0.2) },
    Instrument("whistle", "Someone who walks alone", "A5 ~ G5 A5 D6 ~ every 0.28 slide 0.09", KEPT) { hz, held, _ -> kept(hz, held, 0.05, 0.08, table(1.0, 0.04, 0.02), 0.14, 1.5, 0.3, 0.8) },
    Instrument("bagpipe", "Loud, and never stops to breathe", "A4 ~ B4 D5 B4 A4 every 0.25", KEPT, finish = body(0.4, Peak(1000.0, 0.6, 1.0), Peak(3000.0, 0.6, 0.7))) { hz, held, _ -> kept(hz, held, 0.015, 0.03, { 1.0 / it.toDouble().pow(0.55) }, 0.03) },
    Instrument("harmonica", "Small reeds between the hands", "G4+B4 ~ A4 G4 D4+G4 ~ every 0.35", KEPT, finish = { y -> body(0.45, Peak(1700.0, 0.7, 0.9), Peak(550.0, 0.5, 0.4))(this, y).change { v, i -> v * (0.85 + 0.15 * sin(2 * PI * 4.8 * seconds(i))) } }) { hz, held, _ -> kept(hz, held, 0.05, 0.08, { 1.0 / it.toDouble().pow(0.8) }, 0.10, 5.0, 0.05, 0.5, 0.5) },
    Instrument("french_horn", "Round and far", "D4 ~ A4 ~ G4 F4 every 0.35", KEPT, finish = body(0.5, Peak(340.0, 0.8, 0.8))) { hz, held, _ -> kept(hz, held, 0.09, 0.14, { exp(-(it - 1) / (1.0 + 3.0 * hard)) }, 0.03, vibrato = 0.03, scoop = 0.4) },
    Instrument("trombone", "Slides from note to note", "Bb2 ~ F3 ~ D3 ~ every 0.35 slide 0.12", KEPT, finish = body(0.45, Peak(520.0, 0.8, 0.9), Peak(1500.0, 0.6, 0.35))) { hz, held, _ -> kept(hz, held, 0.06, 0.09, { exp(-(it - 1) / (2.0 + 7.0 * hard)) }, 0.04, vibrato = 0.08, scoop = 0.5, grain = 0.5) },
    Instrument("tuba", "The ground of the brass", "D2 - A2 - D2 F2 every 0.35", KEPT, finish = body(0.5, Peak(230.0, 0.9, 0.8))) { hz, held, _ -> kept(hz, held, 0.07, 0.1, { exp(-(it - 1) / (1.5 + 4.0 * hard)) }, 0.05, vibrato = 0.02, scoop = 0.5, grain = 0.5) },
    Instrument("choir", "Many people singing \"ah\"", "Dm ~ Bb ~ F ~ C ~ every 0.7", KEPT, finish = body(0.12, Peak(750.0, 0.35, 1.2), Peak(1150.0, 0.25, 0.8), Peak(2800.0, 0.25, 0.5), Peak(250.0, 0.8, 0.4))) { hz, held, _ -> kept(hz, held, 0.2, 0.35, { 1.0 / it.toDouble().pow(1.1) }, 0.12, 6.0, 0.25, 0.3, 0.3, 6) },
    Instrument("celesta", "A piano of little bells", "D5 F5 A5 G5 E5 ~ every 0.22", PLUCK, 1.8) { hz, _, last -> bar(hz, last, 0.05, Triple(1.0, 1.0, 1.0), Triple(2.0, 0.1, 0.5), Triple(4.0, 0.22, 0.4), Triple(9.2, 0.05, 0.1)) },
    Instrument("glockenspiel", "Bright bars of steel", "D6 A5 F5 A5 D6 ~ every 0.2", PLUCK, 2.5) { hz, _, last -> bar(hz, last, 0.08, Triple(1.0, 1.0, 1.0), Triple(2.76, 0.4, 0.5), Triple(5.4, 0.25, 0.25), Triple(8.93, 0.1, 0.12)) },
    Instrument("xylophone", "Dry bars of hard wood", "D5 E5 F5 A5 F5 D5 every 0.14", PLUCK, 0.45) { hz, _, last -> bar(hz, last, 0.2, Triple(1.0, 1.0, 1.0), Triple(3.0, 0.45, 0.5), Triple(6.1, 0.2, 0.25), Triple(10.2, 0.08, 0.12)) },
    Instrument("tubular_bells", "The bells of a tower, indoors", "D4 ~ A4 ~ F4 ~ every 0.5", PLUCK, 5.0) { hz, _, last -> bar(hz, last, 0.04, Triple(1.0, 1.0, 1.0), Triple(2.0, 0.55, 0.8), Triple(1.502, 0.3, 0.7), Triple(2.76, 0.3, 0.4), Triple(4.1, 0.22, 0.3), Triple(5.43, 0.15, 0.2)) },
    Instrument("kalimba", "Tongues of metal under the thumbs", "D4 A4 F4 C5 A4 D5 every 0.2", PLUCK, 1.2, body(0.7, Peak(300.0, 0.6, 0.5))) { hz, _, last -> bar(hz, last, 0.16, Triple(1.0, 1.0, 1.0), Triple(5.4, 0.16, 0.12), Triple(2.0, 0.06, 0.4), Triple(14.0, 0.05, 0.04)) },
    Instrument("steel_drum", "A pan from the islands", "D4 F4 A4 G4 E4 ~ every 0.22", PLUCK, 1.1) { hz, _, last -> bar(hz, last, 0.08, Triple(1.0, 1.0, 1.0), Triple(2.0, 0.6, 0.7), Triple(3.01, 0.28, 0.5), Triple(4.05, 0.16, 0.35), Triple(1.006, 0.35, 0.8)) },
    Instrument("timpani", "Drums with a note", "D2 - D2 A2 D2 ~ every 0.25", PLUCK, 1.3) { hz, _, last -> bar(hz, last, 0.15, Triple(1.0, 1.0, 1.0), Triple(1.5, 0.55, 0.7), Triple(1.99, 0.35, 0.6), Triple(2.44, 0.2, 0.45), Triple(2.9, 0.12, 0.35)) },
  )
}

/** The pieces of a drum kit and of the hands, beyond the first four. */
internal object Drums {
  val MORE = listOf("open_hat", "ride", "crash", "clap", "rim", "cowbell", "shaker", "tambourine", "conga", "bongo", "triangle", "woodblock")
  fun long(name: String) = when (name) { "crash" -> 2.2; "ride", "triangle" -> 1.4; "open_hat" -> 0.6; else -> 0.45 }

  fun hit(work: Work, name: String, size: Int): DoubleArray = with(work) {
    fun fade(i: Int, time: Double) = exp(-i / (time * RATE))
    /** Notes that agree with nothing: what makes metal of a cymbal. */
    fun cymbal(time: Double, low: Double, tone: Double): DoubleArray {
      val y = hiss(size = size).above(low)
      val ring = DoubleArray(size)
      repeat(28) { Material.ring(ring, low * 0.6 * dice.between(1.0, 5.0), dice.between(0.3, 1.0), time * dice.between(0.3, 1.0), dice.next(), size) }
      val a = y.steady(); val b = ring.steady()
      return sound(size) { ((1 - tone) * a[it] + tone * b[it]) * (0.75 * fade(it, time) + 0.6 * fade(it, 0.02)) }
    }
    fun rings(time: Double, touch: Double, vararg notes: Double): DoubleArray {
      val y = DoubleArray(size)
      for ((k, f) in notes.withIndex()) Material.ring(y, f, 1.0 / (k + 1), time / (1 + 0.4 * k), 0.0, size)
      return y.also { it.add(hiss(size = min(size, 900)).change { v, i -> v * fade(i, 0.002) }, by = touch) }
    }
    fun skin(hz: Double, time: Double): DoubleArray { val turn = turns(size) { hz * (1 + 0.35 * fade(it, 0.012)) }; val slap = hiss(size = size).band(900.0, 5000.0); return sound(size) { wave(turn[it]) * fade(it, time) + 0.3 * wave(turn[it] * 1.6) * fade(it, time / 3) + 0.5 * slap[it] * fade(it, 0.006) } }
    when (name) {
      "open_hat" -> cymbal(0.16, 6500.0, 0.35)
      "ride" -> cymbal(0.45, 4200.0, 0.75)
      "crash" -> cymbal(0.65, 3000.0, 0.35)
      "clap" -> { val y = hiss(size = size).band(800.0, 3800.0); sound(size) { i -> var loud = 0.0; for (k in 0..3) { val j = i - samples(0.011 * k); if (j >= 0) loud += fade(j, if (k == 3) 0.05 else 0.003) }; y[i] * loud } }
      "rim" -> rings(0.012, 0.5, 1700.0, 820.0, 2650.0)
      "cowbell" -> rings(0.07, 0.2, 562.0, 845.0, 1690.0, 2540.0)
      "shaker" -> hiss(size = size).above(5000.0).change { v, i -> v * min(1.0, i / (0.03 * RATE)) * fade(i, 0.03) }
      "tambourine" -> { val y = cymbal(0.09, 5200.0, 0.8); val again = drift(28.0, size); sound(size) { y[it] * (1 + 0.6 * again[it]) } }
      "conga" -> skin(195.0, 0.11)
      "bongo" -> skin(390.0, 0.06)
      "triangle" -> rings(0.45, 0.05, 4100.0, 5230.0, 6890.0, 9400.0)
      else -> rings(0.018, 0.3, 880.0, 1420.0)
    }
  }
}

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
      val loud = dice.between(0.88, 1.05)
      val late = dice.normal() * min(0.004, every * 0.04)
      for ((k, hz) in together(words[start])!!.withIndex())
        out.add(play(instrument, hz, (i - start) * every, last), samples(max(0.0, start * every + late + k * strum)), loud)
    }
    val end = out.indexOfLast { abs(it) > 1e-5 } + 1
    instrument.finish(this, out.copyOf(max(end, 64)))
  }
  private fun Work.play(instrument: Instrument, hz: Double, held: Double, last: Double) = instrument.play(this, hz, held, last)

  /**
   * A string that is plucked or struck at one [place] of it. [stiff] pulls the high notes up, as thick steel does; [many] strings a hair apart
   * make the tail of a piano; [damped] stops the note when its time ends.
   */
  private fun Work.string(hz: Double, held: Double, last: Double, place: Double, bright: Double, damp: Double, stiff: Double = 0.0, many: Int = 1, touch: Double = 0.03, damped: Boolean = false): DoubleArray {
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
        val loud = sin(PI * n * place) / n.toDouble().pow(0.8) * exp(-f / shine) * dice.between(0.85, 1.1)
        if (abs(loud) > 1e-4) Material.ring(out, f, loud, long / 5 / (1 + damp * (f - hz) / 1000) * (if (s == 0) 1.0 else 0.6), 0.0, size)
        n++
      }
    }
    val tap = samples(0.025)
    out.add(hiss(size = min(size, tap)).below(900 + 6000 * hard).change { v, i -> v * exp(-seconds(i) / 0.004) }, by = touch * out.peak())
    return out.ends(0.0006, if (damped) 0.07 else 0.05)
  }

  /** Air or a bow keeps the note alive. [parts] is how strong each harmonic is; the high ones come after the low ones and grow with `hard`. */
  private fun Work.kept(hz: Double, held: Double, rise: Double, fall: Double, parts: (Int) -> Double, air: Double, airBand: Double = 3.0, vibrato: Double = 0.0, scoop: Double = 0.0): DoubleArray {
    val size = samples(held + fall)
    val (much, rate) = options["vibrato"]?.split('x')?.map { it.toDouble() } ?: listOf(vibrato, 5.3)
    val unsure = drift(6.0, size)
    val wait = min(0.35, held * 0.3)
    val turn = turns(size) { val t = seconds(it); hz * 2.0.pow((much * sin(2 * PI * rate * t) * ((t - wait) / 0.35).coerceIn(0.0, 1.0) + 0.04 * unsure[it] - scoop * exp(-t / 0.035)) / 12) }
    val low = DoubleArray(size)
    val high = DoubleArray(size)
    val tilt = 0.55 - 0.55 * hard
    var h = 1
    while (h <= 40 && hz * h < 14000) {
      val loud = parts(h) * h.toDouble().pow(-tilt)
      val to = if (h <= 3) low else high
      if (loud > 1e-4) { val start = dice.next(); for (i in 0 until size) to[i] += loud * wave(turn[i] * h + start) }
      h++
    }
    val breath = if (air > 0) hiss(size = size).band(max(60.0, hz * 0.8), min(16000.0, hz * airBand + 1500)).steady() else null
    val level = max(1e-9, low.strength())
    return sound(size) {
      val t = seconds(it)
      val open = min(1.0, t / rise).let { x -> x * x * (3 - 2 * x) } * (1 + 0.08 * unsure[it])
      val close = ((held + fall - t) / fall).coerceIn(0.0, 1.0)
      val puff = if (breath == null) 0.0 else breath[it] * air * level * (1 + 2.5 * exp(-t / 0.05)) * min(1.0, t / 0.01)
      (low[it] * open + high[it] * open * open + puff) * close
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
    val gains = DoubleArray(1025) { k -> val hz = max(20.0, k * RATE / 2048.0); rest + peaks.sumOf { p -> p.much * exp(-(ln(hz / p.hz) / ln(2.0) / p.wide).pow(2)) } }
    y.shape(2048) { hz, _ -> gains[(hz * 2048 / RATE + 0.5).toInt().coerceAtMost(1024)] }
  }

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
    val (push, top) = when (kind) { "burst" -> 16.0 to 4300.0; "warm" -> 3.5 to 5000.0; else -> 0.9 to 7500.0 }
    val flat = tanh(0.12)
    return above(75.0).even().change { v, _ -> tanh(push * v + 0.12) - flat }
      .shape { hz, _ -> (1 + 0.9 * exp(-(ln(max(20.0, hz) / 2700) / 0.55).pow(2))) / sqrt(1 + (hz / top).pow(8)) }
  }

  private val PLUCK = listOf("every", "hard", "last", "strum")
  private val KEPT = listOf("every", "hard", "vibrato")
  private fun table(vararg loud: Double): (Int) -> Double = { loud.getOrElse(it - 1) { _ -> loud.last() * (loud.size.toDouble() / it).pow(3) } }
  private val WOODEN = body(0.6, Peak(105.0, 0.35, 0.9), Peak(210.0, 0.35, 0.8), Peak(420.0, 0.4, 0.4), Peak(2600.0, 0.8, 0.35))

  val ALL = listOf(
    Instrument("guitar", "Electric guitar, with its amplifier and a chorus", "D4 F#4 A4 D5 every 0.2 chorus 60 amp clean", PLUCK + listOf("amp", "chorus", "mute"), 2.6,
      { it.amplifier(options["amp"] ?: "clean").chorus(number("chorus", 0.0) / 100) }) { hz, held, last ->
      val mute = number("mute", 0.0) / 100
      string(hz, held, last * (1 - 0.9 * mute), 0.13, 5200 * (1 - 0.7 * mute), 0.55, 0.00004)
    },
    Instrument("acoustic", "Acoustic guitar", "G Em C D every 0.8 strum 0.03", PLUCK, 2.4, WOODEN) { hz, held, last -> string(hz, held, last, 0.19, 4200.0, 0.9, 0.00003, touch = 0.08) },
    Instrument("ukulele", "Small, with strings of nylon", "C4+E4+G4+C5 - A4 G4 every 0.25", PLUCK, 1.1, body(0.5, Peak(300.0, 0.5, 0.9), Peak(650.0, 0.5, 0.5))) { hz, held, last -> string(hz, held, last, 0.27, 2600.0, 1.1, touch = 0.07) },
    Instrument("banjo", "Dry and bright, over a skin", "G4 B4 D5 G5 D5 B4 every 0.14", PLUCK, 0.9, body(0.35, Peak(420.0, 0.6, 0.8), Peak(1100.0, 0.7, 0.8), Peak(3000.0, 0.7, 0.6))) { hz, held, last -> string(hz, held, last, 0.07, 7000.0, 0.7, touch = 0.14) },
    Instrument("bass_guitar", "Electric bass, that stops with each step", "D2 ~ A2 D2 - D3 A2 C#2 every 0.25", PLUCK, 3.0, { it.above(32.0) }) { hz, held, last -> string(hz, held, last, 0.22, 1300.0, 1.6, 0.00008, touch = 0.05, damped = true) },
    Instrument("harp", "Each string keeps singing", "C4 E4 G4 C5 E5 G5 every 0.15", PLUCK, 4.0, body(0.7, Peak(240.0, 0.8, 0.6))) { hz, held, last -> string(hz, held, last, 0.38, 2400.0, 0.8, touch = 0.02) },
    Instrument("piano", "Hammers over three strings", "C4+E4+G4 - E5 D5 C5 every 0.3", PLUCK, 5.0, body(0.8, Peak(130.0, 0.9, 0.35), Peak(1900.0, 0.9, 0.2))) { hz, held, last -> string(hz, held, last, 0.12, 2300.0, 0.7, 0.00035, many = 3, touch = 0.06) },
    Instrument("electric_piano", "Soft bells inside an amplifier", "Am F C G every 1", PLUCK, 3.0, { y -> val x = y.even(); x.change { v, i -> tanh(1.3 * v) * (1 + 0.16 * sin(2 * PI * 4.6 * seconds(i))) } }) { hz, _, last ->
      bar(hz, last, 0.02, Triple(1.0, 1.0, 1.0), Triple(2.0, 0.22, 0.6), Triple(3.0, 0.07, 0.4), Triple(7.0, 0.10, 0.12), Triple(14.0, 0.05, 0.05))
    },
    Instrument("harpsichord", "Plucked by a feather, always with the same strength", "D4 F4 A4 D5 C#5 A4 every 0.18", PLUCK, 2.2, body(0.7, Peak(1500.0, 1.0, 0.5))) { hz, held, last -> string(hz, held, last, 0.06, 9500.0, 0.35, 0.00002, many = 2, touch = 0.1) },
    Instrument("violin", "A bow over the smallest strings", "A4 ~ B4 C5 ~ ~ every 0.3", KEPT, finish = body(0.35, Peak(280.0, 0.3, 0.6), Peak(460.0, 0.3, 0.8), Peak(1100.0, 0.6, 0.4), Peak(2700.0, 0.6, 0.9))) { hz, held, _ -> kept(hz, held, 0.09, 0.12, { 1.0 / it }, 0.06, vibrato = 0.28, scoop = 0.15) },
    Instrument("cello", "Deep and close to a voice", "D3 ~ ~ F3 A3 ~ every 0.4", KEPT, finish = body(0.4, Peak(110.0, 0.4, 0.7), Peak(220.0, 0.4, 0.8), Peak(600.0, 0.6, 0.5), Peak(1500.0, 0.7, 0.35))) { hz, held, _ -> kept(hz, held, 0.12, 0.16, { 1.0 / it }, 0.05, 5.0, 0.22, 0.12) },
    Instrument("contrabass", "The biggest one with a bow", "E2 ~ ~ ~ G2 ~ every 0.4", KEPT, finish = body(0.45, Peak(80.0, 0.5, 0.8), Peak(170.0, 0.4, 0.7), Peak(500.0, 0.7, 0.3))) { hz, held, _ -> kept(hz, held, 0.16, 0.2, { 1.0 / it }, 0.07, 6.0, 0.12, 0.1) },
    Instrument("flute", "Air over a hole", "D5 E5 F#5 ~ A5 ~ every 0.3", KEPT) { hz, held, _ -> kept(hz, held, 0.07, 0.09, table(1.0, 0.35, 0.16, 0.05, 0.03), 0.16, 4.0, 0.16) },
    Instrument("clarinet", "Hollow: almost only the odd harmonics", "E4 ~ G4 A4 ~ ~ every 0.3", KEPT) { hz, held, _ -> kept(hz, held, 0.05, 0.08, table(1.0, 0.04, 0.55, 0.05, 0.32, 0.07, 0.18, 0.07, 0.10), 0.03, vibrato = 0.03) },
    Instrument("oboe", "Thin and nasal", "A4 ~ G4 F4 ~ ~ every 0.3", KEPT, finish = body(0.4, Peak(1150.0, 0.5, 1.4), Peak(2900.0, 0.5, 0.7))) { hz, held, _ -> kept(hz, held, 0.05, 0.08, { 1.0 / it.toDouble().pow(0.7) }, 0.03, vibrato = 0.14) },
    Instrument("trumpet", "The harder, the brighter", "G4 G4 C5 ~ ~ ~ every 0.25", KEPT, finish = body(0.45, Peak(1250.0, 0.9, 1.1), Peak(2500.0, 0.7, 0.4))) { hz, held, _ -> kept(hz, held, 0.045, 0.07, { exp(-(it - 1) / (2.0 + 6.0 * hard)) }, 0.03, vibrato = 0.08, scoop = 0.5) },
    Instrument("saxophone", "Hoarse and warm", "F4 ~ A4 C5 ~ ~ every 0.3", KEPT, finish = body(0.5, Peak(500.0, 0.6, 0.7), Peak(1400.0, 0.6, 0.6))) { hz, held, _ -> kept(hz, held, 0.05, 0.1, { 1.0 / it.toDouble().pow(1.05) }, 0.10, 5.0, 0.2, 0.6) },
    Instrument("organ", "Pipes that never breathe", "Am ~ F ~ every 0.8", listOf("every", "hard", "vibrato")) { hz, held, _ -> kept(hz, held, 0.03, 0.12, { when (it) { 1 -> 1.0; 2 -> 0.7; 3 -> 0.3; 4 -> 0.45; 6 -> 0.15; 8 -> 0.25; 16 -> 0.06; else -> 0.0 } }, 0.02) },
    Instrument("accordion", "Two reeds that do not agree", "Am ~ E4 F4 E4 ~ every 0.3", KEPT, finish = body(0.6, Peak(800.0, 0.8, 0.5), Peak(2200.0, 0.8, 0.4))) { hz, held, _ ->
      val parts = { h: Int -> 1.0 / h.toDouble().pow(0.9) }
      kept(hz * 0.9975, held, 0.06, 0.08, parts, 0.03).also { it.add(kept(hz * 1.0025, held, 0.06, 0.08, parts, 0.0)) }
    },
    Instrument("marimba", "Bars of wood over pipes", "C4 E4 G4 E4 A4 G4 every 0.2", PLUCK, 1.0) { hz, _, last -> bar(hz, last, 0.12, Triple(1.0, 1.0, 1.0), Triple(3.93, 0.22, 0.25), Triple(9.3, 0.07, 0.08)) },
    Instrument("vibraphone", "Bars of metal, with a fan that turns", "Am ~ E5 C5 every 0.5", PLUCK, 4.0, { y -> y.change { v, i -> v * (0.8 + 0.2 * sin(2 * PI * 5 * seconds(i))) } }) { hz, _, last -> bar(hz, last, 0.03, Triple(1.0, 1.0, 1.0), Triple(3.98, 0.18, 0.4), Triple(10.0, 0.05, 0.12)) },
    Instrument("music_box", "A little comb of steel", "E6 C6 G5 C6 E6 ~ every 0.25", PLUCK, 2.2, { it.above(200.0) }) { hz, _, last -> bar(hz, last, 0.05, Triple(1.0, 1.0, 1.0), Triple(2.0, 0.12, 0.6), Triple(6.27, 0.20, 0.25), Triple(17.5, 0.04, 0.08)) },
  )
}

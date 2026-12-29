package net.vernearth.sound

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Someone who sings words. The syllables are written as they sound: `D4:win F4:dou` is "window". The vowel falls on the beat, and the consonants
 * before it take their time from the note before, as people do.
 */
internal object Singer {
  /** [size] is the length of the throat beside a man's, [shine] where the voice starts to lose its high notes, and [air] how much breath it has. */
  class Person(val size: Double, val shine: Double, val air: Double, val shake: Double)
  val PEOPLE = linkedMapOf("man" to Person(1.0, 4200.0, 0.05, 0.16), "deep" to Person(0.93, 3600.0, 0.05, 0.13), "woman" to Person(1.16, 4000.0, 0.08, 0.18), "light" to Person(1.21, 3000.0, 0.16, 0.12))

  private val VOWELS = mapOf(
    "i" to doubleArrayOf(290.0, 2250.0, 2950.0), "ih" to doubleArrayOf(400.0, 1950.0, 2550.0), "e" to doubleArrayOf(530.0, 1820.0, 2480.0), "ae" to doubleArrayOf(660.0, 1700.0, 2410.0),
    "a" to doubleArrayOf(740.0, 1130.0, 2440.0), "aw" to doubleArrayOf(580.0, 860.0, 2410.0), "o" to doubleArrayOf(460.0, 850.0, 2400.0), "u" to doubleArrayOf(320.0, 900.0, 2240.0),
    "uh" to doubleArrayOf(610.0, 1200.0, 2400.0), "er" to doubleArrayOf(480.0, 1330.0, 1700.0)
  )
  /**
   * What the mouth does in a consonant: how long, how much voice, the noise with its place and width, where the notes of the mouth go (0 keeps those
   * of the vowel), if it closes and bursts, and how much breath comes after.
   */
  private class Mouth(val time: Double, val voice: Double, val noise: Double, val hz: Double, val wide: Double, val f1: Double, val f2: Double, val f3: Double, val stop: Boolean = false, val puff: Double = 0.0, val nose: Boolean = false)
  private val CONSONANTS = mapOf(
    "b" to Mouth(0.065, 0.16, 0.10, 900.0, 900.0, 220.0, 850.0, 2200.0, true), "d" to Mouth(0.055, 0.16, 0.16, 3800.0, 1800.0, 220.0, 1700.0, 2650.0, true), "g" to Mouth(0.065, 0.14, 0.16, 2000.0, 900.0, 220.0, 1950.0, 2350.0, true),
    "p" to Mouth(0.075, 0.0, 0.16, 1000.0, 1000.0, 300.0, 850.0, 2200.0, true, 0.03), "t" to Mouth(0.07, 0.0, 0.30, 4500.0, 2200.0, 300.0, 1700.0, 2650.0, true, 0.035), "k" to Mouth(0.075, 0.0, 0.26, 2100.0, 900.0, 300.0, 1950.0, 2350.0, true, 0.04),
    "m" to Mouth(0.075, 0.42, 0.0, 0.0, 0.0, 250.0, 1050.0, 2200.0, nose = true), "n" to Mouth(0.065, 0.42, 0.0, 0.0, 0.0, 250.0, 1500.0, 2500.0, nose = true), "ng" to Mouth(0.08, 0.40, 0.0, 0.0, 0.0, 250.0, 1950.0, 2500.0, nose = true),
    "l" to Mouth(0.065, 0.62, 0.0, 0.0, 0.0, 350.0, 1100.0, 2750.0), "r" to Mouth(0.07, 0.62, 0.0, 0.0, 0.0, 340.0, 1150.0, 1600.0), "w" to Mouth(0.07, 0.55, 0.0, 0.0, 0.0, 300.0, 680.0, 2200.0), "y" to Mouth(0.065, 0.6, 0.0, 0.0, 0.0, 270.0, 2250.0, 3000.0),
    "s" to Mouth(0.10, 0.0, 0.34, 7200.0, 3200.0, 320.0, 1650.0, 2600.0), "z" to Mouth(0.075, 0.3, 0.18, 7000.0, 3200.0, 280.0, 1650.0, 2600.0), "sh" to Mouth(0.10, 0.0, 0.36, 3300.0, 1700.0, 320.0, 1800.0, 2500.0), "j" to Mouth(0.075, 0.12, 0.28, 3200.0, 1600.0, 260.0, 1850.0, 2500.0, true),
    "ch" to Mouth(0.10, 0.0, 0.38, 3400.0, 1700.0, 300.0, 1850.0, 2500.0, true, 0.03), "f" to Mouth(0.085, 0.0, 0.10, 6000.0, 6000.0, 320.0, 1000.0, 2200.0), "v" to Mouth(0.06, 0.38, 0.05, 5000.0, 5000.0, 270.0, 1000.0, 2200.0),
    "th" to Mouth(0.08, 0.0, 0.08, 5500.0, 6000.0, 320.0, 1350.0, 2500.0), "dh" to Mouth(0.045, 0.4, 0.04, 5000.0, 5000.0, 280.0, 1350.0, 2500.0), "h" to Mouth(0.07, 0.05, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, puff = 0.07)
  )

  /** How much the mouth closes: then only the low part of the voice gets out, through the nose or the cheeks. That is what parts one syllable from the next. */
  private val SHUT = mapOf("m" to 0.9, "n" to 0.85, "ng" to 0.85, "b" to 1.0, "d" to 1.0, "g" to 1.0, "j" to 0.9, "l" to 0.45, "v" to 0.6, "z" to 0.6, "dh" to 0.55, "w" to 0.35, "r" to 0.2, "y" to 0.1)

  /** The sounds of a syllable, the longest first, or null when some letter is not known or there is no vowel. */
  private fun sounds(text: String): List<String>? {
    val out = ArrayList<String>()
    var i = 0
    while (i < text.length) {
      val next = (if (i + 2 <= text.length) text.substring(i, i + 2) else "").takeIf { it in VOWELS || it in CONSONANTS } ?: text.substring(i, i + 1).takeIf { it in VOWELS || it in CONSONANTS } ?: return null
      out += next; i += next.length
    }
    val first = out.indexOfFirst { it in VOWELS }; val last = out.indexOfLast { it in VOWELS }
    return out.takeIf { first >= 0 && (first..last).all { k -> out[k] in VOWELS } }
  }
  private fun high(text: String) = note(text.substringBefore(':'))?.takeIf { it in 50.0..1500.0 }
  fun accepts(text: String) = text == "-" || text == "~" || (high(text) != null && (':' !in text || sounds(text.substringAfter(':')) != null))

  /** One note: where its vowel starts and ends, and what is said. Without a syllable, the vowel before it goes on. */
  private class Sung(val from: Double, val to: Double, val hz: Double, val before: List<String>, val vowels: List<String>, val after: List<String>, val same: Boolean)

  fun sing(work: Work): DoubleArray = with(work) {
    val every = seconds("every", 0.4)
    val size = samples(every * words.size + 0.6)
    val out = DoubleArray(size + RATE / 10)
    val phrases = ArrayList<List<Sung>>()
    var now = ArrayList<Sung>()
    var i = 0
    while (i < words.size) {
      val start = i++
      if (words[start] == "-" || words[start] == "~") { if (now.isNotEmpty()) phrases += now; now = ArrayList(); continue }
      while (i < words.size && words[i] == "~") i++
      val text = words[start].substringAfter(':', "")
      val said = if (text.isEmpty()) null else sounds(text)!!
      val vowels = said?.filter { it in VOWELS } ?: now.lastOrNull()?.vowels?.takeLast(1) ?: listOf("a")
      now += Sung(start * every, i * every, high(words[start])!!, said?.takeWhile { it !in VOWELS }.orEmpty(), vowels, said?.takeLastWhile { it !in VOWELS }.orEmpty(), said == null && now.isNotEmpty())
    }
    if (now.isNotEmpty()) phrases += now
    val takes = if (number("double", 0.0) > 0) listOf(1.0, number("double", 0.0) / 100, number("double", 0.0) / 130) else listOf(1.0)
    for (phrase in phrases) for ((k, loud) in takes.withIndex()) {
      val early = 0.45
      val y = phrase(phrase, early, if (k == 0) 0.0 else dice.between(0.04, 0.10) * (if (k == 1) 1 else -1))
      out.add(y, samples(phrase[0].from) - samples(early) + if (k == 0) 0 else samples(dice.between(0.008, 0.03)), loud)
    }
    out
  }

  /** How much of a harmonic is a clean note, from 1 to 0, measured beside people who speak. */
  private fun clean(hz: Double) = 1 / (1 + (hz / 3000.0).pow(2.4))

  /** What the throat does, a thousand times each second. */
  private class Tracks(val size: Int) { val f = Array(3) { DoubleArray(size) }; val voice = DoubleArray(size); val puff = DoubleArray(size); val noise = DoubleArray(size); val hz = DoubleArray(size) { 5000.0 }; val wide = DoubleArray(size) { 3000.0 }; val nose = DoubleArray(size); val shut = DoubleArray(size); val note = DoubleArray(size) }

  private fun Work.phrase(notes: List<Sung>, early: Double, away: Double): DoubleArray {
    val who = PEOPLE[options["voice"] ?: "man"]!!
    val base = notes[0].from - early
    val tracks = Tracks(((notes.last().to - base + 0.4) * 1000).toInt())
    fun put(from: Double, to: Double, change: (Int) -> Unit) { for (n in max(0, ((from - base) * 1000).toInt()) until min(tracks.size, ((to - base) * 1000).toInt())) change(n) }
    fun mouth(n: Int, f: DoubleArray) { for (k in 0..2) tracks.f[k][n] = f[k] }

    val quick = (notes.minOf { it.to - it.from } / 0.32).coerceIn(0.55, 1.0)
    fun time(all: List<String>) = all.sumOf { CONSONANTS[it]!!.let { c -> c.time + c.puff } } * quick
    var closed = base
    for ((k, one) in notes.withIndex()) {
      val next = notes.getOrNull(k + 1)
      val starts = one.from
      val ends = if (next == null) one.to - 0.05 else next.from - if (next.same) 0.0 else time(next.before)
      val shut = max(starts + 0.05, ends - time(one.after))
      // Most of the time goes to the first vowel: "I" is a long "a" that ends in a short "i".
      val shapes = one.vowels.map { v -> VOWELS[v]!!.map { hz -> hz * (1 + 0.025 * dice.normal().coerceIn(-1.5, 1.5)) }.toDoubleArray() }
      // Small words are said weaker than the ones that matter.
      val weight = (if (one.to - one.from < 0.45 && (one.vowels.size == 1 && one.vowels[0] in setOf("uh", "ih", "er"))) 0.72 else 1.0) * dice.between(0.92, 1.06)
      put(starts, shut) { n ->
        val z = ((n / 1000.0 + base - starts) / (shut - starts)).coerceIn(0.0, 1.0)
        val at = if (shapes.size == 1) 0.0 else ((z - 0.55) / 0.4).coerceIn(0.0, 1.0) * (shapes.size - 1)
        val a = shapes[at.toInt()]; val b = shapes[min(shapes.size - 1, at.toInt() + 1)]; val part = at - at.toInt()
        mouth(n, DoubleArray(3) { a[it] + (b[it] - a[it]) * part }); tracks.voice[n] = weight * (1 - 0.18 * z)
      }
      fun say(all: List<String>, from: Double, vowel: DoubleArray) {
        var t = from
        for (name in all) {
          val c = CONSONANTS[name]!!
          val long = c.time * quick; val puff = c.puff * quick
          put(t, t + long + puff) { n -> mouth(n, if (c.f1 == 0.0) vowel else doubleArrayOf(c.f1, c.f2 * 0.8 + vowel[1] * 0.2, c.f3)); tracks.voice[n] = c.voice; tracks.nose[n] = if (c.nose) 1.0 else 0.0; tracks.shut[n] = SHUT[name] ?: 0.0; tracks.hz[n] = if (c.hz > 0) c.hz else 5000.0; tracks.wide[n] = if (c.wide > 0) c.wide else 3000.0 }
          val hiss = if (c.stop) long - (if (name == "ch" || name == "j") 0.055 else 0.014) else 0.0
          put(t + hiss, t + long) { n -> tracks.noise[n] = c.noise }
          put(t + long, t + long + puff) { n -> tracks.puff[n] = 0.5; tracks.voice[n] = 0.0; mouth(n, vowel) }
          if (name == "h") put(t, t + long + puff) { n -> tracks.puff[n] = 0.45; tracks.voice[n] = 0.1; mouth(n, vowel) }
          t += long + puff
        }
      }
      if (!one.same) say(one.before, starts - time(one.before), shapes[0])
      say(one.after, shut, shapes.last())
      closed = max(closed, shut + time(one.after))
    }
    // The mouth is ready before the voice comes.
    for (k in 0..2) { val f = tracks.f[k]; val first = f.indexOfFirst { it > 0 }; for (n in 0 until first) f[n] = f[first]; for (n in first until f.size) if (f[n] == 0.0) f[n] = f[n - 1] }
    // It breathes in before it starts.
    val opens = notes[0].from - time(notes[0].before)
    put(opens - 0.30, opens - 0.06) { n -> val z = (n / 1000.0 + base - opens + 0.30) / 0.24; tracks.puff[n] = 0.11 * sin(PI * z.coerceIn(0.0, 1.0)) }

    val soft = { x: DoubleArray, wide: Int -> x.mean(wide or 1).mean(wide or 1) }
    val f = Array(3) { soft(tracks.f[it], if (it == 0) 33 else 51) }
    val voice = soft(tracks.voice, 11); val puff = soft(tracks.puff, 9); val noise = soft(tracks.noise, 5); val nose = soft(tracks.nose, 13); val shut = soft(tracks.shut, 13)
    // The voice gets to each note in less than a tenth of a second, a bit before the beat, passes it by a hair and settles.
    val slow = drift(tracks.size, 60.0 * 2.2, dice)
    for (n in 0 until tracks.size) { val t = n / 1000.0 + base; val k = notes.indexOfLast { it.from - 0.035 <= t }.coerceAtLeast(0); tracks.note[n] = 12 * ln(notes[k].hz / 440) / ln(2.0) }
    val steps = soft(tracks.note, 42)
    val (much, rate) = options["vibrato"]?.split('x')?.map { it.toDouble() } ?: listOf(who.shake, dice.between(5.1, 5.7))

    val size = tracks.size * RATE / 1000
    fun DoubleArray.on(i: Int): Double = at(i * 1000.0 / RATE)
    val wander = drift(2.2, size); val nervous = drift(38.0, size); val strength = drift(5.0, size); val each = drift(110.0, size); val push = drift(75.0, size)
    var shake = dice.next()
    val pitch = DoubleArray(size)
    for (i in 0 until size) {
      val t = i.toDouble() / RATE + base
      val one = notes[notes.indexOfLast { it.from <= t }.coerceAtLeast(0)]
      val held = t - one.from
      // Only long notes shake, and not from their start.
      val depth = if (one.to - one.from < 0.45) 0.0 else ((held - 0.28) / 0.35).coerceIn(0.0, 1.0)
      shake += rate * (1 + 0.06 * wander[i]) / RATE
      val scoop = -0.9 * exp(-max(0.0, t - opens) / 0.07)
      pitch[i] = 440 * 2.0.pow((steps.on(i) + away + scoop + much * depth * sin(2 * PI * shake) + 0.07 * wander[i] + 0.04 * nervous[i] + 0.07 * each[i]) / 12)
    }

    // The cords: every harmonic, softer as it goes up, with the breath that escapes when they open.
    val air = who.air * (options["breath"]?.let { it.toDouble() / 25 } ?: 1.0)
    val shine = who.shine * 5.0.pow(hard - 0.6)
    val round = 2.3 - 1.9 * hard
    val turn = turns(size) { pitch[it] }
    val cords = DoubleArray(size)
    val top = pitch.min()
    var h = 1
    while (h * top < 11000 && h <= 130) {
      for (i in 0 until size) { val hz = pitch[i] * h; if (hz < 11000) cords[i] += clean(hz) * wave(turn[i] * h) / h * (if (h == 1) round else 1.0) / sqrt(1 + (hz / shine).pow(2)) * min(1.0, (11000 - hz) / 1500) }
      h++
    }
    // Up there the cords do not close the same way twice, so what is heard is more air than note. Only machines keep it clean.
    val usual = pitch.average()
    val loose = hiss(size = size).shape { hz, _ -> val x = max(60.0, hz); usual / x / sqrt(1 + (x / shine).pow(2)) * sqrt(RATE / 4.0 / usual) * sqrt(1 - clean(x).pow(2)) }
    val level = cords.strength()
    val breath = hiss(size = size).above(500.0).steady()
    val source = sound(size) { i ->
      val end = ((closed - base - i.toDouble() / RATE) / 0.09).coerceIn(0.0, 1.0)
      val v = voice.on(i) * end * (1 + 0.07 * strength[i])
      (cords[i] * (1 + 0.08 * push[i]) + loose[i] * (0.45 + 1.25 * max(0.0, wave(turn[i] + 0.05)))) * v + breath[i] * level * (air * 2.4 * v * (0.35 + 1.1 * max(0.0, wave(turn[i] + 0.1))) + puff.on(i))
    }

    // The mouth: five notes of it that move with what is said. A singer opens it more when the note is above the first of them.
    var y = source
    val fixed = doubleArrayOf(0.0, 0.0, 0.0, 3400.0, 4300.0, 5500.0)
    val wide = doubleArrayOf(70.0, 95.0, 140.0, 230.0, 320.0, 500.0)
    for (k in 0..5) {
      var a = 0.0; var b = 0.0; var c1 = 0.0; var c2 = 0.0; var gain = 0.0
      val x = y
      y = DoubleArray(size) { i ->
        if (i and 1 == 0) {
          val hz = min(14000.0, if (k < 3) max(f[k].on(i) * who.size, if (k == 0) pitch[i] * 1.06 else 0.0) else fixed[k] * who.size + 0.10 * (f[1].on(i) - 1400) + 45 * wander[i])
          val r = exp(-PI * (1.2 * wide[k] * (if (k == 0) 1 + 1.4 * nose.on(i) else 1 + 0.8 * nose.on(i)) + 0.02 * hz) / RATE)
          c1 = 2 * r * cos(2 * PI * hz / RATE); c2 = -r * r; gain = 1 - c1 - c2
        }
        val v = gain * x[i] + c1 * a + c2 * b
        b = a; a = v; v
      }
    }
    val behind = y.below(650.0, 2)
    y = y.change { v, i -> val s = shut.on(i) * 0.7; v + (behind[i] - v) * s }
    // Hissing consonants are made by the teeth, so they do not pass through the mouth.
    val white = hiss(size = size)
    var a = 0.0; var b = 0.0
    val spoken = max(1e-9, sound(size) { y[it] * min(1.0, voice.on(it)) }.strength())
    val teeth = sound(size) { i ->
      val hz = tracks.hz.on(i).coerceIn(300.0, 12000.0); val r = exp(-PI * tracks.wide.on(i).coerceAtLeast(300.0) / RATE)
      val v = white[i] * (1 - r) + 2 * r * cos(2 * PI * hz / RATE) * a - r * r * b
      b = a; a = v; v
    }.steady()
    // Vowels have very different strengths by nature. A singer near a microphone evens them out.
    val mean = sqrt(y.change { v, _ -> v * v }.mean(samples(0.12) or 1).max())
    val around = y.change { v, _ -> v * v }.mean(samples(0.12) or 1)
    return sound(size) { i -> y[i] / spoken * (mean / (sqrt(max(0.0, around[i])) + 0.12 * mean)).pow(0.1) * 0.8 + teeth[i] * noise.on(i) * 0.88 }.above(75.0).shape { hz, _ -> 1 + (0.4 + 1.1 * hard) / (1 + (2300 / max(20.0, hz)).pow(4)) / (1 + (hz / 9000).pow(4)) + 3.0 * exp(-(ln(max(20.0, hz) / 4300) / 0.28).pow(2)) }
  }
}

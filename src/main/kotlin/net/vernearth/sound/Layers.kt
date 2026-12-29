package net.vernearth.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.tanh

/** What a layer has in hands while it is made. */
internal class Work(val size: Int, val long: Double, val dice: Dice, val words: List<String>, val options: Map<String, String>, private val book: (String) -> DoubleArray) {
  /** Nothing in nature has twice the same note. */
  val tune = 2.0.pow(dice.normal() * 0.25 / 12)
  val hard = number("hard", 60.0) / 100
  fun number(name: String, other: Double) = options[name]?.toDouble() ?: other
  fun seconds(name: String, other: Double) = options[name]?.let { time(it) } ?: other
  fun range(name: String, low: Double, high: Double) = options[name]?.let { range(it) } ?: (low to high)
  fun along(name: String, other: String, notes: Boolean, size: Int = this.size) = curve(options[name] ?: other, size, notes)
  fun curve(text: String, size: Int, notes: Boolean) = curve(text.split('>').map { note(it)!! }.toDoubleArray(), size, notes)
  fun drift(rate: Double, size: Int = this.size) = drift(size, rate, dice)
  fun hiss(kind: Hiss = Hiss.WHITE, size: Int = this.size) = hiss(size, dice, kind)
  fun sound(name: String) = book(name)
  /** How far from its first note a phrase is at each instant, in semitones, when an instrument slides. */
  var way: DoubleArray? = null

  /** Many small sounds: few are strong and most are weak, as in nature. */
  inline fun scatter(rate: Double, much: (Double) -> Double = { 1.0 }, make: (z: Double) -> DoubleArray): DoubleArray {
    val out = DoubleArray(size)
    var t = 0.0
    while (true) {
      val now = much(min(0.9999, t * RATE / size))
      t += if (now <= 0.02) 0.01 else dice.wait(1 / (rate * now))
      val i = samples(t)
      if (i >= size - 32) return out
      out.add(make(i.toDouble() / size), i, min(1.0, 0.08 * dice.rare(1.3) + 0.05))
    }
  }
  /** A bit of noise or note that ends at once. */
  inline fun bit(length: Int, fade: Double, make: (Int) -> Double) = sound(length) { make(it) * exp(-it / fade) }

  /** Little pushes, [rate] of them each second. */
  inline fun pushes(irregular: Double, rough: Boolean = false, rate: (Int) -> Double): DoubleArray {
    val out = DoubleArray(size)
    var t = 0.0
    while (t < size - 1) {
      val i = t.toInt()
      out[i] += dice.between(0.4, 1.0) * if (rough) min(3.0, 0.4 + dice.rare(2.0)) * (if (dice.next() < 0.5) -1 else 1) else 1.0
      t += max(1.0, RATE / rate(i) * max(0.05, 1 + dice.normal() * irregular))
    }
    return out
  }
  fun bubble(hz: Double, up: Double): DoubleArray {
    val k = samples(min(0.25, 14 / hz)) + 40
    val end = k.toDouble() / RATE
    return bit(k, k / 5.0) { val t = it.toDouble() / RATE; wave(hz * (t + up * t * t / end / 2)) * min(1.0, t / 0.0015) }
  }
  /** Plays each word at its time, for music. */
  inline fun each(count: Int, longer: Double, play: (index: Int, size: Int) -> DoubleArray?): DoubleArray {
    val every = seconds("every", 0.5)
    val out = DoubleArray(samples(every * count) + RATE)
    for (i in 0 until count) out.add(play(i, samples(longer)) ?: continue, samples(i * every))
    return out
  }
  /** The turns of a note that moves. */
  inline fun turns(size: Int = this.size, hz: (Int) -> Double): DoubleArray { var sum = 0.0; return sound(size) { sum += hz(it) / RATE; sum } }
}

/** A word that starts a line, what comes after it, and how it sounds. */
class Layer internal constructor(val name: String, val group: String, val about: String, val example: String, val words: List<Kind>, val least: Int, internal val repeats: Boolean = false, internal val make: Work.() -> DoubleArray) {
  val options: List<Option> get() = Options.all(name).map { Options.of(name, it)!! }
}

internal object Layers {
  val ALL = LinkedHashMap<String, Layer>()
  private var group = ""
  private fun layer(name: String, about: String, example: String, vararg words: Kind, least: Int = words.size, repeats: Boolean = false, make: Work.() -> DoubleArray) {
    ALL[name] = Layer(name, group, about, "$name $example".trim(), words.toList(), least, repeats, make)
  }
  private fun Work.seconds(i: Int) = i.toDouble() / RATE

  init {
    group = "Basic"
    layer("noise", "Hiss: white is sharp, brown is deep", "pink for 0.5 band 200..3000", Kind.HISS, least = 0) { hiss(Hiss.valueOf((words.firstOrNull() ?: "pink").uppercase())) }
    layer("tone", "One note, that can move", "170>60>34 for 1.6 fall 1.5", Kind.CURVE) {
      val f = curve(words[0], size, notes = true).scaled(tune)
      options["shake"]?.split('x')?.let { (much, rate) -> val d = drift(rate.toDouble()); for (i in f.indices) f[i] *= 1 + much.toDouble() / 100 * d[i] }
      val out = DoubleArray(size)
      val kind = options["wave"] ?: "sine"
      for (away in if (kind == "wide") doubleArrayOf(-0.004, 0.0, 0.0047) else doubleArrayOf(0.0)) {
        val start = dice.next()
        val turn = turns { f[it] * (1 + away) }
        for (i in out.indices) { val p = turn[i] + start; if (kind == "sine") out[i] += wave(p) else { var k = 1; while (k < 48 && f[i] * k < 15000) { out[i] += wave(p * k) / k; k++ } } }
      }
      out
    }
    layer("ring", "A body of your own: note:strength:seconds, as many as wanted", "794:1:0.8 378:0.4:3 for 3", Kind.RING, repeats = true) {
      val out = DoubleArray(size)
      for (word in words) { val (f, a, d) = word.split(':').map { it.toDouble() }; Material.ring(out, f, a, d / 6.9, dice.next(), size) }
      out.change { v, i -> v * min(1.0, seconds(i) / 0.0015) }
    }

    group = "Things"
    layer("hit", "Something is hit", "metal 520 for 1 hard 80", Kind.MATERIAL, Kind.NOTE) { Material.of(words[0]).strike(note(words[1])!! * tune, long, dice, size, hard) }
    layer("scrape", "Something rubs", "metal 1350 for 1 speed 0.3>1.3>0.2", Kind.MATERIAL, Kind.NOTE) {
      val f = note(words[1])!! * tune
      val v = along("speed", "0.4>1>0.6", false)
      val push = pushes(0.6, true) { 300 + 1500 * v[it].coerceIn(0.02, 3.0) }.change { p, i -> (p + 0.25 * dice.normal()) * v[i].coerceIn(0.0, 3.0).pow(1.3) }
      val a = push.through(Material.of(words[0]).body(f, 0.16, dice, hard)); val b = push.through(Material.of(words[0]).body(f * 1.31, 0.1, dice, hard))
      val out = sound(size) { val m = it.toDouble() / size; a[it] * (1 - m) + b[it] * m }
      out.add(push.band(low = { 1800.0 }, high = { 2500 + 7000 * v[it].coerceIn(0.0, 1.0) }), by = out.peak() / 6)
      out
    }
    layer("creak", "Holds and lets go, as an old door", "wood 330 for 2 speed 14>48>30>85", Kind.MATERIAL, Kind.NOTE) {
      val f = note(words[1])!! * tune
      val v = along("speed", "18>60>35>95", true); val d = drift(6.0)
      val push = pushes(number("irregular", 0.12)) { max(1.0, v[it] * (1 + 0.15 * d[it])) }
      val a = push.through(Material.of(words[0]).body(f, 0.07, dice, hard)); val b = push.through(Material.of(words[0]).body(f * 2.3, 0.05, dice, hard))
      sound(size) { a[it] + 0.7 * b[it] }
    }
    layer("roll", "Something round rolls", "stone 210 for 3 speed 2>5>1", Kind.MATERIAL, Kind.NOTE) {
      val v = along("speed", "3>5>2", false)
      val turn = turns { v[it] }
      val near = sound(size) { (0.55 + 0.45 * wave(turn[it])).pow(2) }
      val push = pushes(0.7, true) { max(1.0, 20 + 40 * v[it]) }.change { p, i -> p * (0.2 + near[i]) }
      val a = push.through(Material.of(words[0]).body(note(words[1])!! * tune, 0.13, dice, hard))
      val low = hiss(Hiss.BROWN).below(160.0)
      sound(size) { a[it] + 6.4 * low[it] * near[it] }
    }
    layer("break", "Cracks, breaks and spreads its pieces", "glass big for 2", Kind.BREAKS, Kind.SIZE, least = 1) { breaking() }
    layer("debris", "Pieces fall, each one bounces", "stone 300..2200 for 2 rate 30", Kind.MATERIAL, Kind.RANGE) {
      val out = DoubleArray(size)
      val (low, high) = range(words[1])!!
      val last = seconds("last", 0.25)
      repeat((number("rate", 30.0) * long).toInt()) {
        var t = long * dice.beta(1.1, 3.0)
        val f = dice.note(low, high)
        var v = dice.between(0.15, 1.0).pow(1.5) * (1 - t / long)
        var gap = dice.between(0.05, 0.16)
        for (jump in 1..5) {
          val i = samples(t)
          if (i >= size - 200 || v < 0.02) break
          out.add(Material.of(words[0]).strike(f * dice.between(0.97, 1.03), last, dice, min(size - i, samples(max(0.35, last))), hard), i, v)
          t += gap; gap *= 0.62; v *= 0.5
        }
      }
      out
    }
    layer("crunch", "A crust gives way, as snow or gravel", "for 0.3 rate 1500 size 900..5200", least = 0) {
      val (low, high) = range("size", 900.0, 5200.0)
      val press = along("level", "0.2>1>0.5>0.9>0.1", false, 1000)
      scatter(number("rate", 900.0), { max(0.0, press[(it * 1000).toInt()]) }) {
        z -> val f = dice.note(low, high) * (1 - 0.25 * z); val k = samples(dice.between(0.002, 0.011)); val start = dice.next()
        bit(k, k / 5.0) { wave(f * it / RATE + start) + 0.7 * dice.normal() }
      }
    }
    layer("crackle", "Wood that snaps in the fire", "for 5 rate 26", least = 0) {
      scatter(number("rate", 25.0)) { val f = dice.note(500.0, 7000.0); val k = samples(dice.between(0.002, 0.02)); bit(k, k / 6.0) { dice.normal() * 0.8 + wave(f * it / RATE) } }
    }
    layer("whoosh", "Something passes by", "350>3200>500 for 0.4", Kind.CURVE, least = 0) {
      val f = curve(words.firstOrNull() ?: "500>2600>700", size, true)
      val a = hiss(Hiss.PINK).band(512, { f[it] * 0.6 }, { f[it] * 1.7 }); val b = hiss().band(512, { f[it] * 2.2 }, { f[it] * 3.5 })
      sound(size) { val x = it * 2.0 / size - 1; val near = 1 / (1 + (x * 3.2).pow(2)); a[it] * near.pow(1.6) + 0.5 * b[it] * near.pow(3) }
    }

    group = "Body"
    layer("flap", "One beat of a wing", "260 for 0.6", Kind.NOTE, least = 0) {
      val f = words.firstOrNull()?.let { note(it) } ?: 180.0
      val push = sound(size) { val t = it.toDouble() / size; sin(PI * (t / 0.55).coerceIn(0.0, 1.0)).pow(3) + 0.35 * sin(PI * ((t - 0.6) / 0.4).coerceIn(0.0, 1.0)).pow(2) }
      val a = hiss(Hiss.BROWN).band(if (size > 20000) 2048 else 1024, { 35.0 }, { f * (0.7 + 2.2 * push[it]) }).change { v, i -> v * push[i] }.even()
      val c = cloth().change { v, i -> v * push[i] }.even()
      sound(size) { a[it] + 0.35 * c[it] }
    }
    layer("cloth", "A cape or clothes that move", "for 1", least = 0) { cloth() }
    layer("chain", "Rings of a chain", "1900 for 1.8 rate 55", Kind.NOTE, least = 0) {
      val f = words.firstOrNull()?.let { note(it) } ?: 2100.0
      val swing = DoubleArray(9) { dice.between(0.05, 1.0) }
      scatter(number("rate", 45.0), { swing.at(it * 8).pow(2) }) { Material.METAL.strike(f * dice.between(0.7, 1.5), 0.16, dice, samples(0.2), 0.9) }
    }

    group = "Nature"
    layer("wind", "Each gust raises the strength and the note together", "for 6 rate 60", least = 0) {
      val a = drift(0.55); val b = drift(2.2)
      val gust = sound(size) { 0.5 + 0.5 * tanh(a[it] * 1.1 + 0.35 * b[it]) }
      val out = hiss(Hiss.PINK).band(low = { 70.0 }, high = { 180 + 1500 * gust[it].pow(1.6) }).change { v, i -> v * (0.38 + gust[i].pow(1.7)) }
      for ((f, narrow) in listOf(330.0 to 5.0, 610.0 to 6.0)) {
        val d = drift(1.5); val m = drift(0.8)
        val c = sound(size) { f * (1 + 0.55 * (gust[it] - 0.4) + 0.03 * d[it]) }
        val wide = c.average() / narrow
        val x = hiss().shape(2048) { hz, at -> exp(-((hz - c[at]) / wide).pow(2)) }
        out.add(x.change { v, i -> v * gust[i].pow(2.4) * (0.6 + 0.5 * m[i]).coerceIn(0.0, 2.0) }, by = number("rate", 60.0) / 100 * 0.45)
      }
      out
    }
    layer("flame", "The breath of a fire", "for 5", least = 0) {
      val a = drift(9.0); val b = drift(2.5)
      val puff = sound(size) { (1 + 0.55 * a[it] + 0.4 * b[it]).coerceIn(0.1, 3.0) }
      val low = hiss(Hiss.BROWN).below(380.0).above(70.0).change { v, i -> v * puff[i] }.steady()
      val high = hiss().above(2500.0)
      sound(size) { low[it] + 0.22 * high[it] * (puff[it] - 0.4).coerceIn(0.0, 2.0) }
    }
    layer("bubbles", "Air that goes up in water", "for 1.4 rate 45 size 220..900", least = 0) {
      val (low, high) = range("size", 300.0, 1400.0)
      scatter(number("rate", 30.0)) { bubble(dice.note(low, high), dice.between(0.2, 1.1)) }
    }
    layer("drip", "One drop in water", "820 for 0.4", Kind.NOTE, least = 0) {
      val f = words.firstOrNull()?.let { note(it) } ?: 900.0
      val out = DoubleArray(size)
      out.add(Material.ICE.body(f * 3.1, 0.02, dice, 0.8), by = 0.35)
      out.add(bubble(f * tune, 1.2), samples(0.018), 1.4); out.add(bubble(f * 1.45 * tune, 0.8), samples(0.075), 0.35)
      out
    }
    layer("rain", "Rain on metal, leaves, tile or water", "leaves for 6 rate 230", Kind.SURFACE) {
      val (low, high, much) = Things.SURFACE[words[0]]!!
      val drops = scatter(number("rate", 260.0)) {
        when (words[0]) {
          "metal" -> Material.METAL.strike(exp(dice.between(6.0, 7.6)), 0.14, dice, samples(0.16), 0.8).scaled(0.5)
          "tile" -> Material.STONE.strike(exp(dice.between(6.8, 8.0)), 0.03, dice, samples(0.05), 0.8)
          "leaves" -> { val k = samples(dice.between(0.004, 0.014)); bit(k, k / 5.0) { dice.normal() * 2 }.below(2600.0) }
          else -> bubble(exp(dice.between(6.4, 8.0)), 0.8)
        }
      }.steady()
      val far = hiss().band(low, high).steady(); val d = drift(0.8)
      sound(size) { drops[it] * 0.1 + far[it] * much * (1 + 0.2 * d[it]) }
    }
    layer("river", "Water that runs", "for 6", least = 0) {
      val a = scatter(170.0) { bubble(exp(dice.between(5.3, 7.4)), dice.between(-0.3, 0.9)) }.steady()
      val d = drift(1.5)
      val b = hiss(Hiss.PINK).band(low = { 220.0 }, high = { 900 + 500 * (1 + 0.5 * d[it]).coerceIn(0.0, 3.0) }).steady()
      sound(size) { a[it] * 0.1 + b[it] * 0.055 }
    }
    layer("splash", "Something falls in water", "for 1.3", least = 0) {
      val a = hiss().band(low = { 300 + 900.0 * it / size }, high = { 7000 - 3500.0 * it / size }).change { v, i -> val t = seconds(i); v * (exp(-t * 7) + 0.5 * exp(-((t - 0.22) / 0.12).pow(2))) }.even()
      val turn = turns { 130 * exp(-seconds(it) * 6) + 45 }
      val b = scatter(70.0, { exp(-it * 3) }) { bubble(exp(dice.between(5.6, 7.5)), 0.9) }
      sound(size) { a[it] + 0.8 * wave(turn[it]) * exp(-seconds(it) * 12) + 1.6 * b[it] }
    }

    group = "Voices"
    layer("throat", "Lungs, vocal cords and a mouth", "for 2 pitch 58>118>50 mouth m>a>u size 1.8 rough 85", least = 0) { with(Voice) { throat() } }
    layer("creature", "A ready voice, with a mood", "wolf mood hurt", Kind.CREATURE) { DoubleArray(size) }
    layer("sing", "Someone who sings syllables, written as they sound", "D4:win F4:dou E4:lait ~ every 0.4 voice woman", Kind.SUNG, repeats = true) { with(Instruments) { Singer.sing(this@layer).breathing(0.5) } }
    layer("insect", "A wing that sings", "4300 for 6 speed 5", Kind.NOTE, least = 0) {
      val f = words.firstOrNull()?.let { note(it) } ?: 4300.0
      val a = drift(8.0); val b = drift(3.0)
      val turn = turns { 62 * (1 + 0.05 * a[it]) }
      val speed = number("speed", 5.0)
      sound(size) {
        val t = seconds(it)
        val call = (wave(speed * t) * 3 + 1).coerceIn(0.0, 1.0) * (1 + 0.3 * b[it]).coerceIn(0.0, 2.0)
        (wave(f * t + 0.8 / (2 * PI) * wave(62 * t)) + 0.3 * wave(f * 1.98 * t) + 0.12 * dice.normal()) * max(0.0, wave(turn[it])).pow(2) * call
      }
    }
    layer("bird", "A bird with its own little song", "3200 for 5", Kind.NOTE, least = 0) {
      val f = words.firstOrNull()?.let { note(it) } ?: 3200.0
      val song = List(3) { DoubleArray(4) { i -> if (i == 0) dice.between(0.05, 0.16) else dice.between(0.75, 1.4) } }
      val out = DoubleArray(size)
      var t = 0.02
      while (t < size.toDouble() / RATE - 0.25) {
        for (part in song.take(1 + dice.int(3))) {
          val k = samples(part[0]); val i = samples(t)
          if (i + k >= size) break
          val line = curve(DoubleArray(3) { f * part[it + 1] * dice.between(0.97, 1.03) }, k, true)
          val turn = turns(k) { line[it] * (1 + 0.012 * wave(38.0 * it / RATE)) }
          out.add(sound(k) { (wave(turn[it]) + 0.18 * wave(2 * turn[it])) * sin(PI * it / k).pow(0.7) }, i, dice.between(0.6, 1.0))
          t += part[0] + dice.between(0.02, 0.06)
        }
        t += dice.between(0.12, 0.5)
      }
      out
    }

    group = "Magic"
    layer("arc", "Electricity between two points", "for 1.8", least = 0) {
      val a = drift(14.0); val b = drift(40.0); val c = drift(30.0)
      val on = sound(size) { if (a[it] + 0.5 * b[it] > -0.2) 1.0 else 0.0 }.mean(90)
      val x = sound(size) { val saw = 2 * ((seconds(it) * 100 * (1 + 0.004 * c[it])).let { p -> p - kotlin.math.floor(p) }) - 1; sign(saw) * abs(saw).pow(6) + 0.35 * dice.normal() * abs(saw).pow(3) }
      val high = x.above(700.0)
      val sparks = scatter(90.0) { bit(50, 8.0) { dice.normal() } }
      sound(size) { (high[it] * 1.3 + 0.25 * x[it]) * on[it] + 0.7 * sparks[it] }
    }
    layer("lightning", "The crack of a bolt and its thunder", "for 4.5", least = 0) {
      val out = scatter(700.0, { exp(-it * size / RATE * 9) }) { bit(120, 25.0) { dice.normal() } }.scaled(1.2)
      out.add(bit(samples(0.03), 300.0) { dice.normal() * 2.2 })
      val d = drift(5.0)
      val rumble = hiss(Hiss.BROWN).band(low = { 28.0 }, high = { val t = seconds(it); if (t < 0.1) 4000 - 33000 * t else 700 - 570 * min(1.0, (t - 0.1) / max(0.1, long - 0.1)) })
        .change { v, i -> val t = seconds(i); v * (1 + 0.9 * d[i]).coerceIn(0.1, 3.0) * exp(-t * 1.5) * min(1.0, t / 0.02) }.even()
      out.add(rumble, by = 1.3)
      out
    }
    layer("charge", "Energy that gathers", "90..900 for 1.9", Kind.RANGE, least = 0) {
      val (low, high) = words.firstOrNull()?.let { range(it) } ?: (90.0 to 900.0)
      val f = sound(size) { low * (high / low).pow((it.toDouble() / size).pow(1.4)) }
      val out = DoubleArray(size)
      for (d in doubleArrayOf(1.0, 1.006, 1.5, 2.01)) { val turn = turns { f[it] * d }; for (i in out.indices) { var k = 1; while (k < 14 && f[i] * d * k < 14000) { out[i] += wave(turn[i] * k) / k; k++ } } }
      val y = out.band(low = { 60.0 }, high = { 300 + 7000 * (it.toDouble() / size).pow(2) }).even()
      val beat = turns { 5 + 26 * (it.toDouble() / size).pow(2) }
      val sparks = scatter(120.0, { it }) { bit(40, 7.0) { dice.normal() } }
      sound(size) { val z = it.toDouble() / size; y[it] * (0.15 + 0.85 * z.pow(1.5)) * (1 - 0.45 * (0.5 + 0.5 * wave(beat[it]))) + 0.25 * z * z * sparks[it] }
    }

    group = "Music"
    layer("notes", "Notes one after the other", "C6 E6 G6 every 0.1 with bell for 1", Kind.REST, repeats = true) {
      val every = seconds("every", 0.25)
      val body = Material.of(options["with"] ?: "bell")
      val out = DoubleArray(size + samples(every * words.size) + 800)
      for ((i, word) in words.withIndex()) if (word != "-")
        out.add(body.strike(note(word)!!, long, dice, size, hard), samples(max(0.0, i * every + dice.normal() * min(0.004, every * 0.1))), dice.between(0.85, 1.05) * (1 + 0.1 * i / words.size))
      out
    }
    layer("pad", "Chords that stay behind", "Am F C G every 2", Kind.CHORD, repeats = true) {
      val every = seconds("every", 0.5)
      each(words.size, every + 0.5) { i, k ->
        if (words[i] == "-") return@each null
        val x = DoubleArray(k)
        for (f in chord(words[i], 3)!! + chord(words[i], 2)!![0]) for (away in doubleArrayOf(-0.003, 0.0026)) {
          val start = dice.next()
          for (n in 0 until k) { val p = f * (1 + away) * n / RATE + start; for (h in 1..11) x[n] += wave(p * h) * PAD[h] }
        }
        x.band(low = { 60.0 }, high = { 700 + 900 * hard * sin(PI * min(1.0, it / (every * RATE))) }).change { v, n -> v * min(1.0, n / (0.35 * RATE)) * min(1.0, (k - n) / (0.5 * RATE)) }
      }
    }
    layer("bass", "The low notes of chords", "Am Am - G every 0.4", Kind.CHORD, repeats = true) {
      each(words.size, seconds("every", 0.5) * 1.1) { i, k ->
        val f = chord(words[i], 1)?.get(0) ?: return@each null
        sound(k) { n -> var sum = 0.0; for (h in 1..15) sum += wave(f * h * n / RATE) / h; sum }.band(512, { 30.0 }, { 200 + 1100 * exp(-seconds(it) * 9) })
          .change { v, n -> v * exp(-seconds(n) * 3) * min(1.0, seconds(n) / 0.006) * min(1.0, seconds(k - n) / 0.03) }
      }
    }
    layer("brass", "Horns", "D4 F4 A4 - every 0.5", Kind.REST, repeats = true) {
      each(words.size, seconds("every", 0.5) * 1.02) { i, k ->
        if (words[i] == "-") return@each null
        val f = note(words[i])!!
        val x = DoubleArray(k)
        for (away in doubleArrayOf(1.0, 1.004)) { val turn = turns(k) { val t = seconds(it); f * away * (1 - 0.02 * exp(-t * 40)) * (1 + 0.004 * wave(5.2 * t) * min(1.0, t * 2)) }; for (n in 0 until k) for (h in 1..19) x[n] += wave(turn[n] * h) * BRASS[h] }
        x.band(512, { 90.0 }, { val t = seconds(it); 500 + 2600 * min(1.0, t / 0.09) * exp(-t * 1.2) }).change { v, n -> v * min(1.0, seconds(n) / 0.03) * min(1.0, seconds(k - n) / 0.05) }
      }
    }
    layer("drum", "A rhythm: X is strong, x is weak and . is nothing", "kick X..xX.x. every 0.2", Kind.DRUM, Kind.PATTERN) {
      each(words[1].length, Drums.long(words[0])) { i, k ->
        val beat = words[1][i]
        if (beat == '.') return@each null
        val x = when (words[0]) {
          "kick" -> { val turn = turns(k) { 46 + 120 * exp(-seconds(it) * 38) }; sound(k) { val t = seconds(it); wave(turn[it]) * exp(-t * 9) + 0.3 * dice.normal() * exp(-t * 400) } }
          "snare" -> hiss(size = k).above(900.0).change { v, n -> val t = seconds(n); v * exp(-t * 17) * 0.6 + wave(185 * t) * exp(-t * 24) }
          in Drums.MORE -> Drums.hit(this, words[0], k)
          "hat" -> hiss(size = k).above(7000.0).change { v, n -> v * exp(-seconds(n) * 60) }
          else -> { val turn = turns(k) { 78 + 60 * exp(-seconds(it) * 20) }; hiss(size = k).below(900.0).change { v, n -> val t = seconds(n); wave(turn[n]) * exp(-t * 7) + 0.2 * v * exp(-t * 50) } }
        }
        x.scaled((if (beat == 'X') 1.0 else 0.55) * dice.between(0.9, 1.05))
      }
    }

    group = "Instruments"
    for (one in Instruments.ALL) layer(one.name, one.about, one.example, Kind.PART, repeats = true) { Instruments.play(this, one) }

    group = "Other sounds"
    layer("use", "Another sound inside this one", "snow_step at 0.2 pitch 0.5", Kind.SOUND) {
      val all = sound(words[0]).faster(number("pitch", 1.0)).let { it.copyOfRange(min(samples(seconds("skip", 0.0)), it.size - 1), it.size) }
      if ("for" in options) all.repeated(size) else all
    }
    layer("grains", "Another sound in little pieces, thrown everywhere", "snow_step for 5 rate 240 size 0.09 pitch 0.2..1", Kind.SOUND) {
      val from = sound(words[0])
      val (low, high) = range("pitch", 0.7, 1.4)
      val piece = max(8, samples(seconds("size", 0.07)))
      val loud = from.envelope()
      val good = loud.max() * 0.25
      val places = loud.indices.filter { loud[it] > good }
      val out = DoubleArray(size)
      var at = 0.0
      while (at < size) {
        val start = max(0, places[dice.int(places.size)] - piece / 2)
        val part = from.copyOfRange(start, min(from.size, start + piece)).faster(dice.note(low, high))
        out.add(part.change { v, i -> v * (0.5 - 0.5 * kotlin.math.cos(2 * PI * i / part.size)) }, at.toInt(), dice.between(0.3, 1.0))
        at += dice.wait(1 / number("rate", 60.0)) * RATE
      }
      out
    }
    layer("morph", "One sound becomes another, little by little", "wind scream for 4", Kind.SOUND, Kind.SOUND) { morph() }
    layer("join", "One after the other, and *3 repeats: start, middle and end of a spell", "start hold*3 end", Kind.MANY_SOUNDS, repeats = true) {
      val cross = samples(0.12)
      var out = DoubleArray(0)
      for (word in words) repeat(word.substringAfter('*', "1").toInt()) {
        if (out.size > SoundBook.LONGEST) return@layer out
        val x = sound(word.substringBefore('*')).let { it.scaled(1 / it.loudness()) }
        val c = min(cross, min(out.size, x.size))
        val from = out.size - c
        val next = out.copyOf(from + x.size)
        for (i in 0 until c) { val m = PI / 2 * i / cross; next[from + i] = out[from + i] * kotlin.math.cos(m) + x[i] * sin(m) }
        for (i in c until x.size) next[from + i] = x[i]
        out = next
      }
      out
    }
  }

  private val PAD = DoubleArray(12) { if (it == 0) 0.0 else it.toDouble().pow(-1.25) }
  private val BRASS = DoubleArray(20) { if (it == 0) 0.0 else it.toDouble().pow(-0.8) }

  private fun Work.cloth(): DoubleArray {
    val a = drift(9.0); val b = drift(45.0)
    val move = sound(size) { max(0.0, a[it] + 0.3).coerceAtMost(3.0).pow(1.5) * (1 + 0.6 * b[it]).coerceIn(0.0, 3.0) }
    val x = hiss(Hiss.PINK).band(512, { 350.0 }, { 900 + 2600 * (move[it] / 2).coerceIn(0.0, 1.0) })
    val threads = scatter(300.0) { sound(60) { dice.normal() * (0.5 - 0.5 * kotlin.math.cos(2 * PI * it / 60)) } }
    return sound(size) { x[it] * move[it] + 0.02 * threads[it] }
  }

  private fun Work.breaking(): DoubleArray {
    val body = Material.of(words[0])
    val big = Things.SIZE[words.getOrNull(1)] ?: 1.0
    val f = Things.BREAK[words[0]]!! / big.pow(0.6)
    val out = DoubleArray(size)
    fun put(at: Double, sound: DoubleArray, by: Double) = out.add(sound, samples(at), by)
    repeat(4) { put(dice.between(0.0, 0.11), body.body(f * dice.between(1.5, 3.0), 0.05, dice, 1.0), 0.35) }
    for (at in doubleArrayOf(0.12, 0.128, 0.141)) put(at, body.body(f * dice.between(0.8, 1.3), 0.28, dice, 1.0), 0.9)
    val k = samples(0.25)
    put(0.12, hiss(size = k).above(if (words[0] == "glass" || words[0] == "ice") 900.0 else 150.0).change { v, i -> v * exp(-seconds(i) * if (words[0] == "stone") 15 else 26) }, 0.9)
    val turn = turns(k) { 60 + 110 * exp(-seconds(it) * 30) }
    put(0.12, sound(k) { wave(turn[it]) * exp(-seconds(it) * 14) }, 0.35 * big)
    if (words[0] == "wood") put(0.0, ALL["creak"]!!.make(Work(samples(0.16), 0.16, dice, listOf("wood", (f * 2).toString()), mapOf("speed" to "120>400", "hard" to "90"), ::sound)), 0.5)
    val last = when (words[0]) { "glass" -> 0.2; "ice" -> 0.1; "metal" -> 0.35; else -> 0.06 }
    repeat((38 * big).toInt()) {
      var t = 0.16 + min(long * 0.75, dice.gamma(1.6) * 0.17 * big)
      val note = f * exp(dice.between(0.2, 1.6))
      var v = dice.between(0.1, 1.0).pow(2) * 0.75
      var gap = dice.between(0.04, 0.13) * big.pow(0.4)
      for (jump in 1..4) {
        if (t > long - 0.05) break
        put(t, body.body(note * dice.between(0.97, 1.03), last, dice, 0.95), v)
        t += gap; gap *= 0.6; v *= 0.5
      }
    }
    return out
  }

  private fun Work.morph(): DoubleArray {
    val (a, b) = words.map { name -> sound(name).copyOf(size).let { Frames.of(it.scaled(1 / it.loudness()), 2048) } }
    val change = doubleArrayOf(0.0, 0.08, 0.5, 0.92, 1.0)
    for (j in 0 until a.count) {
      val m = change.at(j * 4.0 / max(1, a.count - 1))
      for (k in 0 until 1025) {
        val sa = a.strength(j, k); val sb = b.strength(j, k)
        val strong = (sa + 1e-5).pow(1 - m) * (sb + 1e-5).pow(m)
        val r = (1 - m) * a.re[j][k] / (sa + 1e-9) + m * b.re[j][k] / (sb + 1e-9)
        val i = (1 - m) * a.im[j][k] / (sa + 1e-9) + m * b.im[j][k] / (sb + 1e-9)
        val by = strong / (kotlin.math.sqrt(r * r + i * i) + 1e-9)
        a.re[j][k] = r * by; a.im[j][k] = i * by
      }
    }
    return a.sound(size)
  }
}

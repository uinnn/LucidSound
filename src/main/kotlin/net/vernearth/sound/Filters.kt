package net.vernearth.sound

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/** Changes a sound that is ready. The amount goes from 0 to 100 in the text, so an editor can draw all of them as a bar. */
class Filter internal constructor(val name: String, val group: String, val about: String, internal val loud: Boolean, private val work: (DoubleArray, Double, Dice) -> DoubleArray) {
  /** The loudness stays the same, except in the ones that are there to change it. */
  internal fun change(sound: DoubleArray, amount: Double, dice: Dice): DoubleArray {
    val out = work(sound, amount, dice)
    return if (loud) out else out.scaled(sound.strength() / (out.strength() + 1e-9))
  }
}

/** A word of feeling: some filters together. */
class Feeling internal constructor(val name: String, val about: String, internal val filters: List<Pair<String, Double>>)

internal object Filters {
  val ALL = LinkedHashMap<String, Filter>()
  private var group = ""
  private fun filter(name: String, about: String, loud: Boolean = false, work: (y: DoubleArray, a: Double, dice: Dice) -> DoubleArray) { ALL[name] = Filter(name, group, about, loud, work) }
  private fun t(i: Int) = i.toDouble() / RATE
  /** How far it is, from 0 to 1. */
  private fun DoubleArray.z(i: Int) = i.toDouble() / size
  private fun DoubleArray.comb(hz: Double, keep: Double): DoubleArray { val d = (RATE / hz).toInt(); val out = copyOf(); for (i in d until size) out[i] += keep * out[i - d]; return out }

  init {
    group = "Volume"
    filter("louder", "Louder", true) { y, a, _ -> y.scaled(1 + 3 * a).limited() }
    filter("quieter", "Quieter", true) { y, a, _ -> y.scaled(1 - 0.85 * a) }
    filter("fade_in", "Starts little by little") { y, a, _ -> val e = max(0.05, a); y.change { v, i -> v * min(1.0, y.z(i) / e).pow(1.5) } }
    filter("fade_out", "Ends little by little") { y, a, _ -> val e = max(0.05, a); y.change { v, i -> v * min(1.0, (1 - y.z(i)) / e).pow(1.5) } }
    filter("pulse", "The volume goes up and down") { y, a, _ -> y.change { v, i -> v * (1 - a * (0.5 + 0.5 * wave((3 + 9 * a) * t(i)))) } }
    filter("punch", "The start of each hit is stronger") { y, a, _ ->
      val now = y.envelope(); val around = y.change { v, _ -> v * v }.mean(samples(0.12)); val peak = y.peak()
      y.change { v, i -> v * (0.35 + 7 * a * (now[i] / (sqrt(max(0.0, around[i])) + 1e-4) - 0.9).coerceIn(0.0, 2.0)) }.limited(max(peak * 1.3, 1e-9))
    }
    filter("squash", "Weak and strong parts get closer") { y, a, _ -> val e = y.envelope(); val peak = max(y.peak(), 1e-9); y.change { v, i -> v / (e[i] / peak + 0.03).pow(1.1 * a) } }

    group = "Note"
    filter("deeper", "Lower, with the same time") { y, a, _ -> y.tuned(-12 * a) }
    filter("higher", "Higher, with the same time") { y, a, _ -> y.tuned(12 * a) }
    filter("faster", "Faster, with the same note") { y, a, _ -> y.stretched(1 / (1 + a)) }
    filter("slower", "Slower, with the same note") { y, a, _ -> y.stretched(1 + 1.2 * a) }
    filter("vibrato", "The note swings") { y, a, _ -> y.bent { 2.2 * a * wave(5.5 * t(it)) } }
    filter("out_of_tune", "The note gets lost") { y, a, dice -> val d = drift(y.size, 1.6, dice); y.bent { 3 * a * d[it] } }
    filter("falling", "The note falls") { y, a, _ -> y.bent { -14 * a * y.z(it).pow(1.3) } }
    filter("rising", "The note rises") { y, a, _ -> y.bent { 12 * a * y.z(it) } }

    group = "Balance"
    filter("bass", "More weight") { y, a, _ -> val low = y.change { v, i -> if (wave(70 * t(i)) < 0) -abs(v) else abs(v) }.below(130.0); y.balanced(20 * a, 0.0, -8 * a).change { v, i -> v + a * 0.9 * low[i] } }
    filter("bright", "More shine") { y, a, _ -> val peak = max(y.peak(), 1e-9); val air = y.change { v, _ -> tanh(v / peak * 9) }.above(3500.0); y.balanced(-9 * a, 0.0, 20 * a).change { v, i -> v + a * 0.5 * peak * air[i] } }
    filter("muffled", "As under a blanket") { y, a, _ -> y.below(6000 * 0.05.pow(a), 3) }
    filter("thin", "Without body") { y, a, _ -> y.above(200 + 1500 * a, 3) }
    filter("warm", "Round and soft") { y, a, _ -> val peak = max(y.peak(), 1e-9); y.balanced(10 * a, 5 * a, -16 * a).change { v, _ -> tanh(v / peak * (1 + 3 * a)) } }
    filter("radio", "An old radio") { y, a, dice -> val peak = max(y.peak(), 1e-9); y.above(450.0, 3).below(3000.0, 4).change { v, _ -> tanh(v / peak * (2 + 5 * a)) + 0.012 * dice.normal() * (1 + a) } }
    filter("phone", "A phone") { y, _, _ -> val peak = max(y.peak(), 1e-9); y.above(320.0, 5).below(2600.0, 6).change { v, _ -> Math.rint(tanh(v / peak * 2) * 24) / 24 } }
    filter("megaphone", "A megaphone") { y, a, _ -> val peak = max(y.peak(), 1e-9); y.above(600.0, 3).below(3800.0, 3).change { v, _ -> (v / peak * (3 + 7 * a)).coerceIn(-1.0, 1.0) }.comb(780.0, 0.45) }

    group = "Space"
    filter("echo", "Comes back some times") { y, a, _ ->
      val d = samples(0.27); val out = DoubleArray(y.size + d * 6); var x = y
      for (k in 0..5) { out.add(x, d * k, (0.25 + 0.5 * a).pow(k)); x = x.below(3500.0) }
      out
    }
    for ((name, place) in listOf("cave" to Place.CAVE, "hall" to Place.HALL, "forest" to Place.FOREST, "small" to Place.SMALL)) filter(name, "Heard in ${place.about}") { y, a, dice -> place.hear(y, dice, 0.4 + 2 * a) }
    filter("underwater", "Heard under water") { y, _, dice -> Place.UNDERWATER.hear(y.bent { 0.5 * wave(1.3 * t(it)) }, dice) }
    filter("wall", "Heard behind a wall") { y, a, _ -> y.below(900 - 650 * a, 4) }
    filter("far", "Far away") { y, a, dice -> Place.FOREST.hear(y.balanced(-5 * a, 0.0, -10 * a).below(5000 * 0.12.pow(a)), dice, 1 + 5 * a) }
    filter("near", "Close to the ear") { y, a, _ -> y.balanced(13 * a, 0.0, 15 * a) }

    group = "Dirt"
    filter("rough", "Hoarse") { y, a, dice -> val d = drift(y.size, 14.0, dice); var p = 0.0; y.change { v, i -> p += (38 + 14 * d[i]) / RATE; v * (1 - a * 0.9 * (0.5 + 0.5 * wave(p))) } }
    filter("burst", "Too much for the speaker") { y, a, _ -> val peak = max(y.peak(), 1e-9); y.change { v, _ -> tanh(v / peak * (2 + 30 * a * a) + 0.1) - tanh(0.1) } }
    filter("tape", "An old tape") { y, a, dice ->
      val d = drift(y.size, 9.0, dice); val peak = max(y.peak(), 1e-9)
      y.bent { 0.9 * a * wave(0.9 * t(it)) + 0.35 * a * d[it] }.below(9000 - 5500 * a).change { v, _ -> tanh(v / peak * 1.8) + 0.01 * a * dice.normal() }
    }
    filter("retro", "An old game") { y, a, _ -> val k = (4 + 12 * a).toInt(); val peak = max(y.peak(), 1e-9); val q = 16 - 11 * a; y.change { _, i -> Math.rint(y[i - i % k] / peak * q) / q } }
    filter("glitch", "Fails, repeats and turns back") { y, a, dice ->
      val k = samples(0.06); val out = y.copyOf()
      for (i in 0 until y.size - 2 * k step k) if (dice.next() < 0.2 + 0.5 * a) when (dice.int(3)) {
        0 -> out.fill(0.0, i, i + k)
        1 -> for (j in 0 until k) out[i + j] = y[i + j % (k / 6)]
        else -> for (j in 0 until k) out[i + j] = y[i + k - 1 - j]
      }
      out
    }
    filter("dusty", "An old record") { y, a, dice ->
      val peak = y.peak(); val out = y.above(180.0).below(6500.0).change { v, _ -> v + peak * 0.012 * dice.normal() }
      var at = dice.wait(1 / 18.0)
      while (samples(at) < y.size - 32) { val loud = min(1.0, 0.08 * dice.rare(1.3) + 0.05) * 0.35 * a * peak; for (j in 0 until 25) out[samples(at) + j] += loud * dice.normal() * sin(PI * j / 24).pow(2); at += dice.wait(1 / 18.0) }
      out
    }

    group = "Transform"
    filter("reverse", "Backwards") { y, _, _ -> y.reversedArray() }
    filter("robot", "All in one note, as a robot") { y, a, _ ->
      val n = (RATE / (60 + 90 * a)).toInt(); val fourier = Fourier.atLeast(n * 2); val m = fourier.size
      val out = DoubleArray(y.size)
      for (start in 0 until y.size step n) {
        val re = DoubleArray(m) { if (it < n * 2 && start + it < y.size) y[start + it] * sin(PI * it / (n * 2)).pow(2) else 0.0 }; val im = DoubleArray(m)
        fourier.run(re, im)
        for (k in 0 until m) { re[k] = sqrt(re[k] * re[k] + im[k] * im[k]); im[k] = 0.0 }
        fourier.run(re, im, back = true)
        for (j in 0 until n * 2) if (start + j < y.size) out[start + j] += re[(j - n + m) % m] * sin(PI * j / (n * 2)).pow(2)
      }
      out
    }
    filter("giant", "Much bigger") { y, a, _ -> y.faster(1 / (1 + 1.1 * a)).balanced(7 * a, 0.0, 0.0) }
    filter("baby", "Its little child") { y, a, _ -> y.faster(1 + 1.2 * a).stretched(1 + 0.7 * a) }
    filter("choir", "Many together") { y, a, dice ->
      val out = DoubleArray(y.size + RATE / 4)
      repeat(4 + (8 * a).toInt()) { out.add(y.faster(2.0.pow(dice.normal() * (0.35 + a) / 12)), samples(dice.between(0.0, 0.05 + 0.1 * a))) }
      out
    }
    filter("frozen", "Stops in its strongest instant") { y, a, dice ->
      val n = 8192; val half = n / 2
      val strong = y.change { v, _ -> v * v }.mean(n)
      val from = (strong.indices.maxBy { strong[it] } - half).coerceIn(0, max(0, y.size - n))
      val window = Fourier.window(n); val fourier = Fourier.of(n)
      val re = DoubleArray(n) { y.getOrElse(from + it) { 0.0 } * window[it] }; val im = DoubleArray(n)
      fourier.run(re, im)
      val notes = DoubleArray(half + 1) { sqrt(re[it] * re[it] + im[it] * im[it]) }
      val long = samples(1.5 + 2 * a); val still = DoubleArray(long + n)
      for (start in 0 until long step n / 4) {
        val r = DoubleArray(n); val i = DoubleArray(n)
        for (k in 0..half) { val p = dice.next(); r[k] = notes[k] * wave(p + 0.25); i[k] = notes[k] * wave(p) }
        mirror(r, i); fourier.run(r, i, back = true)
        for (j in 0 until n) still[start + j] += r[j] * window[j]
      }
      val out = DoubleArray(from + long - half + n / 2)
      out.add(still.copyOfRange(half, long + half), from)
      out.add(y.copyOf(min(y.size, from + 2000)), 0, still.peak() / max(y.peak(), 1e-9))
      out.change { v, i -> v * min(1.0, t(out.size - i)) }
    }
    filter("whisper", "Only the air") { y, _, dice ->
      val frames = Frames.of(y, 1024); val strong = DoubleArray(513)
      for (j in 0 until frames.count) {
        for (k in 0..512) strong[k] = frames.strength(j, k)
        for (k in 0..512) { var sum = 0.0; var all = 0.0; for (d in -12..12) { val g = SOFT[abs(d)]; sum += g * strong[min(512, abs(k + d))]; all += g }; val p = dice.next(); frames.re[j][k] = sum / all * wave(p + 0.25); frames.im[j][k] = sum / all * wave(p) }
      }
      frames.sound(y.size).balanced(-10.0, 0.0, 9.0)
    }
    filter("alien", "From another world") { y, a, _ -> var p = 0.0; y.change { v, i -> p += (90 + 420 * a) * (1 + 0.25 * wave(2.2 * t(i))) / RATE; v * wave(p) } }
    filter("metallic", "Inside a pipe") { y, a, _ -> val b = y.comb(283.0, 0.6 + 0.3 * a); y.comb(190.0, 0.6 + 0.34 * a).change { v, i -> v + b[i] } }
    filter("stutter", "Stutters in the start") { y, a, _ ->
      val k = min(y.size, samples(0.09)); val times = 2 + (4 * a).toInt()
      DoubleArray(k * times + y.size) { if (it < k * times) y[it % k] * min(1.0, (k - it % k) / 200.0) else y[it - k * times] }
    }
    filter("shimmer", "A magic shine around it") { y, a, dice ->
      val long = y.copyOf(y.size + RATE); val up = DoubleArray(long.size)
      up.add(long.tuned(12.0)); up.add(long.tuned(19.0), by = 0.6)
      Place.HALL.hear(up, dice, 3.0).also { it.add(y, by = 1.6 - a) }
    }
    filter("ghostly", "The echo comes before") { y, a, dice -> Place.HALL.hear(y.reversedArray(), dice, 2 + 3 * a).reversedArray() }
  }
  private val SOFT = DoubleArray(13) { kotlin.math.exp(-it * it / 32.0) }

  val FEELINGS = listOf(
    Feeling("darker", "More somber", listOf("deeper" to 0.45, "muffled" to 0.45, "cave" to 0.25)), Feeling("heavier", "With more weight", listOf("deeper" to 0.35, "bass" to 0.8, "punch" to 0.7)),
    Feeling("older", "Worn by time", listOf("tape" to 0.8, "thin" to 0.12, "dusty" to 0.6)), Feeling("more_magic", "With magic around it", listOf("shimmer" to 0.75, "bright" to 0.35)),
    Feeling("angrier", "With more anger", listOf("higher" to 0.12, "rough" to 0.55, "burst" to 0.5, "punch" to 0.5)), Feeling("colder", "As in the ice", listOf("thin" to 0.12, "bright" to 0.55, "small" to 0.8)),
    Feeling("softer", "Gentle", listOf("fade_in" to 0.12, "muffled" to 0.3, "warm" to 0.3)), Feeling("sadder", "Slow and falling", listOf("slower" to 0.4, "falling" to 0.12, "hall" to 0.5)),
    Feeling("cuter", "Small and lovely", listOf("baby" to 0.45, "bright" to 0.2)), Feeling("dreamy", "As in a dream", listOf("slower" to 0.5, "choir" to 0.2, "shimmer" to 0.4, "muffled" to 0.12)),
  ).associateBy { it.name }
}

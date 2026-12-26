package net.vernearth.sound

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.log2
import kotlin.math.min
import kotlin.math.pow

/**
 * What something is made of: the notes that ring together, how fast the high ones stop ([damp]), how much two of them fight ([beat]),
 * the noise of the touch ([dust]) and how weak the high notes are ([tilt]).
 */
internal enum class Material(private val notes: DoubleArray, private val damp: Double, private val beat: Double, private val dust: Double, private val tilt: Double, private val uneven: Double = 0.015) {
  METAL(doubleArrayOf(1.0, 1.51, 2.0, 2.76, 3.42, 4.1, 5.4, 6.2, 7.3, 8.93, 10.2, 11.3, 13.1), 0.10, 0.004, 0.10, 0.45),
  COIN(doubleArrayOf(1.0, 2.31, 3.92, 5.6, 7.2), 0.07, 0.006, 0.06, 0.35),
  BELL(doubleArrayOf(0.5, 1.0, 1.19, 1.5, 2.0, 2.51, 2.66, 3.01, 4.17, 5.43), 0.22, 0.002, 0.03, 0.8, 0.004),
  GLASS(doubleArrayOf(1.0, 1.62, 2.32, 3.1, 4.25, 5.4, 6.63, 8.1, 9.38), 0.20, 0.003, 0.12, 0.4),
  ICE(doubleArrayOf(1.0, 1.43, 1.9, 2.47, 3.2, 3.9, 4.8, 6.1, 7.7, 9.2), 0.55, 0.008, 0.35, 0.3),
  WOOD(doubleArrayOf(1.0, 1.58, 2.57, 3.4, 4.95, 6.2), 0.9, 0.0, 0.45, 0.9),
  STONE(doubleArrayOf(1.0, 1.37, 1.7, 2.2, 2.9, 3.6, 4.3, 5.2, 6.1, 7.4), 0.8, 0.0, 0.8, 0.45),
  STRING(DoubleArray(15) { it + 1.0 }, 0.16, 0.0015, 0.05, 1.0, 0.004);

  /** A touch: [hard] goes from 0, a finger, to 1, a hammer. */
  fun strike(hz: Double, long: Double, dice: Dice, size: Int, hard: Double): DoubleArray {
    val out = DoubleArray(size)
    if (size < 4) return out
    for (note in notes) {
      val f = hz * note * (1 + dice.normal() * uneven)
      if (f > 17000) continue
      val loud = note.pow(-tilt) * dice.between(0.65, 1.1) * if (note <= 1) 1.0 else hard.pow(0.25 * log2(note))
      val time = long / (1 + damp * (note - 1) * 2) / 6.9
      val end = min(size, samples(time * 9) + 1)
      ring(out, f, loud, time, if (beat > 0) dice.next() else 0.0, end)
      if (beat > 0) ring(out, f * (1 + beat * dice.between(0.4, 1.0)), loud * 0.6, time, dice.next(), end)
    }
    val tap = DoubleArray(min(size, samples(0.03))) { dice.normal() * exp(-it.toDouble() / RATE / (0.0025 + 0.004 * (1 - hard))) }
    out.add(tap.below(1500 + 12000 * hard), by = dust * 2.2)
    val rise = min(size, samples(0.0004 + 0.0012 * (1 - hard)) + 2)
    for (i in 0 until rise) out[i] *= i.toDouble() / (rise - 1)
    return out
  }

  /** The thing itself, for something to rub or pass through. */
  fun body(hz: Double, long: Double, dice: Dice, hard: Double = 0.6) = strike(hz, long, dice, samples(long * 1.3), hard)

  companion object {
    /** One note that stops slowly, turned step by step, which is much faster than a sine each time. */
    fun ring(out: DoubleArray, hz: Double, loud: Double, time: Double, turn: Double, end: Int) {
      val fade = exp(-1 / (time * RATE))
      val c = kotlin.math.cos(2 * PI * hz / RATE) * fade
      val s = kotlin.math.sin(2 * PI * hz / RATE) * fade
      var x = kotlin.math.cos(2 * PI * turn) * loud
      var y = kotlin.math.sin(2 * PI * turn) * loud
      for (i in 0 until end) { out[i] += y; val next = x * c - y * s; y = x * s + y * c; x = next }
    }
    fun of(name: String): Material = valueOf(name.uppercase())
  }
}

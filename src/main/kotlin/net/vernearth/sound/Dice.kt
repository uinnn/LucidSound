package net.vernearth.sound

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sqrt

/** Luck that is always the same for the same seed, in any version of Java. */
internal class Dice(private var state: Long) {
  private var spare = Double.NaN

  fun next(): Double {
    state += -0x61c8864680b583ebL
    var z = state
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    return ((z xor (z ushr 31)) ushr 11) * (1.0 / (1L shl 53))
  }

  fun between(from: Double, to: Double) = from + (to - from) * next()
  /** Between two notes: each octave has the same chance. */
  fun note(from: Double, to: Double) = from * (to / from).pow(next())
  fun int(until: Int) = (next() * until).toInt().coerceAtMost(until - 1)

  fun normal(): Double {
    if (!spare.isNaN()) return spare.also { spare = Double.NaN }
    while (true) {
      val a = next() * 2 - 1
      val b = next() * 2 - 1
      val r = a * a + b * b
      if (r >= 1 || r == 0.0) continue
      val k = sqrt(-2 * ln(r) / r)
      spare = b * k
      return a * k
    }
  }

  fun wait(mean: Double) = -mean * ln(1 - next())
  /** Many small and few big, as in nature. */
  fun rare(shape: Double) = (1 - next()).pow(-1 / shape) - 1

  fun gamma(shape: Double): Double {
    val d = shape - 1.0 / 3
    val c = 1 / sqrt(9 * d)
    while (true) {
      val x = normal()
      val v = (1 + c * x).let { it * it * it }
      if (v > 0 && ln(1 - next()) < 0.5 * x * x + d - d * v + d * ln(v)) return d * v
    }
  }

  fun beta(a: Double, b: Double): Double { val x = gamma(a); return x / (x + gamma(b)) }
}

package net.vernearth.sound

import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Where the sound is heard: how long it stays, how much, how bright, and when the first wall answers. */
internal enum class Place(val about: String, private val stays: Double, private val much: Double, private val top: Double, private val first: Double) {
  CAVE("a cave", 2.2, 0.5, 3200.0, 0.023), HALL("a big hall", 1.7, 0.32, 6500.0, 0.017), SMALL("a small room", 0.35, 0.25, 7000.0, 0.004),
  FOREST("between trees", 0.8, 0.16, 2600.0, 0.031), ICE("walls of ice", 1.5, 0.4, 9000.0, 0.012),
  UNDERWATER("under water", 0.0, 0.0, 0.0, 0.0), WALL("behind a wall", 0.0, 0.0, 0.0, 0.0);

  fun hear(sound: DoubleArray, dice: Dice, amount: Double = 1.0): DoubleArray {
    if (this == WALL) return sound.below(420.0, 3)
    if (this == UNDERWATER) return sound.below(650.0, 4).let { it.shape { hz, at -> 1 + 0.4 * sin(at.toDouble() / it.size * 40 + hz / 90) } }
    val n = samples(stays)
    val walls = DoubleArray(n)
    for ((low, high, longer) in ECHOES) {
      val part = hiss(n, dice).above(low).below(high)
      for (i in 0 until n) walls[i] += part[i] * exp(-6.9 * i / RATE / (stays * longer))
    }
    var out = walls.below(top).change { v, i -> v * min(1.0, i.toDouble() / RATE / (first * 3)) }
    var sum = 0.0
    for (v in out) sum += v * v
    out = out.scaled(1 / sqrt(sum))
    for (k in 1..7) {
      val at = samples(first * (k.toDouble().pow(1.25) + dice.between(0.0, 0.5)))
      out[min(at, n - 1)] += (if (dice.next() < 0.5) -0.45 else 0.45) / k.toDouble().pow(0.6)
    }
    val heard = sound.through(out)
    for (i in heard.indices) heard[i] = heard[i] * much * amount + if (i < sound.size) sound[i] else 0.0
    return heard
  }

  private companion object {
    val ECHOES = listOf(Triple(90.0, 500.0, 1.15), Triple(500.0, 2000.0, 1.0), Triple(2000.0, 6000.0, 0.6), Triple(6000.0, 14000.0, 0.33))
  }
}

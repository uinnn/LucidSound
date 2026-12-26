package net.vernearth.sound.ogg

import java.util.PriorityQueue

/**
 * A table of codes, made for one sound: what appears more gets fewer bits.
 * With a [span], each entry is [dims] whole numbers from -span to span, times [step]; without it, the entry is the number.
 */
internal class Book(val entries: Int, val dims: Int = 1, val span: Int = 0, val step: Int = 1) {
  private val used = LongArray(entries)
  private val lengths = IntArray(entries)
  private val codes = IntArray(entries)

  val isUsed get() = used.any { it > 0 }

  fun count(entry: Int) { used[entry]++ }

  fun put(bits: Bits, entry: Int) = bits.put(codes[entry], lengths[entry])

  fun build() {
    // A table with only one code is read in different ways by different programs, so there are always two.
    var spare = 0
    while (used.count { it > 0 } < 2) { if (used[spare] == 0L) used[spare] = 1; spare++ }
    var weights = used.copyOf()
    while (true) {
      lengthsOf(weights)
      if (lengths.max() <= LONGEST) break
      weights = LongArray(entries) { if (weights[it] > 0) weights[it] / 2 + 1 else 0 }
    }
    // The free code of each length, from the lowest: the rule of the format, so codes do not go in the file.
    val free = IntArray(33)
    for (entry in 0 until entries) {
      val length = lengths[entry]
      if (length == 0) continue
      var code = free[length]
      codes[entry] = Integer.reverse(code) ushr (32 - length)
      var at = length
      while (at > 0) {
        if (free[at] and 1 != 0) {
          if (at == 1) free[1]++ else free[at] = free[at - 1] shl 1
          break
        }
        free[at]++
        at--
      }
      for (longer in length + 1..32) {
        if (free[longer] ushr 1 != code) break
        code = free[longer]
        free[longer] = free[longer - 1] shl 1
      }
    }
  }

  private fun lengthsOf(weights: LongArray) {
    class Node(val weight: Long, val entry: Int, val left: Node? = null, val right: Node? = null)
    val queue = PriorityQueue<Node>(compareBy({ it.weight }, { it.entry }))
    for (entry in 0 until entries) if (weights[entry] > 0) queue += Node(weights[entry], entry)
    var next = entries
    while (queue.size > 1) {
      val left = queue.poll()
      val right = queue.poll()
      queue += Node(left.weight + right.weight, next++, left, right)
    }
    fun walk(node: Node, depth: Int) {
      if (node.left == null) lengths[node.entry] = depth
      else { walk(node.left, depth + 1); walk(node.right!!, depth + 1) }
    }
    lengths.fill(0)
    walk(queue.poll(), 0)
  }

  fun write(bits: Bits) {
    bits.put(0x564342, 24)
    bits.put(dims, 16)
    bits.put(entries, 24)
    bits.flag(false)
    val sparse = lengths.any { it == 0 }
    bits.flag(sparse)
    for (length in lengths) {
      if (sparse) bits.flag(length > 0)
      if (length > 0) bits.put(length - 1, 5)
    }
    if (span == 0) return bits.put(0, 4)
    bits.put(1, 4)
    bits.float(-span * step)
    bits.float(step)
    val width = 32 - (span * 2).countLeadingZeroBits()
    bits.put(width - 1, 4)
    bits.flag(false)
    for (value in 0..span * 2) bits.put(value, width)
  }

  /** The numbers of Vorbis: 21 bits of value, 10 of exponent and the sign. */
  private fun Bits.float(value: Int) {
    put(Math.abs(value), 21)
    put(788, 10)
    flag(value < 0)
  }

  private companion object { const val LONGEST = 24 }
}

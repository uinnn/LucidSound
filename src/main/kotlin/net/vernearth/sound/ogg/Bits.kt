package net.vernearth.sound.ogg

/** Bits written from the lowest to the highest of each byte, as Vorbis wants. */
internal class Bits {
  private var bytes = ByteArray(256)
  private var size = 0
  private var held = 0L
  private var count = 0

  fun put(value: Int, width: Int) {
    if (width == 0) return
    held = held or ((value.toLong() and ((1L shl width) - 1)) shl count)
    count += width
    while (count >= 8) {
      if (size == bytes.size) bytes = bytes.copyOf(size * 2)
      bytes[size++] = held.toByte()
      held = held ushr 8
      count -= 8
    }
  }

  fun flag(value: Boolean) = put(if (value) 1 else 0, 1)
  fun text(value: String) = value.forEach { put(it.code, 8) }

  fun bytes(): ByteArray {
    val out = bytes.copyOf(if (count > 0) size + 1 else size)
    if (count > 0) out[size] = held.toByte()
    return out
  }
}

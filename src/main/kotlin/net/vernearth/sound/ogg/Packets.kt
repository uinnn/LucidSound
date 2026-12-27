package net.vernearth.sound.ogg

import java.io.ByteArrayOutputStream

/** An `.ogg` that is broken, or made in a way that this library does not read. */
class Unreadable(message: String) : Exception(message)

/** The packets of an `.ogg`, out of their pages. */
internal class Packets(bytes: ByteArray) {
  val list = ArrayList<ByteArray>()
  /** How many samples the file says it has. */
  var length = -1L
  val serial: Int
  /** The pages after the three packets of the start, as they came. Null when the sound begins in the same page where the start ends. */
  val sound: List<ByteArray>?

  init {
    val rest = ArrayList<ByteArray>()
    var isApart = true
    var serial: Int? = null
    var at = 0
    val packet = ByteArrayOutputStream()
    var isOpen = false
    while (at < bytes.size) {
      if (at + 27 > bytes.size || bytes[at] != 'O'.code.toByte() || bytes[at + 1] != 'g'.code.toByte() || bytes[at + 2] != 'g'.code.toByte() || bytes[at + 3] != 'S'.code.toByte()) {
        // Some programs leave something after the sound.
        if (list.size > 3) break
        throw Unreadable("it is not an .ogg file")
      }
      val pieces = bytes[at + 26].toInt() and 255
      val body = at + 27 + pieces
      if (body > bytes.size) break
      var end = body
      for (i in 0 until pieces) end += bytes[at + 27 + i].toInt() and 255
      // The end of the file is missing: what there is still plays.
      if (end > bytes.size) break
      val stream = number(bytes, at + 14, 4).toInt()
      if (serial == null) serial = stream
      if (stream != serial) throw Unreadable("it has more than one sound inside")
      val time = number(bytes, at + 6, 8)
      val before = list.size
      if (before >= 3) rest += bytes.copyOfRange(at, end)
      var from = body
      if (bytes[at + 5].toInt() and 1 == 0) { packet.reset(); isOpen = true }
      for (i in 0 until pieces) {
        val piece = bytes[at + 27 + i].toInt() and 255
        if (isOpen) packet.write(bytes, from, piece)
        from += piece
        if (piece < 255) {
          if (isOpen) list += packet.toByteArray()
          packet.reset()
          isOpen = true
        }
      }
      if (before < 3 && (list.size > 3 || list.size == 3 && packet.size() > 0)) isApart = false
      if (time >= 0) length = time
      at = end
    }
    if (list.size < 3) throw Unreadable("it has no sound")
    this.serial = serial!!
    sound = if (isApart) rest else null
  }

  private fun number(bytes: ByteArray, at: Int, size: Int): Long {
    var out = 0L
    for (i in 0 until size) out = out or ((bytes[at + i].toLong() and 255) shl (i * 8))
    return out
  }
}

package net.vernearth.sound.ogg

import java.io.ByteArrayOutputStream

/** The outside of the file: packets inside pages, each page with a number, a time and a check. */
internal class Pages(private val serial: Int) {
  private val out = ByteArrayOutputStream()
  private val sizes = ByteArrayOutputStream()
  private val body = ByteArrayOutputStream()
  private var number = 0
  private var time = -1L
  private var continued = false

  /** [time] is how many samples can be played when this packet ends. */
  fun packet(bytes: ByteArray, time: Long) {
    if (body.size() >= 4096) page(false)
    var at = 0
    while (true) {
      val piece = minOf(255, bytes.size - at)
      if (sizes.size() == 255) { page(false); continued = at > 0 }
      sizes.write(piece)
      body.write(bytes, at, piece)
      at += piece
      if (piece < 255) break
    }
    this.time = time
  }

  fun page(last: Boolean) {
    if (sizes.size() == 0 && !last) return
    val page = ByteArrayOutputStream()
    fun put(value: Long, bytes: Int) = repeat(bytes) { page.write((value ushr (it * 8)).toInt()) }
    page.write("OggS".toByteArray())
    put(0, 1)
    put((if (continued) 1L else 0L) or (if (number == 0) 2L else 0L) or (if (last) 4L else 0L), 1)
    put(time, 8)
    put(serial.toLong(), 4)
    put(number.toLong(), 4)
    put(0, 4)
    put(sizes.size().toLong(), 1)
    page.write(sizes.toByteArray())
    page.write(body.toByteArray())
    write(page.toByteArray())
    time = -1
    continued = false
    sizes.reset()
    body.reset()
  }

  /** A page of another file, that only gets its new number. */
  fun whole(page: ByteArray) {
    for (i in 0..3) page[18 + i] = (number ushr (i * 8)).toByte()
    write(page)
  }

  private fun write(page: ByteArray) {
    for (i in 22..25) page[i] = 0
    var check = 0
    for (byte in page) check = (check shl 8) xor TABLE[(check ushr 24) xor (byte.toInt() and 255)]
    for (i in 0..3) page[22 + i] = (check ushr (i * 8)).toByte()
    out.write(page)
    number++
  }

  fun bytes(): ByteArray = out.toByteArray()

  private companion object {
    val TABLE = IntArray(256) { start ->
      var value = start shl 24
      repeat(8) { value = if (value < 0) (value shl 1) xor 0x04c11db7 else value shl 1 }
      value
    }
  }
}

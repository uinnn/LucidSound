package net.vernearth.sound

import net.vernearth.sound.ogg.Bits
import net.vernearth.sound.ogg.Packets
import net.vernearth.sound.ogg.Pages

/** What music programs write beside the sound. */
object Tags {
  fun add(bytes: ByteArray, value: String): ByteArray {
    val packets = Packets(bytes)
    val pages = Pages(packets.serial)
    pages.packet(packets.list[0], 0)
    pages.page(false)
    pages.packet(Bits().apply { put(3, 8); text("vorbis"); put(0, 32); put(1, 32); put(value.length, 32); text(value); flag(true) }.bytes(), 0)
    pages.packet(packets.list[2], 0)
    pages.page(false)
    packets.sound!!.forEach(pages::whole)
    return pages.bytes()
  }
}

package net.vernearth.sound.ogg

/** Makes an `.ogg` that already exists smaller. */
object Lessen {
  /** How much may be lost. [rate] is how many samples per second stay at most, and the high notes go with the others. */
  enum class Level(internal val quality: Double, internal val rate: Int) {
    LOSSLESS(1.0, Int.MAX_VALUE), HIGH(0.55, 44100), MEDIUM(0.35, 32000), LOW(0.15, 22050)
  }

  /** The samples of an `.ogg` made by any program. Throws [Unreadable]. */
  fun read(bytes: ByteArray, mostSeconds: Double = 600.0): Heard = Vorbis.read(bytes, mostSeconds)

  /** How many channels it has, without reading the sound. 0 when it is not an `.ogg` with sound. */
  fun channels(bytes: ByteArray): Int = try {
    Packets(bytes).list[0].let { if (it.size > 11 && it[0].toInt() == 1) it[11].toInt() and 255 else 0 }
  } catch (_: Unreadable) {
    0
  }

  /** The same sound without the cover, the name of the artist and what else the game does not read. The same bytes when there is nothing to take out. */
  fun clean(bytes: ByteArray): ByteArray {
    val packets = try { Packets(bytes) } catch (_: Unreadable) { return bytes }
    val sound = packets.sound ?: return bytes
    val pages = Pages(packets.serial)
    pages.packet(packets.list[0], 0)
    pages.page(false)
    pages.packet(Bits().apply { put(3, 8); text("vorbis"); put(0, 32); put(0, 32); flag(true) }.bytes(), 0)
    pages.packet(packets.list[2], 0)
    pages.page(false)
    sound.forEach(pages::whole)
    return pages.bytes().takeIf { it.size < bytes.size } ?: bytes
  }

  /**
   * The sound with less quality, and with one channel when [mono]. Null when it stays as it is: it cannot be read, it would not get smaller,
   * or it has more than one channel and [mono] is false.
   */
  fun of(bytes: ByteArray, level: Level, mono: Boolean, mostSeconds: Double = 600.0): ByteArray? {
    if (level == Level.LOSSLESS && !mono) return null
    val channels = channels(bytes)
    if (channels == 0 || channels > 1 && !mono || channels == 1 && level == Level.LOSSLESS) return null
    val heard = try { read(bytes, mostSeconds) } catch (_: Unreadable) { return null }
    val one = if (channels == 1) heard.channels[0] else FloatArray(heard.channels[0].size) { i -> var sum = 0f; for (channel in heard.channels) sum += channel[i]; sum / channels }
    if (heard.rate !in 8000..192000) return null
    val rate = minOf(heard.rate, level.rate)
    // Only becoming mono should not be heard as a loss of anything else.
    val quality = if (level == Level.LOSSLESS) 0.8 else level.quality
    return Ogg.encode(Slim.resampled(one, heard.rate, rate, false), rate, quality).takeIf { it.size < bytes.size }
  }
}

package net.vernearth.sound

import net.vernearth.sound.ogg.Slim
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/** Files already made, kept in a [folder], so only what changed is made again. The search for the smallest file is slow. */
class SoundCache(private val folder: Path) {
  private val used = ConcurrentHashMap.newKeySet<String>()

  internal fun of(text: String, make: () -> Slim?): Slim? {
    val key = MessageDigest.getInstance("SHA-256").digest("$VERSION\n$text".toByteArray()).take(16).joinToString("") { "%02x".format(it) } + END
    used += key
    val file = folder.resolve(key)
    read(file)?.let { return it }
    val made = make() ?: return null
    try {
      Files.createDirectories(folder)
      // Another name first, so that a server that stops in the middle does not leave half a file.
      val part = Files.createTempFile(folder, "part", END)
      Files.write(part, ByteBuffer.allocate(HEAD + made.file.size).putInt(MAGIC).putInt(made.rate).putDouble(made.seconds).putDouble(made.quality).putDouble(made.difference).put(made.file).array())
      Files.move(part, file, StandardCopyOption.REPLACE_EXISTING)
    } catch (_: IOException) {
      // Without the folder it only is slower the next time.
    }
    return made
  }

  private fun read(file: Path): Slim? = try {
    if (!Files.isRegularFile(file)) null else {
      val bytes = ByteBuffer.wrap(Files.readAllBytes(file))
      if (bytes.remaining() <= HEAD || bytes.getInt() != MAGIC) null else {
        val rate = bytes.getInt(); val seconds = bytes.getDouble(); val quality = bytes.getDouble(); val difference = bytes.getDouble()
        Slim(ByteArray(bytes.remaining()).also { bytes.get(it) }, seconds, rate, quality, difference)
      }
    }
  } catch (_: IOException) { null }

  /** Takes away what was not used since this was made. Only files of its own. */
  fun sweep() {
    try {
      if (!Files.isDirectory(folder)) return
      Files.newDirectoryStream(folder, "*$END").use { all -> all.forEach { if (it.fileName.toString() !in used) Files.deleteIfExists(it) } }
    } catch (_: IOException) { }
  }

  private companion object {
    /** Goes up when the same words make another sound or another file. */
    const val VERSION = 2
    const val MAGIC = 0x534F554E
    const val HEAD = 32
    const val END = ".sound"
  }
}

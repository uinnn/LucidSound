package net.vernearth.sound

import java.io.File
import kotlin.system.exitProcess

/** `./gradlew sounds --args="<file of sounds> <folder> [takes] [name,name]"` writes the .ogg files. */
fun main(args: Array<String>) {
  if (args.size < 2) { println("Usage: <file of sounds> <folder> [takes] [name,name]"); exitProcess(1) }
  val book = SoundBook.of(File(args[0]).readText())
  book.problems.forEach { println(it) }
  val takes = args.getOrNull(2)?.toIntOrNull() ?: 1
  val names = args.getOrNull(3)?.split(',') ?: book.names.toList()
  val folder = File(args[1]).apply { mkdirs() }
  val made = names.flatMap { name -> (1..takes).map { name to it } }.parallelStream().map { (name, take) ->
    val file = book.ogg(name, take) ?: return@map 0
    File(folder, if (take == 1) "$name.ogg" else "${name}_$take.ogg").writeBytes(file)
    file.size
  }.toList()
  println("${made.count { it > 0 }} files, ${made.sum() / 1024} KB")
  if (book.problems.isNotEmpty()) exitProcess(1)
}

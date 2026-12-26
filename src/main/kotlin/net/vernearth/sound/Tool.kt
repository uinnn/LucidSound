package net.vernearth.sound

import java.io.File
import kotlin.system.exitProcess

/** `./gradlew sounds --args="<file of sounds> <folder> [namespace] [name,name]"` writes `sounds.json`, the files and what each one weighs. */
fun main(args: Array<String>) {
  if (args.size < 2) { println("Usage: <file of sounds> <folder> [namespace] [name,name]"); exitProcess(1) }
  val book = SoundBook.of(File(args[0]).readText())
  book.problems.forEach { println(it) }
  val pack = args.getOrNull(3)?.let { book.pack(it.split(',')) } ?: book.pack()
  val folder = File(args[1], "sounds").apply { mkdirs() }
  for ((name, file) in pack.files) File(folder, "$name.ogg").writeBytes(file)
  File(args[1], "sounds.json").writeText(pack.json(args.getOrNull(2) ?: "minecraft"))
  println(pack.report())
  if (book.problems.isNotEmpty()) exitProcess(1)
}

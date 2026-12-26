package net.vernearth.sound

import net.vernearth.sound.ogg.Slim

/** All the words, written from the code itself, so it never gets old. A test keeps `docs/sounds.md` the same as this. */
object Guide {
  fun markdown(): String = buildString {
    appendLine("# Words of the sounds\n\nWritten by `Guide.markdown()`. Do not edit by hand: run `./gradlew test -Dguide=write`.\n")
    appendLine("A sound is a list of lines. Each line is a **layer**, and all of them play together. After them come the lines that change the whole sound.")
    appendLine("\n```\nsound frost_beast\n  throat for 2 pitch 58>118>50 mouth m>a>u size 1.8 rough 85   // two slashes start a note\n  hit ice 900 at 0.4,0.9 weight heavy volume 40 +echo:30\n  filter bright 30\n  in cave 70\n```\n")
    appendLine("- `a>b>c` moves along the time. Notes are in Hz or as `A4`, `C#5`, `Cs5`, `Bb3`. Times are `0.5`, `0.5s` or `500ms`.")
    appendLine("- Each option has its own limits, and a wrong line is told with what to do. The other lines still play.")
    appendLine("- A sound may use others by name, and those may use others.\n\n## Layers")
    for ((group, layers) in SoundBook.layers.groupBy { it.group }) {
      appendLine("\n### $group\n\n| Layer | What it is | Example | Own options |\n|---|---|---|---|")
      for (layer in layers) appendLine("| `${layer.name}` | ${layer.about} | `${layer.example}` | ${Options.OWN[layer.name].orEmpty().joinToString { "`${it.name}`" }} |")
    }
    appendLine("\n### Own options\n\n| Layer | Option | What it does | Example |\n|---|---|---|---|")
    for ((layer, options) in Options.OWN) for (option in options) appendLine("| `$layer` | ${row(option)}")
    appendLine("\n## Options of any layer\n\n`creature` has only `mood`, `at`, `volume`, `times`, `gap` and `under`.\n\n| Option | What it does | Example |\n|---|---|---|")
    for (option in Options.COMMON.values) appendLine("| ${row(option)}")
    for ((name, about) in Options.FLAGS) appendLine("| `$name` | $about | `$name` |")
    appendLine("| `+filter:amount` | A filter only in this line | `+echo:40` |")
    appendLine("\n## Values\n\n| Kind | What it can be |\n|---|---|")
    for (kind in listOf(Kind.MATERIAL, Kind.PLACE, Kind.CREATURE, Kind.MOOD, Kind.WEIGHT, Kind.MOUTH, Kind.CHORD)) appendLine("| ${kind.name.lowercase()} | ${kind.example} |")
    appendLine("\n## Lines for the whole sound\n\nThey work in the order they are written.\n\n| Line | What it does |\n|---|---|")
    appendLine("| `in <place> 100` | Where it is heard, up to 300 |\n| `loop 0.5` | Repeats without a seam: the end melts into the start in that time |\n| `loop 1 for 5` | The same, and keeps only the calmest 5 seconds. Half of the time is half of the size |\n| `filter <name> 50` | One of the filters below, from 0 to 100 |\n| `feel <name> 50` | One of the feelings below, from 0 to 100 |")
    appendLine("\n## Size of the file\n\nWithout any of these, the file gets the lowest quality that still sounds `good`, and loses the high notes only if the sound has none.\n\n| Line | What it does |\n|---|---|")
    appendLine("| `quality best`, `good`, `light`, `tiny` | How much an ear may tell it from the sound without loss. Each sound finds its own number |\n| `quality 0..100` | The number itself, without the search |")
    appendLine("| `rate auto` or ${Slim.RATES.joinToString { "`$it`" }} | Samples each second. Half of them loses the notes above a quarter of that, such as the shine of a cymbal |")
    appendLine("| `limit 20kb` | The best quality that fits in that size |\n| `takes 3` | Three files, each one drawn again. The game picks one each time |")
    appendLine("| `vary 0.9..1.1 0.8..1` | The game plays the same file with other notes, and other volumes if there is a second one. No new file |")
    appendLine("| `${SoundBook.PLAY}` | Another sound played together by the server, from its own file. Many sounds can share it. With lag it may come a bit late, so what has to be exact is better with `use` |")
    appendLine("\n## Filters")
    for ((group, filters) in SoundBook.filters.groupBy { it.group }) appendLine("\n**$group:** " + filters.joinToString(" · ") { "`${it.name}` ${it.about.replaceFirstChar(Char::lowercase)}" })
    appendLine("\n## Feelings\n\n| Feeling | What it does | Filters |\n|---|---|---|")
    for (feeling in SoundBook.feelings) appendLine("| `${feeling.name}` | ${feeling.about} | ${feeling.filters.joinToString { "`${it.first}`" }} |")
  }
  private fun row(option: Option): String {
    fun plain(value: Double) = if (value == Math.rint(value)) value.toInt().toString() else value.toString()
    val limits = if (option.kind == Kind.NUMBER) ", from ${plain(option.from)} to ${plain(option.to)}" else ""
    return "`${option.name}` | ${option.about}$limits | `${option.name} ${option.example}` |"
  }
}

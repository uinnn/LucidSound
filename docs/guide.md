# Guide

All the words are in [sounds.md](sounds.md), and more than a hundred sounds in [examples/sounds.txt](../examples/sounds.txt).

## Sounds inside sounds

A sound may use the others of the same file, and those may use others:

| Line | What it does |
|---|---|
| `use snow_step at 0.2 pitch 0.5` | Plays it inside this one |
| `grains snow_step for 5 rate 240 size 0.09 pitch 0.2..1` | Little pieces of it, thrown everywhere |
| `morph wind scream for 4` | One becomes the other, little by little |
| `join start hold*3 end` | One after the other |
| `tone 90 for 2 shaped scream:60` | Follows the volume of another sound |
| `noise for 2 through ice_body:55` | Takes the body of another sound |

Two sounds that use each other would never end, so they are found and told.

## A resource pack

```kotlin
val pack = book.pack(listOf("coin", "click"), SoundCache(folder))
pack.files              // name to bytes, for assets/<namespace>/sounds/<name>.ogg, never two alike
pack.json("moon")       // sounds.json
pack.events["coin"]!!.parts   // what the server has to play together, and when
pack.report()           // what each file weighs, and what to do with the heavy ones
```

Without names, `pack` takes all the sounds that no other one uses. The search for the smallest file is slow: 115 sounds take 20 s with all the cores. With a `SoundCache`, only
what changed is made again.

From the command line, this writes the files, `sounds.json` and the report:

```sh
./gradlew sounds --args="examples/sounds.txt build/sounds moon"
```

## The size of the files

Each sound finds the lowest quality and the fewest samples that still sound `good`. In the 115 sounds of the example this is 18% less than one quality for all: 3.04 MB became
2.48 MB. `light` is 33% less, and `tiny` 47%.

| Line | What it does |
|---|---|
| `quality best`, `good`, `light`, `tiny` | How much an ear may tell it from the sound without loss |
| `limit 20kb` | The best quality that fits in that size |
| `takes 3` | Three files, each one drawn again. The game picks one each time |
| `vary 0.9..1.1` | The game plays the same file with other notes |
| `loop 1 for 5` | Keeps only the calmest 5 seconds of a loop |
| `play boom at 0.4` | Another sound played together by the server, from its own file |

## For an editor

```kotlin
SoundBook.layers; SoundBook.filters; SoundBook.feelings   // names, groups, limits and examples
book.names                                                // the sounds of the file
book.needs("beast")                                       // the sounds inside it: when one changes, this one changes
book.isLoop("beast")                                      // it repeats without a seam
```

A `SoundBook` does not change after it is made, so many threads can play from it. A sound has at most 120 s.

## Only the writer of `.ogg`

`Ogg` also works alone, with samples that come from anywhere:

```kotlin
val samples = FloatArray(44100) { sin(it * 440 * 2 * Math.PI / 44100).toFloat() * 0.5f }
val file: ByteArray = Ogg.encode(samples, rate = 44100, quality = 0.5)
```

- One channel, samples from -1 to 1, and a quality from 0 to 1.
- The same samples give the same bytes.
- The length is exact, also in JOrbis 0.0.17, the reader that Minecraft uses. Loops need that.
- `./gradlew test -Dwavs=<folder> -Dquality=0.5` turns a folder of `.wav` (16 bits, one channel) into `.ogg` in `<folder>/ours`, to compare with other programs.

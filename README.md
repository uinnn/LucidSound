<img src="docs/banner.svg" width="100%" alt="Lucid Sound. Sounds made with words">

# Lucid Sound

Makes sounds with words, without any recording, and writes them as `.ogg`. Written in Kotlin, with no dependency: it has its own writer of Ogg Vorbis.

Each line is a layer, and all of them play together. The last lines change the whole sound.

**[Listen](#listen)** · **[What you get](#what-you-get)** · **[How to write](#how-to-write)** · **[In your program](#in-your-program)** · **[Mistakes](#mistakes)** · **[Install](#using-it)** · **[Every word](docs/sounds.md)** · **[Guide](docs/guide.md)**

## Listen

These files are made from the words above each one, and nothing else. GitHub does not play them in the page: open one and download it.

### A coin

```
sound coin
  hit coin 2350 for 0.35 hard 90 volume 80
  hit coin 2380 for 0.9 at 0.085 hard 95 volume 95
  hit coin 2360 for 0.3 at 0.19 hard 80 volume 28
  in small 70
```

[<img src="docs/sounds/coin.svg" width="100%" alt="The wave of the sound">](docs/sounds/coin.ogg)

[Open coin.ogg](docs/sounds/coin.ogg)

### A magic blade

```
sound moon_blade
  whoosh 350>3200>500 for 0.42 volume 95
  whoosh 120>700>150 for 0.4 volume 60
  hit metal 390 for 0.7 at 0.17 hard 45 volume 45
  hit metal 1180 for 1.3 at 0.17 hard 85 volume 60
  hit metal 2210 for 0.8 at 0.172 hard 95 volume 30
  notes C6 E6 G6 C7 every 0.055 with glass for 0.9 at 0.24 hard 30 volume 24
  in hall 80
```

[<img src="docs/sounds/moon_blade.svg" width="100%" alt="The wave of the sound">](docs/sounds/moon_blade.ogg)

[Open moon_blade.ogg](docs/sounds/moon_blade.ogg)

### An explosion

```
sound explosion
  noise white for 0.05 band 1500..15000 fall 0.06 volume 170
  tone 170>60>34 for 1.6 fall 1.5 drive 45 volume 120
  noise brown for 2.6 band 25..5000>900>250 fall 2.2 drive 40 volume 130
  noise pink for 1.6 band 400..6000>1500 rise 0.03 fall 1.1 shake 45x14 volume 70
  debris stone 300..2200 for 2.6 at 0.3 rate 40 hard 85 volume 75
  in cave 45
```

[<img src="docs/sounds/explosion.svg" width="100%" alt="The wave of the sound">](docs/sounds/explosion.ogg)

[Open explosion.ogg](docs/sounds/explosion.ogg)

### A roar, with lungs, vocal cords and a mouth

```
sound roar
  throat for 2.3 pitch 58>105>118>92>50 mouth m>o>a>a>o>u size 1.75 rough 85 breath 38 jitter 5 level 0>.8>1>.9>.5>0 drive 26 volume 110
  throat for 2.2 pitch 118>205>228>180>105 at 0.03 mouth o>a>e>a>o size 1.35 rough 95 breath 55 jitter 7 level 0>.5>1>.7>.2>0 volume 45
  noise pink for 2.2 band 250..3500>1800 level 0>.5>1>.6>.2>0 shake 40x35 volume 22
  in cave 70
```

[<img src="docs/sounds/roar.svg" width="100%" alt="The wave of the sound">](docs/sounds/roar.ogg)

[Open roar.ogg](docs/sounds/roar.ogg)

### A new level

```
sound level_up
  notes G5 C6 E6 G6 every 0.085 with bell for 1.3 hard 55 volume 70
  notes C4 G4 C5 E5 G5 every 0.012 with string for 2.4 at 0.34 hard 45 volume 75
  notes C7 E7 G7 C7 E7 G7 every 0.05 with glass for 0.9 at 0.4 hard 20 volume 16
  noise white for 1.5 at 0.3 band 6000..14000 rise 0.12 fall 1.2 volume 9
  in hall 95
```

[<img src="docs/sounds/level_up.svg" width="100%" alt="The wave of the sound">](docs/sounds/level_up.ogg)

[Open level_up.ogg](docs/sounds/level_up.ogg)

### A portal, that repeats without a seam

```
sound portal
  tone 55 for 8 wave wide band 60..700>2600>600>2000>700 notch 2 volume 60
  tone 82.5 for 8 wave wide band 160..1600 shake 1x3 notch 3 volume 40
  throat for 8 pitch 220 mouth u>o>i>u>o breath 95 size 1.3 level .3>1>.4>1>.3 volume 60 in cave
  notes C6 G5 D6 A5 E6 B5 C6 every 0.9 with glass for 2.4 hard 25 volume 24
  loop 1.5
```

[<img src="docs/sounds/portal.svg" width="100%" alt="The wave of the sound">](docs/sounds/portal.ogg)

[Open portal.ogg](docs/sounds/portal.ogg)

There are more than a hundred in [examples/sounds.txt](examples/sounds.txt).

## What you get

- **38 kinds of layer.** Things that are hit, scraped, rolled and broken, water, wind, fire, wings, voices, magic and music.
- **Voices.** `creature wolf mood hurt`, or your own, from the melody, the mouth and the size of the head.
- **Sounds inside sounds.** Footsteps in the body of a beast, or an avalanche made of a thousand pieces of one step.
- **50 filters and 10 feelings.** `filter echo 40` in the whole sound, `+echo:40` in one line, or `feel darker 60`.
- **Always the same, or never.** The same words and seed give the same bytes. Another seed is another take, so steps and hits never sound copied. Changing a line keeps the others.
- **Small files.** Each sound finds the lowest quality that still sounds good, or fits in the size that you say.
- **Ready for Minecraft.** Gives the files and `sounds.json` of a resource pack, but nothing in it depends on the game.
- **Clear mistakes.** Each one has its line and what to do, and the other lines still play.

## How to write

```
throat for 2 pitch 58>118>50 mouth m>a>u size 1.8 rough 85 volume 60
```

| Part | What it is |
|---|---|
| `throat` | The kind of layer |
| `for 2` | How long it is, in seconds |
| `pitch 58>118>50` | A value that moves along the time. Notes are in Hz, or as `A4` and `C#5` |
| `size 1.8` | An option, in any order. This one is how big the head is |
| `volume 60` | How loud it is beside the others |

`//` starts a note. All the words are in [docs/sounds.md](docs/sounds.md).

## In your program

```kotlin
val book = SoundBook.of(File("examples/sounds.txt").readText())
val file: ByteArray = book.ogg("coin")!!               // the .ogg
val samples: FloatArray = book.play("coin", seed = 2)!!  // another take, from -1 to 1, 44100 each second
```

The [guide](docs/guide.md) has resource packs, smaller files, what an editor needs, and the writer of `.ogg` alone.

## Mistakes

```kotlin
val book = SoundBook.of("""
  sound door
    creek wood 330 for 2
    hit wood 130 at 2 hard 900
    hit wood at soon
    feel darker 60
""".trimIndent())
val told = book.problems.joinToString("\n")
```

```
door, line 1: "creek" is not a kind of line. Did you mean creak?
door, line 2: hard goes from 0 to 100, not 900.
door, line 3: at cannot be soon. When it starts. More than one time repeats it, such as: at 0.1,0.5
```

## The writer of `.ogg`

In 90 sounds (217 s), its default gives 21.6 KB for each one, against 25.9 KB of `ffmpeg -c:a libvorbis -q:a 3` with about the same distance from the original. The tests read
every file with JOrbis, the reader that Minecraft uses.

## Using it

It needs Java 25. It is not on Maven Central yet, so build it first:

```sh
git clone https://github.com/uinnn/LucidSound
cd LucidSound
./gradlew publishToMavenLocal
```

```kotlin
repositories {
  mavenLocal()
  mavenCentral()
}

dependencies {
  implementation("io.github.uinnn:lucid-sound:0.1.0")
}
```

The classes are in `net.vernearth.sound`. The version is 0.1, so names may still change.

`./gradlew test` also runs the examples of these pages.

See also [Lucid Paint](https://github.com/uinnn/LucidPaint), that paints textures in the same way.

## License

[MIT](LICENSE)

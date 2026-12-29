# Words of the sounds

Written by `Guide.markdown()`. Do not edit by hand: run `./gradlew test -Dguide=write`.

A sound is a list of lines. Each line is a **layer**, and all of them play together. After them come the lines that change the whole sound.

```
sound frost_beast
  throat for 2 pitch 58>118>50 mouth m>a>u size 1.8 rough 85   // two slashes start a note
  hit ice 900 at 0.4,0.9 weight heavy volume 40 +echo:30
  filter bright 30
  in cave 70
```

- `a>b>c` moves along the time. Notes are in Hz or as `A4`, `C#5`, `Cs5`, `Bb3`. Times are `0.5`, `0.5s` or `500ms`.
- Each option has its own limits, and a wrong line is told with what to do. The other lines still play.
- A sound may use others by name, and those may use others.

## Layers

### Basic

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `noise` | Hiss: white is sharp, brown is deep | `noise pink for 0.5 band 200..3000` |  |
| `tone` | One note, that can move | `tone 170>60>34 for 1.6 fall 1.5` | `wave` |
| `ring` | A body of your own: note:strength:seconds, as many as wanted | `ring 794:1:0.8 378:0.4:3 for 3` |  |

### Things

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `hit` | Something is hit | `hit metal 520 for 1 hard 80` | `hard` |
| `scrape` | Something rubs | `scrape metal 1350 for 1 speed 0.3>1.3>0.2` | `hard`, `speed` |
| `creak` | Holds and lets go, as an old door | `creak wood 330 for 2 speed 14>48>30>85` | `hard`, `speed`, `irregular` |
| `roll` | Something round rolls | `roll stone 210 for 3 speed 2>5>1` | `hard`, `speed` |
| `break` | Cracks, breaks and spreads its pieces | `break glass big for 2` |  |
| `debris` | Pieces fall, each one bounces | `debris stone 300..2200 for 2 rate 30` | `rate`, `hard`, `last` |
| `crunch` | A crust gives way, as snow or gravel | `crunch for 0.3 rate 1500 size 900..5200` | `rate`, `size` |
| `crackle` | Wood that snaps in the fire | `crackle for 5 rate 26` | `rate` |
| `whoosh` | Something passes by | `whoosh 350>3200>500 for 0.4` |  |

### Body

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `flap` | One beat of a wing | `flap 260 for 0.6` |  |
| `cloth` | A cape or clothes that move | `cloth for 1` |  |
| `chain` | Rings of a chain | `chain 1900 for 1.8 rate 55` | `rate` |

### Nature

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `wind` | Each gust raises the strength and the note together | `wind for 6 rate 60` | `rate` |
| `flame` | The breath of a fire | `flame for 5` |  |
| `bubbles` | Air that goes up in water | `bubbles for 1.4 rate 45 size 220..900` | `rate`, `size` |
| `drip` | One drop in water | `drip 820 for 0.4` |  |
| `rain` | Rain on metal, leaves, tile or water | `rain leaves for 6 rate 230` | `rate` |
| `river` | Water that runs | `river for 6` |  |
| `splash` | Something falls in water | `splash for 1.3` |  |

### Voices

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `throat` | Lungs, vocal cords and a mouth | `throat for 2 pitch 58>118>50 mouth m>a>u size 1.8 rough 85` | `pitch`, `mouth`, `size`, `rough`, `breath`, `jitter`, `vibrato` |
| `creature` | A ready voice, with a mood | `creature wolf mood hurt` | `mood` |
| `sing` | Someone who sings syllables, written as they sound | `sing D4:win F4:dou E4:lait ~ every 0.4 voice woman` | `every`, `hard`, `voice`, `breath`, `double`, `vibrato` |
| `insect` | A wing that sings | `insect 4300 for 6 speed 5` | `speed` |
| `bird` | A bird with its own little song | `bird 3200 for 5` |  |

### Magic

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `arc` | Electricity between two points | `arc for 1.8` |  |
| `lightning` | The crack of a bolt and its thunder | `lightning for 4.5` |  |
| `charge` | Energy that gathers | `charge 90..900 for 1.9` |  |

### Music

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `notes` | Notes one after the other | `notes C6 E6 G6 every 0.1 with bell for 1` | `every`, `hard`, `with` |
| `pad` | Chords that stay behind | `pad Am F C G every 2` | `every`, `hard` |
| `bass` | The low notes of chords | `bass Am Am - G every 0.4` | `every` |
| `brass` | Horns | `brass D4 F4 A4 - every 0.5` | `every` |
| `drum` | A rhythm: X is strong, x is weak and . is nothing | `drum kick X..xX.x. every 0.2` | `every` |

### Instruments

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `guitar` | Electric guitar, with its amplifier and a chorus | `guitar D4 F#4 A4 D5 every 0.2 chorus 60 amp clean` | `every`, `hard`, `last`, `strum`, `amp`, `chorus`, `mute` |
| `acoustic` | Acoustic guitar | `acoustic G Em C D every 0.8 strum 0.03` | `every`, `hard`, `last`, `strum` |
| `ukulele` | Small, with strings of nylon | `ukulele C4+E4+G4+C5 - A4 G4 every 0.25` | `every`, `hard`, `last`, `strum` |
| `banjo` | Dry and bright, over a skin | `banjo G4 B4 D5 G5 D5 B4 every 0.14` | `every`, `hard`, `last`, `strum` |
| `bass_guitar` | Electric bass, that stops with each step | `bass_guitar D2 ~ A2 D2 - D3 A2 C#2 every 0.25` | `every`, `hard`, `last`, `strum` |
| `harp` | Each string keeps singing | `harp C4 E4 G4 C5 E5 G5 every 0.15` | `every`, `hard`, `last`, `strum` |
| `piano` | Hammers over three strings | `piano C4+E4+G4 - E5 D5 C5 every 0.3` | `every`, `hard`, `last`, `strum` |
| `electric_piano` | Soft bells inside an amplifier | `electric_piano Am F C G every 1` | `every`, `hard`, `last`, `strum` |
| `harpsichord` | Plucked by a feather, always with the same strength | `harpsichord D4 F4 A4 D5 C#5 A4 every 0.18` | `every`, `hard`, `last`, `strum` |
| `violin` | A bow over the smallest strings | `violin A4 ~ B4 C5 ~ ~ every 0.3 slide 0.05` | `every`, `hard`, `vibrato`, `slide`, `bow` |
| `cello` | Deep and close to a voice | `cello D3 ~ ~ F3 A3 ~ every 0.4 slide 0.06` | `every`, `hard`, `vibrato`, `slide`, `bow` |
| `contrabass` | The biggest one with a bow | `contrabass E2 ~ ~ ~ G2 ~ every 0.4` | `every`, `hard`, `vibrato`, `slide` |
| `flute` | Air over a hole | `flute D5 E5 F#5 ~ A5 ~ every 0.3` | `every`, `hard`, `vibrato`, `slide` |
| `clarinet` | Hollow: almost only the odd harmonics | `clarinet E4 ~ G4 A4 ~ ~ every 0.3` | `every`, `hard`, `vibrato`, `slide` |
| `oboe` | Thin and nasal | `oboe A4 ~ G4 F4 ~ ~ every 0.3` | `every`, `hard`, `vibrato`, `slide` |
| `trumpet` | The harder, the brighter | `trumpet G4 G4 C5 ~ ~ ~ every 0.25` | `every`, `hard`, `vibrato`, `slide` |
| `saxophone` | Hoarse and warm | `saxophone F4 ~ A4 C5 ~ ~ every 0.3 slide 0.04` | `every`, `hard`, `vibrato`, `slide` |
| `organ` | Pipes that never breathe | `organ Am ~ F ~ every 0.8` | `every`, `hard`, `vibrato` |
| `accordion` | Two reeds that do not agree | `accordion Am ~ E4 F4 E4 ~ every 0.3` | `every`, `hard`, `vibrato`, `slide` |
| `marimba` | Bars of wood over pipes | `marimba C4 E4 G4 E4 A4 G4 every 0.2` | `every`, `hard`, `last`, `strum` |
| `vibraphone` | Bars of metal, with a fan that turns | `vibraphone Am ~ E5 C5 every 0.5` | `every`, `hard`, `last`, `strum` |
| `music_box` | A little comb of steel | `music_box E6 C6 G5 C6 E6 ~ every 0.25` | `every`, `hard`, `last`, `strum` |
| `viola` | Between the violin and the cello | `viola D4 ~ F4 E4 ~ ~ every 0.35 slide 0.05` | `every`, `hard`, `vibrato`, `slide`, `bow` |
| `strings` | Many bows together | `strings Dm ~ Bb ~ F ~ C ~ every 0.7` | `every`, `hard`, `vibrato`, `slide` |
| `pizzicato` | The violin played with a finger | `pizzicato D4 A4 F4 A4 E4 A4 every 0.2` | `every`, `hard`, `last`, `strum` |
| `mandolin` | Pairs of steel strings | `mandolin A4 ~ C5 A4 G4 E4 every 0.18` | `every`, `hard`, `last`, `strum` |
| `lute` | Old and soft | `lute D3+A3 D4 F4 E4 D4 A3 every 0.3` | `every`, `hard`, `last`, `strum` |
| `sitar` | The bridge buzzes with the string | `sitar D4 ~ E4 F4 ~ D4 every 0.3` | `every`, `hard`, `last`, `strum` |
| `koto` | Silk over a long box | `koto D4 E4 G4 A4 C5 ~ every 0.25` | `every`, `hard`, `last`, `strum` |
| `recorder` | A simple pipe of wood | `recorder D5 F5 E5 D5 C5 ~ every 0.28` | `every`, `hard`, `vibrato`, `slide` |
| `pan_flute` | More air than note | `pan_flute A4 C5 D5 ~ C5 A4 every 0.35` | `every`, `hard`, `vibrato`, `slide` |
| `whistle` | Someone who walks alone | `whistle A5 ~ G5 A5 D6 ~ every 0.28 slide 0.09` | `every`, `hard`, `vibrato`, `slide` |
| `bagpipe` | Loud, and never stops to breathe | `bagpipe A4 ~ B4 D5 B4 A4 every 0.25` | `every`, `hard`, `vibrato`, `slide` |
| `harmonica` | Small reeds between the hands | `harmonica G4+B4 ~ A4 G4 D4+G4 ~ every 0.35` | `every`, `hard`, `vibrato`, `slide` |
| `french_horn` | Round and far | `french_horn D4 ~ A4 ~ G4 F4 every 0.35` | `every`, `hard`, `vibrato`, `slide` |
| `trombone` | Slides from note to note | `trombone Bb2 ~ F3 ~ D3 ~ every 0.35 slide 0.12` | `every`, `hard`, `vibrato`, `slide` |
| `tuba` | The ground of the brass | `tuba D2 - A2 - D2 F2 every 0.35` | `every`, `hard`, `vibrato`, `slide` |
| `choir` | Many people singing "ah" | `choir Dm ~ Bb ~ F ~ C ~ every 0.7` | `every`, `hard`, `vibrato`, `slide` |
| `celesta` | A piano of little bells | `celesta D5 F5 A5 G5 E5 ~ every 0.22` | `every`, `hard`, `last`, `strum` |
| `glockenspiel` | Bright bars of steel | `glockenspiel D6 A5 F5 A5 D6 ~ every 0.2` | `every`, `hard`, `last`, `strum` |
| `xylophone` | Dry bars of hard wood | `xylophone D5 E5 F5 A5 F5 D5 every 0.14` | `every`, `hard`, `last`, `strum` |
| `tubular_bells` | The bells of a tower, indoors | `tubular_bells D4 ~ A4 ~ F4 ~ every 0.5` | `every`, `hard`, `last`, `strum` |
| `kalimba` | Tongues of metal under the thumbs | `kalimba D4 A4 F4 C5 A4 D5 every 0.2` | `every`, `hard`, `last`, `strum` |
| `steel_drum` | A pan from the islands | `steel_drum D4 F4 A4 G4 E4 ~ every 0.22` | `every`, `hard`, `last`, `strum` |
| `timpani` | Drums with a note | `timpani D2 - D2 A2 D2 ~ every 0.25` | `every`, `hard`, `last`, `strum` |

### Other sounds

| Layer | What it is | Example | Own options |
|---|---|---|---|
| `use` | Another sound inside this one | `use snow_step at 0.2 pitch 0.5` | `pitch`, `skip` |
| `grains` | Another sound in little pieces, thrown everywhere | `grains snow_step for 5 rate 240 size 0.09 pitch 0.2..1` | `rate`, `size`, `pitch` |
| `morph` | One sound becomes another, little by little | `morph wind scream for 4` |  |
| `join` | One after the other, and *3 repeats: start, middle and end of a spell | `join start hold*3 end` |  |

### Own options

| Layer | Option | What it does | Example |
|---|---|---|---|
| `tone` | `wave` | The shape of the wave | `wave sine, saw, wide` |
| `hit` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `scrape` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `scrape` | `speed` | How fast it goes along the time | `speed 0.4>1>0.6` |
| `creak` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `creak` | `speed` | How fast it goes along the time | `speed 18>60>35>95` |
| `creak` | `irregular` | How far from a machine it is, from 0 to 3 | `irregular 0.2` |
| `roll` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `roll` | `speed` | How fast it goes along the time | `speed 3>5>2` |
| `notes` | `every` | Time of each one | `every 0.5s` |
| `notes` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `notes` | `with` | What is played | `with metal, coin, bell, glass, ice, wood, stone, string` |
| `pad` | `every` | Time of each one | `every 0.5s` |
| `pad` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `bass` | `every` | Time of each one | `every 0.5s` |
| `brass` | `every` | Time of each one | `every 0.5s` |
| `drum` | `every` | Time of each one | `every 0.5s` |
| `crunch` | `rate` | How many each second, from 0.1 to 3000 | `rate 50` |
| `crunch` | `size` | The smallest and the biggest | `size 900..5200` |
| `crackle` | `rate` | How many each second, from 0.1 to 3000 | `rate 50` |
| `debris` | `rate` | How many each second, from 0.1 to 400 | `rate 50` |
| `debris` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `debris` | `last` | How long each piece rings | `last 0.5s` |
| `wind` | `rate` | How much it whistles, from 0.1 to 100 | `rate 50` |
| `bubbles` | `rate` | How many each second, from 0.1 to 3000 | `rate 50` |
| `bubbles` | `size` | The smallest and the biggest | `size 300..1400` |
| `rain` | `rate` | How many each second, from 0.1 to 3000 | `rate 50` |
| `chain` | `rate` | How many each second, from 0.1 to 3000 | `rate 50` |
| `insect` | `speed` | Calls each second, from 0.1 to 40 | `speed 5` |
| `use` | `pitch` | Lower and slower, or higher and faster, from 0.05 to 8 | `pitch 0.5` |
| `use` | `skip` | Time cut from the start | `skip 0.5s` |
| `grains` | `rate` | How many each second, from 0.1 to 3000 | `rate 50` |
| `grains` | `size` | Time of each piece | `size 0.5s` |
| `grains` | `pitch` | The lowest and the highest piece | `pitch 0.7..1.4` |
| `throat` | `pitch` | The melody of the voice | `pitch 200>80>120` |
| `throat` | `mouth` | How the mouth moves | `mouth m>o>a, with a, e, i, o, u, m` |
| `throat` | `size` | How big the head is: 1 is a person, from 0.2 to 5 | `size 1.8` |
| `throat` | `rough` | How much it growls, from 0 to 100 | `rough 50` |
| `throat` | `breath` | How much air, from 0 to 100 | `breath 50` |
| `throat` | `jitter` | How unsure the voice is, from 0 to 50 | `jitter 50` |
| `throat` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `sing` | `every` | Time of each one | `every 0.5s` |
| `sing` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `sing` | `voice` | Who sings | `voice woman` |
| `sing` | `breath` | How much air, from 0 to 100 | `breath 50` |
| `sing` | `double` | Two more takes of the same voice behind it, from 0 to 100 | `double 50` |
| `sing` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `creature` | `mood` | How it feels | `mood calm, angry, hurt, scared, tired, dying` |
| `guitar` | `every` | Time of each one | `every 0.5s` |
| `guitar` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `guitar` | `last` | How long each note rings | `last 2s` |
| `guitar` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `guitar` | `amp` | The amplifier | `amp warm` |
| `guitar` | `chorus` | How much it swims, from 0 to 100 | `chorus 50` |
| `guitar` | `mute` | The hand over the strings, from 0 to 100 | `mute 50` |
| `acoustic` | `every` | Time of each one | `every 0.5s` |
| `acoustic` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `acoustic` | `last` | How long each note rings | `last 2s` |
| `acoustic` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `ukulele` | `every` | Time of each one | `every 0.5s` |
| `ukulele` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `ukulele` | `last` | How long each note rings | `last 2s` |
| `ukulele` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `banjo` | `every` | Time of each one | `every 0.5s` |
| `banjo` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `banjo` | `last` | How long each note rings | `last 2s` |
| `banjo` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `bass_guitar` | `every` | Time of each one | `every 0.5s` |
| `bass_guitar` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `bass_guitar` | `last` | How long each note rings | `last 2s` |
| `bass_guitar` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `harp` | `every` | Time of each one | `every 0.5s` |
| `harp` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `harp` | `last` | How long each note rings | `last 2s` |
| `harp` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `piano` | `every` | Time of each one | `every 0.5s` |
| `piano` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `piano` | `last` | How long each note rings | `last 2s` |
| `piano` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `electric_piano` | `every` | Time of each one | `every 0.5s` |
| `electric_piano` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `electric_piano` | `last` | How long each note rings | `last 2s` |
| `electric_piano` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `harpsichord` | `every` | Time of each one | `every 0.5s` |
| `harpsichord` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `harpsichord` | `last` | How long each note rings | `last 2s` |
| `harpsichord` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `violin` | `every` | Time of each one | `every 0.5s` |
| `violin` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `violin` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `violin` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `violin` | `bow` | The way of the bow | `bow string` |
| `cello` | `every` | Time of each one | `every 0.5s` |
| `cello` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `cello` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `cello` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `cello` | `bow` | The way of the bow | `bow string` |
| `contrabass` | `every` | Time of each one | `every 0.5s` |
| `contrabass` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `contrabass` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `contrabass` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `flute` | `every` | Time of each one | `every 0.5s` |
| `flute` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `flute` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `flute` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `clarinet` | `every` | Time of each one | `every 0.5s` |
| `clarinet` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `clarinet` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `clarinet` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `oboe` | `every` | Time of each one | `every 0.5s` |
| `oboe` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `oboe` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `oboe` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `trumpet` | `every` | Time of each one | `every 0.5s` |
| `trumpet` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `trumpet` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `trumpet` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `saxophone` | `every` | Time of each one | `every 0.5s` |
| `saxophone` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `saxophone` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `saxophone` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `organ` | `every` | Time of each one | `every 0.5s` |
| `organ` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `organ` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `accordion` | `every` | Time of each one | `every 0.5s` |
| `accordion` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `accordion` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `accordion` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `marimba` | `every` | Time of each one | `every 0.5s` |
| `marimba` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `marimba` | `last` | How long each note rings | `last 2s` |
| `marimba` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `vibraphone` | `every` | Time of each one | `every 0.5s` |
| `vibraphone` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `vibraphone` | `last` | How long each note rings | `last 2s` |
| `vibraphone` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `music_box` | `every` | Time of each one | `every 0.5s` |
| `music_box` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `music_box` | `last` | How long each note rings | `last 2s` |
| `music_box` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `viola` | `every` | Time of each one | `every 0.5s` |
| `viola` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `viola` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `viola` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `viola` | `bow` | The way of the bow | `bow string` |
| `strings` | `every` | Time of each one | `every 0.5s` |
| `strings` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `strings` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `strings` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `pizzicato` | `every` | Time of each one | `every 0.5s` |
| `pizzicato` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `pizzicato` | `last` | How long each note rings | `last 2s` |
| `pizzicato` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `mandolin` | `every` | Time of each one | `every 0.5s` |
| `mandolin` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `mandolin` | `last` | How long each note rings | `last 2s` |
| `mandolin` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `lute` | `every` | Time of each one | `every 0.5s` |
| `lute` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `lute` | `last` | How long each note rings | `last 2s` |
| `lute` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `sitar` | `every` | Time of each one | `every 0.5s` |
| `sitar` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `sitar` | `last` | How long each note rings | `last 2s` |
| `sitar` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `koto` | `every` | Time of each one | `every 0.5s` |
| `koto` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `koto` | `last` | How long each note rings | `last 2s` |
| `koto` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `recorder` | `every` | Time of each one | `every 0.5s` |
| `recorder` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `recorder` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `recorder` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `pan_flute` | `every` | Time of each one | `every 0.5s` |
| `pan_flute` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `pan_flute` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `pan_flute` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `whistle` | `every` | Time of each one | `every 0.5s` |
| `whistle` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `whistle` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `whistle` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `bagpipe` | `every` | Time of each one | `every 0.5s` |
| `bagpipe` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `bagpipe` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `bagpipe` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `harmonica` | `every` | Time of each one | `every 0.5s` |
| `harmonica` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `harmonica` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `harmonica` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `french_horn` | `every` | Time of each one | `every 0.5s` |
| `french_horn` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `french_horn` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `french_horn` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `trombone` | `every` | Time of each one | `every 0.5s` |
| `trombone` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `trombone` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `trombone` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `tuba` | `every` | Time of each one | `every 0.5s` |
| `tuba` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `tuba` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `tuba` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `choir` | `every` | Time of each one | `every 0.5s` |
| `choir` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `choir` | `vibrato` | Semitones, and times each second | `vibrato 0.3x5` |
| `choir` | `slide` | Joins the notes that touch, and how long it takes from one to the other | `slide 0.05` |
| `celesta` | `every` | Time of each one | `every 0.5s` |
| `celesta` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `celesta` | `last` | How long each note rings | `last 2s` |
| `celesta` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `glockenspiel` | `every` | Time of each one | `every 0.5s` |
| `glockenspiel` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `glockenspiel` | `last` | How long each note rings | `last 2s` |
| `glockenspiel` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `xylophone` | `every` | Time of each one | `every 0.5s` |
| `xylophone` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `xylophone` | `last` | How long each note rings | `last 2s` |
| `xylophone` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `tubular_bells` | `every` | Time of each one | `every 0.5s` |
| `tubular_bells` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `tubular_bells` | `last` | How long each note rings | `last 2s` |
| `tubular_bells` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `kalimba` | `every` | Time of each one | `every 0.5s` |
| `kalimba` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `kalimba` | `last` | How long each note rings | `last 2s` |
| `kalimba` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `steel_drum` | `every` | Time of each one | `every 0.5s` |
| `steel_drum` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `steel_drum` | `last` | How long each note rings | `last 2s` |
| `steel_drum` | `strum` | Time between the notes of a chord | `strum 0.03` |
| `timpani` | `every` | Time of each one | `every 0.5s` |
| `timpani` | `hard` | From a finger to a hammer, from 0 to 100 | `hard 50` |
| `timpani` | `last` | How long each note rings | `last 2s` |
| `timpani` | `strum` | Time between the notes of a chord | `strum 0.03` |

## Options of any layer

`creature` has only `mood`, `at`, `volume`, `times`, `gap` and `under`.

| Option | What it does | Example |
|---|---|---|
| `at` | When it starts. More than one time repeats it | `at 0.1,0.5` |
| `for` | How long it is | `for 0.5s` |
| `volume` | How loud it is beside the others, from 0 to 400 | `volume 50` |
| `rise` | Time to get to full volume | `rise 0.5s` |
| `fall` | Time to fade away | `fall 0.5s` |
| `level` | Volume along the time | `level 0>1>0.4>0` |
| `band` | Keeps only the notes between two, that can move | `band 200..3000>800` |
| `shake` | How much the volume trembles, and how many times each second | `shake 30x5` |
| `notch` | A hollow that passes through the notes, as a portal, from 0.05 to 20 | `notch 2` |
| `drive` | Pushes until it burns, from 0 to 200 | `drive 50` |
| `through` | Takes the body of another sound | `through other_sound:60` |
| `shaped` | Follows the volume of another sound | `shaped other_sound:60` |
| `in` | Where it is heard | `in cave, hall, small, forest, ice, underwater, wall` |
| `times` | How many times it happens | `times 3 or 3..5` |
| `gap` | Time between the times | `gap 0.1..0.4` |
| `under` | Gets lower while another sound plays: how much, and when that one starts | `under other_sound:80@1.5` |
| `weight` | How heavy the thing is: note, time and thump together | `weight tiny, light, normal, heavy, giant` |
| `reverse` | Backwards | `reverse` |
| `+filter:amount` | A filter only in this line | `+echo:40` |

## Values

| Kind | What it can be |
|---|---|
| material | metal, coin, bell, glass, ice, wood, stone, string |
| place | cave, hall, small, forest, ice, underwater, wall |
| creature | wolf, beast, dragon, zombie, cat |
| mood | calm, angry, hurt, scared, tired, dying |
| weight | tiny, light, normal, heavy, giant |
| mouth | m>o>a, with a, e, i, o, u, m |
| chord | Am, F, C7, Gsus, Bdim |

## Lines for the whole sound

They work in the order they are written.

| Line | What it does |
|---|---|
| `in <place> 100` | Where it is heard, up to 300 |
| `loop 0.5` | Repeats without a seam: the end melts into the start in that time |
| `loop 1 for 5` | The same, and keeps only the calmest 5 seconds. Half of the time is half of the size |
| `filter <name> 50` | One of the filters below, from 0 to 100 |
| `feel <name> 50` | One of the feelings below, from 0 to 100 |

## Size of the file

Without any of these, the file gets the lowest quality that still sounds `good`, and loses the high notes only if the sound has none.

| Line | What it does |
|---|---|
| `quality best`, `good`, `light`, `tiny` | How much an ear may tell it from the sound without loss. Each sound finds its own number |
| `quality 0..100` | The number itself, without the search |
| `rate auto` or `44100`, `32000`, `22050`, `16000` | Samples each second. Half of them loses the notes above a quarter of that, such as the shine of a cymbal |
| `limit 20kb` | The best quality that fits in that size |
| `takes 3` | Three files, each one drawn again. The game picks one each time |
| `vary 0.9..1.1 0.8..1` | The game plays the same file with other notes, and other volumes if there is a second one. No new file |
| `play boom at 0.4 volume 60 pitch 0.9` | Another sound played together by the server, from its own file. Many sounds can share it. With lag it may come a bit late, so what has to be exact is better with `use` |

## Filters

**Volume:** `louder` louder · `quieter` quieter · `fade_in` starts little by little · `fade_out` ends little by little · `pulse` the volume goes up and down · `punch` the start of each hit is stronger · `squash` weak and strong parts get closer

**Note:** `deeper` lower, with the same time · `higher` higher, with the same time · `faster` faster, with the same note · `slower` slower, with the same note · `vibrato` the note swings · `out_of_tune` the note gets lost · `falling` the note falls · `rising` the note rises

**Balance:** `bass` more weight · `bright` more shine · `muffled` as under a blanket · `thin` without body · `warm` round and soft · `radio` an old radio · `phone` a phone · `megaphone` a megaphone

**Space:** `echo` comes back some times · `cave` heard in a cave · `hall` heard in a big hall · `forest` heard in between trees · `small` heard in a small room · `underwater` heard under water · `wall` heard behind a wall · `far` far away · `near` close to the ear

**Dirt:** `rough` hoarse · `burst` too much for the speaker · `tape` an old tape · `retro` an old game · `glitch` fails, repeats and turns back · `dusty` an old record

**Transform:** `reverse` backwards · `robot` all in one note, as a robot · `giant` much bigger · `baby` its little child · `choir` many together · `frozen` stops in its strongest instant · `whisper` only the air · `alien` from another world · `metallic` inside a pipe · `stutter` stutters in the start · `shimmer` a magic shine around it · `ghostly` the echo comes before

## Feelings

| Feeling | What it does | Filters |
|---|---|---|
| `darker` | More somber | `deeper`, `muffled`, `cave` |
| `heavier` | With more weight | `deeper`, `bass`, `punch` |
| `older` | Worn by time | `tape`, `thin`, `dusty` |
| `more_magic` | With magic around it | `shimmer`, `bright` |
| `angrier` | With more anger | `higher`, `rough`, `burst`, `punch` |
| `colder` | As in the ice | `thin`, `bright`, `small` |
| `softer` | Gentle | `fade_in`, `muffled`, `warm` |
| `sadder` | Slow and falling | `slower`, `falling`, `hall` |
| `cuter` | Small and lovely | `baby`, `bright` |
| `dreamy` | As in a dream | `slower`, `choir`, `shimmer`, `muffled` |

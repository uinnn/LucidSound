package net.vernearth.sound.ogg

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

/** What an `.ogg` plays: the samples of each channel, from -1 to 1. */
class Heard(val rate: Int, val channels: Array<FloatArray>) {
  val seconds get() = channels[0].size.toDouble() / rate
}

/** Reads `.ogg` Vorbis files made by any program. */
internal class Vorbis private constructor(private val packets: Packets) {
  private val channels: Int
  private val rate: Int
  private val sizes: IntArray
  private val books: Array<Codes>
  private val floors: Array<Curve>
  private val residues: Array<Residue>
  private val mappings: Array<Mapping>
  private val modes: Array<Mode>

  private class Mode(val isLong: Boolean, val mapping: Int)
  private class Mapping(val loud: IntArray, val side: IntArray, val mux: IntArray, val floors: IntArray, val residues: IntArray)

  init {
    val first = Reader(packets.list[0]).apply { header(1) }
    if (first.read(32) != 0) throw Unreadable("it is of a version that does not exist yet")
    channels = first.read(8)
    rate = first.read(32)
    repeat(3) { first.read(32) }
    sizes = intArrayOf(1 shl first.read(4), 1 shl first.read(4))
    if (channels == 0 || rate <= 0 || sizes[0] < 64 || sizes[1] > 8192 || sizes[0] > sizes[1]) throw Unreadable("its start is broken")

    val setup = Reader(packets.list[2]).apply { header(5) }
    try {
      books = Array(setup.read(8) + 1) { Codes(setup) }
      repeat(setup.read(6) + 1) { if (setup.read(16) != 0) broken() }
      floors = Array(setup.read(6) + 1) {
        if (setup.read(16) != 1) throw Unreadable("it was made by a program that is too old")
        Curve(setup, books.size)
      }
      residues = Array(setup.read(6) + 1) { Residue(setup, books) }
      mappings = Array(setup.read(6) + 1) { mapping(setup) }
      modes = Array(setup.read(6) + 1) {
        val isLong = setup.flag()
        if (setup.read(16) != 0 || setup.read(16) != 0) broken()
        Mode(isLong, setup.read(8).also { if (it >= mappings.size) broken() })
      }
    } catch (_: Ended) {
      broken()
    }
  }

  private fun mapping(bits: Reader): Mapping {
    if (bits.read(16) != 0) broken()
    val parts = if (bits.flag()) bits.read(4) + 1 else 1
    val pairs = if (bits.flag()) bits.read(8) + 1 else 0
    val loud = IntArray(pairs); val side = IntArray(pairs)
    val width = width(channels - 1)
    for (i in 0 until pairs) {
      loud[i] = bits.read(width); side[i] = bits.read(width)
      if (loud[i] == side[i] || loud[i] >= channels || side[i] >= channels) broken()
    }
    if (bits.read(2) != 0) broken()
    val mux = IntArray(channels) { if (parts > 1) bits.read(4).also { part -> if (part >= parts) broken() } else 0 }
    val curves = IntArray(parts); val rests = IntArray(parts)
    for (i in 0 until parts) {
      bits.read(8)
      curves[i] = bits.read(8); rests[i] = bits.read(8)
      if (curves[i] >= floors.size || rests[i] >= residues.size) broken()
    }
    return Mapping(loud, side, mux, curves, rests)
  }

  private fun play(most: Double): Heard {
    val limit = (most * rate).toLong()
    if (packets.length > limit) throw Unreadable("it is longer than ${(most / 60).toInt()} minutes")
    val spectra = arrayOf(Spectrum(sizes[0]), Spectrum(sizes[1]))
    val slopes = Array(2) { kind -> DoubleArray(sizes[kind] / 2) { val s = sin((it + 0.5) / (sizes[kind] / 2) * PI / 2); sin(PI / 2 * s * s) } }
    val notes = Array(channels) { DoubleArray(sizes[1] / 2) }
    val curves = Array(channels) { DoubleArray(sizes[1] / 2) }
    var out = Array(channels) { FloatArray(if (packets.length > 0) packets.length.toInt() + sizes[1] else rate) }
    var center = 0L
    var before = 0
    for (index in 3 until packets.list.size) {
      val bits = Reader(packets.list[index])
      val mode: Mode
      var left = sizes[0]; var right = sizes[0]
      try {
        if (bits.flag()) continue
        mode = modes.getOrNull(bits.read(width(modes.size - 1))) ?: continue
        if (mode.isLong) { if (bits.flag()) left = sizes[1]; if (bits.flag()) right = sizes[1] }
      } catch (_: Ended) {
        continue
      }
      val kind = if (mode.isLong) 1 else 0
      val size = sizes[kind]
      if (before > 0) center += before / 4 + size / 4
      before = size
      if (center - size / 4 > limit) throw Unreadable("it is longer than ${(most / 60).toInt()} minutes")
      if (center + size / 2 > out[0].size) out = Array(channels) { out[it].copyOf(maxOf(out[it].size * 2, (center + size / 2).toInt())) }

      val isHeard = notes(bits, mappings[mode.mapping], size / 2, notes, curves)
      for (channel in 0 until channels) {
        if (!isHeard[channel]) continue
        val x = notes[channel]; val curve = curves[channel]
        val wave = spectra[kind].back(DoubleArray(size / 2) { x[it] * curve[it] })
        val to = out[channel]
        val rise = slopes[if (left == sizes[1]) 1 else 0]; val fall = slopes[if (right == sizes[1]) 1 else 0]
        val start = size / 4 - left / 4; val end = size * 3 / 4 + right / 4
        val base = (center - size / 2).toInt()
        for (k in maxOf(start, -base) until end) {
          val up = k - start; val down = end - 1 - k
          to[base + k] += (wave[k] * (if (up < rise.size) rise[up] else 1.0) * (if (down < fall.size) fall[down] else 1.0)).toFloat()
        }
      }
    }
    val length = if (packets.length in 0..center) packets.length else center
    if (length == 0L) throw Unreadable("it has no sound")
    return Heard(rate, Array(channels) { out[it].copyOf(length.toInt()) })
  }

  /** The strength of each note of each channel, still apart from the curve of how loud they are. */
  private fun notes(bits: Reader, mapping: Mapping, size: Int, notes: Array<DoubleArray>, curves: Array<DoubleArray>): BooleanArray {
    val isHeard = BooleanArray(channels)
    for (channel in 0 until channels) {
      notes[channel].fill(0.0)
      isHeard[channel] = try { floors[mapping.floors[mapping.mux[channel]]].read(bits, books, size, curves[channel]) } catch (_: Ended) { false }
    }
    val isRead = isHeard.copyOf()
    for (i in mapping.loud.indices) if (isRead[mapping.loud[i]] || isRead[mapping.side[i]]) { isRead[mapping.loud[i]] = true; isRead[mapping.side[i]] = true }
    try {
      for (part in mapping.residues.indices) {
        val mine = (0 until channels).filter { mapping.mux[it] == part }
        if (mine.isNotEmpty()) residues[mapping.residues[part]].read(bits, books, size, Array(mine.size) { notes[mine[it]] }, BooleanArray(mine.size) { isRead[mine[it]] })
      }
    } catch (_: Ended) {
      // What came until here is what there is to play.
    }
    for (i in mapping.loud.indices.reversed()) {
      val a = notes[mapping.loud[i]]; val b = notes[mapping.side[i]]
      for (k in 0 until size) {
        val m = a[k]; val s = b[k]
        if (m > 0) { if (s > 0) b[k] = m - s else { b[k] = m; a[k] = m + s } }
        else if (s > 0) b[k] = m + s else { b[k] = m; a[k] = m - s }
      }
    }
    return isHeard
  }

  /** The packet has nothing more. */
  private object Ended : Exception() {
    private fun readResolve(): Any = Ended
    override fun fillInStackTrace(): Throwable = this
  }

  private class Reader(private val bytes: ByteArray) {
    private var at = 0

    fun bit(): Int {
      if (at ushr 3 >= bytes.size) throw Ended
      return bytes[at ushr 3].toInt() ushr (at++ and 7) and 1
    }
    fun flag() = bit() == 1

    fun read(width: Int): Int {
      if (at + width > bytes.size.toLong() * 8) { at = bytes.size * 8; throw Ended }
      var out = 0
      var done = 0
      while (done < width) {
        val inside = at and 7
        val take = minOf(8 - inside, width - done)
        out = out or ((bytes[at ushr 3].toInt() and 255 ushr inside and ((1 shl take) - 1)) shl done)
        at += take
        done += take
      }
      return out
    }

    fun real(): Double {
      val bits = read(32)
      val value = (bits and 0x1fffff).toDouble()
      return (if (bits < 0) -value else value) * 2.0.pow((bits and 0x7fe00000 ushr 21) - 788)
    }

    fun header(type: Int) {
      if (bytes.size < 7 || read(8) != type || "vorbis".any { read(8) != it.code }) throw Unreadable("it is not a Vorbis sound")
    }
  }

  /** A table of codes, the short ones for what comes often. */
  private class Codes(bits: Reader) {
    val size: Int
    val entries: Int
    /** [size] numbers for each entry. Null when the table only gives the entry. */
    val values: FloatArray?
    /** Two places for each fork: another fork when positive, an entry when negative, nothing when 0. */
    private var forks = IntArray(64)
    private var used = 1

    init {
      if (bits.read(24) != 0x564342) broken()
      size = bits.read(16)
      entries = bits.read(24)
      if (entries == 0) broken()
      val lengths = IntArray(entries)
      if (bits.flag()) {
        var length = bits.read(5) + 1
        var at = 0
        while (at < entries) {
          val count = bits.read(width(entries - at))
          if (at + count > entries || length > 32) broken()
          lengths.fill(length++, at, at + count)
          at += count
        }
      } else {
        val isSparse = bits.flag()
        for (i in 0 until entries) if (!isSparse || bits.flag()) lengths[i] = bits.read(5) + 1
      }
      val only = lengths.indices.singleOrNull { lengths[it] > 0 }
      if (only != null) { forks[0] = -only - 1; forks[1] = -only - 1 }
      else place(lengths)

      val kind = bits.read(4)
      values = when (kind) {
        0 -> null
        1, 2 -> {
          if (size == 0) broken()
          val least = bits.real(); val step = bits.real()
          val width = bits.read(4) + 1
          val adds = bits.flag()
          val count = if (kind == 1) root(entries, size) else entries * size
          val numbers = IntArray(count) { bits.read(width) }
          FloatArray(entries * size).also { out ->
            for (entry in 0 until entries) {
              var last = 0.0
              var share = 1L
              for (i in 0 until size) {
                val number = numbers[if (kind == 1) (entry / share % count).toInt() else entry * size + i]
                val value = number * step + least + last
                if (adds) last = value
                out[entry * size + i] = value.toFloat()
                share *= count
              }
            }
          }
        }
        else -> broken()
      }
    }

    /** Puts the entries in the tree, each in the first free place of its depth. [free] is that place for each depth. */
    private fun place(lengths: IntArray) {
      val free = LongArray(33)
      for (entry in lengths.indices) {
        val length = lengths[entry]
        if (length == 0) continue
        var code = free[length]
        if (code ushr length != 0L) broken()
        put(code, length, entry)
        var at = length
        while (at > 0) {
          if (free[at] and 1L != 0L) {
            if (at == 1) free[1]++ else free[at] = free[at - 1] shl 1
            break
          }
          free[at]++
          at--
        }
        for (longer in length + 1..32) {
          if (free[longer] ushr 1 != code) break
          code = free[longer]
          free[longer] = free[longer - 1] shl 1
        }
      }
    }

    private fun put(code: Long, length: Int, entry: Int) {
      var fork = 0
      for (bit in length - 1 downTo 1) {
        val at = fork * 2 + (code ushr bit and 1).toInt()
        if (forks[at] < 0) broken()
        if (forks[at] == 0) {
          if (used * 2 + 2 > forks.size) forks = forks.copyOf(forks.size * 2)
          forks[at] = used++
        }
        fork = forks[at]
      }
      val at = fork * 2 + (code and 1).toInt()
      if (forks[at] != 0) broken()
      forks[at] = -entry - 1
    }

    /** The largest number that still fits [size] times in [entries]. */
    private fun root(entries: Int, size: Int): Int {
      var out = 1
      while (true) {
        var all = 1L
        for (i in 0 until size) { all *= out + 1; if (all > entries) return out }
        out++
      }
    }

    fun read(bits: Reader): Int {
      var fork = 0
      while (true) {
        val next = forks[fork * 2 + bits.bit()]
        if (next < 0) return -next - 1
        if (next == 0) throw Ended
        fork = next
      }
    }
  }

  /** How loud each note is: a line through some points. */
  private class Curve(bits: Reader, books: Int) {
    private val parts = IntArray(bits.read(5)) { bits.read(4) }
    private val kinds = Array((parts.maxOrNull() ?: -1) + 1) { Kind(bits, books) }
    private val step = bits.read(2) + 1
    private val places: IntArray
    private val order: IntArray
    private val low: IntArray
    private val high: IntArray
    private val top = intArrayOf(256, 128, 86, 64)[step - 1]

    private class Kind(bits: Reader, books: Int) {
      val size = bits.read(3) + 1
      val width = bits.read(2)
      val main = if (width > 0) bits.read(8) else 0
      val books = IntArray(1 shl width) { bits.read(8) - 1 }
      init { if (main >= books || this.books.any { it >= books }) broken() }
    }

    init {
      val width = bits.read(4)
      places = intArrayOf(0, 1 shl width) + parts.flatMap { part -> List(kinds[part].size) { bits.read(width) } }
      order = places.indices.sortedBy { places[it] }.toIntArray()
      for (i in 1 until order.size) if (places[order[i]] == places[order[i - 1]]) broken()
      low = IntArray(places.size); high = IntArray(places.size)
      for (i in 2 until places.size) {
        var under = 0; var over = 1
        for (k in 0 until i) {
          if (places[k] < places[i] && places[k] > places[under]) under = k
          if (places[k] > places[i] && places[k] < places[over]) over = k
        }
        low[i] = under; high[i] = over
      }
    }

    /** False when there is only silence. */
    fun read(bits: Reader, books: Array<Codes>, size: Int, out: DoubleArray): Boolean {
      if (!bits.flag()) return false
      val y = IntArray(places.size)
      y[0] = bits.read(width(top - 1)); y[1] = bits.read(width(top - 1))
      var at = 2
      for (part in parts) {
        val kind = kinds[part]
        var choice = if (kind.width > 0) books[kind.main].read(bits) else 0
        repeat(kind.size) {
          val book = kind.books[choice and ((1 shl kind.width) - 1)]
          choice = choice ushr kind.width
          y[at++] = if (book >= 0) books[book].read(bits) else 0
        }
      }
      val isPoint = BooleanArray(places.size)
      isPoint[0] = true; isPoint[1] = true
      for (i in 2 until places.size) {
        val a = low[i]; val b = high[i]
        val guess = point(places[a], y[a], places[b], y[b], places[i])
        val change = y[i]
        if (change == 0) { y[i] = guess; continue }
        val above = top - guess
        val room = minOf(above, guess) * 2
        isPoint[a] = true; isPoint[b] = true; isPoint[i] = true
        y[i] = if (change >= room) if (above > guess) change - guess + guess else guess - change + above - 1
        else if (change and 1 == 1) guess - (change + 1) / 2 else guess + change / 2
      }
      var x = 0
      var last = level(y[0])
      for (k in 1 until order.size) {
        val i = order[k]
        if (!isPoint[i]) continue
        line(x, last, places[i], level(y[i]), size, out)
        x = places[i]; last = level(y[i])
      }
      if (x < size) out.fill(Floor.LEVELS[last], x, size)
      return true
    }

    private fun level(y: Int) = (y * step).coerceIn(0, 255)

    private fun point(x0: Int, y0: Int, x1: Int, y1: Int, x: Int): Int {
      val change = abs(y1 - y0) * (x - x0) / (x1 - x0)
      return if (y1 < y0) y0 - change else y0 + change
    }

    private fun line(x0: Int, y0: Int, x1: Int, y1: Int, size: Int, out: DoubleArray) {
      val wide = x1 - x0; val tall = y1 - y0
      val base = tall / wide
      val rest = abs(tall) - abs(base * wide)
      val turn = if (tall < 0) base - 1 else base + 1
      var y = y0
      var error = 0
      for (x in x0 until minOf(x1, size)) {
        if (x > x0) { error += rest; if (error >= wide) { error -= wide; y += turn } else y += base }
        out[x] = Floor.LEVELS[y.coerceIn(0, 255)]
      }
    }
  }

  private class Residue(bits: Reader, all: Array<Codes>) {
    private val type = bits.read(16)
    private val begin = bits.read(24)
    private val end = bits.read(24)
    private val part = bits.read(24) + 1
    private val kinds = bits.read(6) + 1
    private val main = bits.read(8)
    /** The table of each kind of piece in each of the eight times it is told better. */
    private val books: IntArray

    init {
      if (type > 2 || end < begin || main >= all.size) broken()
      val times = IntArray(kinds) { bits.read(3) or (if (bits.flag()) bits.read(5) shl 3 else 0) }
      books = IntArray(kinds * 8) { if (times[it / 8] ushr (it % 8) and 1 == 1) bits.read(8) else -1 }
      if (books.any { it >= 0 && (it >= all.size || all[it].values == null || part % all[it].size != 0) } || all[main].size == 0) broken()
    }

    fun read(bits: Reader, books: Array<Codes>, size: Int, notes: Array<DoubleArray>, isRead: BooleanArray) {
      if (isRead.none { it }) return
      val width = notes.size
      // Kind 2 is one long row where the channels take turns.
      val rows = if (type == 2) 1 else width
      val whole = if (type == 2) size * width else size
      val from = minOf(begin, whole)
      val count = (minOf(end, whole) - from) / part
      if (count == 0) return
      val main = books[main]
      val choices = Array(rows) { IntArray(count + main.size) }
      for (time in 0 until 8) {
        var at = 0
        while (at < count) {
          if (time == 0) for (row in 0 until rows) if (type == 2 || isRead[row]) {
            var word = main.read(bits)
            for (i in main.size - 1 downTo 0) { choices[row][at + i] = word % kinds; word /= kinds }
          }
          var i = 0
          while (i < main.size && at < count) {
            for (row in 0 until rows) if (type == 2 || isRead[row]) {
              val index = this.books[choices[row][at] * 8 + time]
              if (index >= 0) piece(bits, books[index], from + at * part, notes, row)
            }
            i++; at++
          }
        }
      }
    }

    private fun piece(bits: Reader, book: Codes, start: Int, notes: Array<DoubleArray>, row: Int) {
      val values = book.values!!
      val count = part / book.size
      val width = notes.size
      for (n in 0 until count) {
        val entry = book.read(bits) * book.size
        for (i in 0 until book.size) {
          val value = values[entry + i]
          when (type) {
            0 -> notes[row][start + n + i * count] += value
            1 -> notes[row][start + n * book.size + i] += value
            else -> { val place = start + n * book.size + i; notes[place % width][place / width] += value }
          }
        }
      }
    }
  }

  companion object {
    fun read(bytes: ByteArray, most: Double): Heard = try {
      Vorbis(Packets(bytes)).play(most)
    } catch (_: Ended) {
      broken()
    } catch (_: IndexOutOfBoundsException) {
      broken()
    }

    private fun broken(): Nothing = throw Unreadable("it is broken")
    private fun width(value: Int) = 32 - value.countLeadingZeroBits()
  }
}

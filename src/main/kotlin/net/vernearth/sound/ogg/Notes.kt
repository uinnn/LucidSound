package net.vernearth.sound.ogg

import kotlin.math.abs

/** Writes the numbers of a block in parts. Each part picks the smallest table where its numbers fit. */
internal class Notes(private val notes: Int, private val part: Int, private val shared: Tables) {
  /** Short and long blocks may use the same tables: each table costs room in the file, and a short sound has little to pay for it. */
  class Tables {
    val names = Book(KINDS * KINDS, dims = 2)
    val tables = arrayOf(Book(81, 4, 1), Book(25, 2, 2), Book(81, 2, 4), Book(225, 2, 7), Book(31, 1, 15), Book(31, 1, 15, 31), Book(31, 1, 15, 961))
    /** Only the ones that this sound needs. */
    val books: List<Book> get() = listOf(names) + tables.filter { it.isUsed }
  }
  private val names get() = shared.names
  private val tables get() = shared.tables
  private val seen = BooleanArray(KINDS)

  /** Which tables each kind of part uses, one after the other: the first ones with big steps. */
  private val passes = arrayOf(intArrayOf(), intArrayOf(0), intArrayOf(1), intArrayOf(2), intArrayOf(3), intArrayOf(4), intArrayOf(5, 4), intArrayOf(6, 5, 4))

  private fun kind(numbers: IntArray, start: Int): Int {
    var most = 0
    for (k in start until start + part) most = maxOf(most, abs(numbers[k]))
    return when { most == 0 -> 0; most == 1 -> 1; most == 2 -> 2; most <= 4 -> 3; most <= 7 -> 4; most <= 15 -> 5; most <= 480 -> 6; else -> 7 }
  }

  private inline fun each(numbers: IntArray, use: (Book, Int) -> Unit) {
    val parts = notes / part
    val kinds = IntArray(parts) { kind(numbers, it * part).also { kind -> seen[kind] = true } }
    val left = numbers.copyOf()
    for (pass in 0..2) for (i in 0 until parts) {
      if (pass == 0 && i % 2 == 0) use(names, kinds[i] * KINDS + kinds[i + 1])
      val book = tables[passes[kinds[i]].getOrElse(pass) { continue }]
      for (k in i * part until (i + 1) * part step book.dims) {
        var entry = 0
        for (d in book.dims - 1 downTo 0) {
          val number = left[k + d]
          val steps = if (book.step == 1) number else (number + (if (number < 0) -book.step / 2 else book.step / 2)) / book.step
          left[k + d] -= steps * book.step
          entry = entry * (book.span * 2 + 1) + steps + book.span
        }
        use(book, entry)
      }
    }
  }

  fun count(numbers: IntArray) = each(numbers) { book, entry -> book.count(entry) }
  fun put(bits: Bits, numbers: IntArray) = each(numbers) { book, entry -> book.put(bits, entry) }

  fun write(bits: Bits, all: List<Book>) {
    bits.put(1, 16)
    bits.put(0, 24)
    bits.put(notes, 24)
    bits.put(part - 1, 24)
    bits.put(KINDS - 1, 6)
    bits.put(all.indexOf(names), 8)
    val needed = passes.mapIndexed { kind, tables -> if (seen[kind]) tables else intArrayOf() }
    for (kind in needed) { bits.put((1 shl kind.size) - 1, 3); bits.flag(false) }
    for (kind in needed) for (table in kind) bits.put(all.indexOf(tables[table]), 8)
  }

  companion object {
    private const val KINDS = 8
    /** The biggest number that the three tables reach together. */
    const val MOST = 15 * 961 + 15 * 31 + 15
  }
}

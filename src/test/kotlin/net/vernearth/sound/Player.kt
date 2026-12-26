package net.vernearth.sound

import com.jcraft.jogg.Packet
import com.jcraft.jogg.Page
import com.jcraft.jogg.StreamState
import com.jcraft.jogg.SyncState
import com.jcraft.jorbis.Block
import com.jcraft.jorbis.Comment
import com.jcraft.jorbis.DspState
import com.jcraft.jorbis.Info

/** Reads an .ogg with JOrbis, the reader of the game, and complains of everything that is wrong. */
class Player(bytes: ByteArray) {
  var rate = 0
  var channels = 0
  val samples: FloatArray

  init {
    val sync = SyncState().apply { init() }
    sync.buffer(bytes.size).let { at -> bytes.copyInto(sync.data, at) }
    sync.wrote(bytes.size)
    val page = Page(); val packet = Packet(); val stream = StreamState(); val info = Info().apply { init() }; val comment = Comment().apply { init() }
    val dsp = DspState(); var block: Block? = null
    var count = 0
    var out = FloatArray(1 shl 16)
    var size = 0
    var ended = false
    while (true) {
      val found = sync.pageout(page)
      check(found >= 0) { "a page is broken" }
      if (found == 0) break
      if (count == 0) stream.init(page.serialno())
      check(stream.pagein(page) == 0) { "a page does not follow the other" }
      if (page.eos() != 0) ended = true
      while (true) {
        val got = stream.packetout(packet)
        check(got >= 0) { "a packet was lost" }
        if (got == 0) break
        if (count++ < 3) {
          check(info.synthesis_headerin(comment, packet) == 0) { "header $count is wrong" }
          if (count == 3) { check(dsp.synthesis_init(info) == 0); block = Block(dsp); rate = info.rate; channels = info.channels }
          continue
        }
        check(block!!.synthesis(packet) == 0) { "packet $count is wrong" }
        dsp.synthesis_blockin(block)
        val pcm = arrayOfNulls<Array<FloatArray>>(1)
        val index = IntArray(info.channels)
        while (true) {
          val ready = dsp.synthesis_pcmout(pcm, index)
          if (ready <= 0) break
          if (size + ready > out.size) out = out.copyOf((size + ready) * 2)
          pcm[0]!![0].copyInto(out, size, index[0], index[0] + ready)
          size += ready
          dsp.synthesis_read(ready)
        }
      }
    }
    check(ended) { "the end is not marked" }
    samples = out.copyOf(size)
  }
}

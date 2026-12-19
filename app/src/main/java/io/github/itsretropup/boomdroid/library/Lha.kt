package io.github.itsretropup.boomdroid.library

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/**
 * WHY THIS FILE EXISTS (milestone G2)
 *
 * Quake's official shareware (quake106.zip) keeps its game file inside resource.1, an "LHA"
 * archive: a 1990s format, popular in Japan and with DOS games, that Android can't open by
 * itself. This is a small reader for it, just enough to take PAK0.PAK out.
 *
 * resource.1 is a "self-extractor": a little DOS program with the archive glued on after it.
 * So we search for the first file header (the text "-lh5-" or "-lh0-") instead of starting at
 * the beginning.
 *
 * How LHA squeezes files ("-lh5-"), in short:
 *  - It replaces repeated text with "go back N bytes and copy M bytes" (the same idea as zip).
 *  - It writes the letters and the copy instructions with Huffman codes: short codes for common
 *    values, long ones for rare values. Each block of the file starts with the code tables.
 * The decoder below follows the original LHA source (Haruhiko Okumura's "ar002", public
 * domain), with the same names, so it can be checked against it line by line.
 */
object Lha {

    /** One file in the archive: its name (folders joined with '/'), where its data starts, and how big it is. */
    data class Entry(val name: String, val method: String, val dataOffset: Long, val packedSize: Long, val size: Long)

    /** Every file in [archive], found by walking from one header to the next. */
    fun list(archive: File): List<Entry> = RandomAccessFile(archive, "r").use { raf ->
        val entries = mutableListOf<Entry>()
        var pos = findFirstHeader(raf) ?: return emptyList()
        while (pos < raf.length()) {
            val entry = readHeader(raf, pos) ?: break
            entries += entry.first
            pos = entry.second
        }
        entries
    }

    /** Unpacks [entry] from [archive] into [to]. Only "-lh5-" (squeezed) and "-lh0-" (stored) are needed for Quake. */
    fun extract(archive: File, entry: Entry, to: File) {
        val packed = ByteArray(entry.packedSize.toInt())
        RandomAccessFile(archive, "r").use { raf ->
            raf.seek(entry.dataOffset)
            raf.readFully(packed)
        }
        val bytes = when (entry.method) {
            "-lh0-" -> packed
            "-lh5-" -> Lh5Decoder(packed, entry.size.toInt()).decode()
            else -> throw IOException("BoomDroid can't unpack ${entry.method} files")
        }
        to.parentFile?.mkdirs()
        to.writeBytes(bytes)
    }

    // --- Headers --------------------------------------------------------------------------

    /** Where the first header starts: two bytes before the first "-lh?-". */
    private fun findFirstHeader(raf: RandomAccessFile): Long? {
        val buffer = ByteArray(minOf(raf.length(), 1L shl 20).toInt())   // the DOS stub is small
        raf.seek(0)
        raf.readFully(buffer)
        for (i in 2 until buffer.size - 5) {
            if (buffer[i] == '-'.code.toByte() && buffer[i + 1] == 'l'.code.toByte() && buffer[i + 2] == 'h'.code.toByte() &&
                buffer[i + 4] == '-'.code.toByte() && (buffer[i + 3] == '5'.code.toByte() || buffer[i + 3] == '0'.code.toByte())
            ) return (i - 2).toLong()
        }
        return null
    }

    private fun u16(b: ByteArray, at: Int) = (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8)
    private fun u32(b: ByteArray, at: Int) = u16(b, at).toLong() or (u16(b, at + 2).toLong() shl 16)

    /**
     * Reads the header at [pos]. Returns the entry and where the next header starts, or null at
     * the end (a header size of 0 marks the end of the archive).
     *
     * LHA has three header layouts ("levels" 0, 1 and 2). They all keep the method at bytes
     * 2-6, the sizes at 7-14, and the level at byte 20.
     */
    private fun readHeader(raf: RandomAccessFile, pos: Long): Pair<Entry, Long>? {
        if (pos + 22 > raf.length()) return null
        val head = ByteArray(minOf(4096L, raf.length() - pos).toInt())
        raf.seek(pos)
        raf.readFully(head)
        if (head[0].toInt() == 0) return null
        val method = String(head, 2, 5, Charsets.ISO_8859_1)
        if (!method.startsWith("-l")) return null
        var packed = u32(head, 7)
        val size = u32(head, 11)
        val level = head[20].toInt() and 0xFF
        var name: String
        var dir = ""
        val dataOffset: Long
        when (level) {
            0, 1 -> {
                val headerSize = (head[0].toInt() and 0xFF) + 2
                val nameLength = head[21].toInt() and 0xFF
                name = String(head, 22, nameLength, Charsets.ISO_8859_1)
                var at = headerSize
                if (level == 1) {
                    // Level 1: "extended headers" follow, each starting with its own size.
                    // Their bytes are counted in the packed size, so we take them off again.
                    var next = u16(head, headerSize - 2)
                    while (next != 0) {
                        val ext = ByteArray(next)
                        raf.seek(pos + at)
                        raf.readFully(ext)
                        when (ext[0].toInt() and 0xFF) {
                            0x01 -> name = String(ext, 1, next - 3, Charsets.ISO_8859_1)
                            0x02 -> dir = String(ext, 1, next - 3, Charsets.ISO_8859_1)
                        }
                        packed -= next
                        at += next
                        next = u16(ext, next - 2)
                    }
                }
                dataOffset = pos + at
            }
            2 -> {
                val headerSize = u16(head, 0)
                name = ""
                var at = 24
                var next = u16(head, at)
                at += 2
                while (next != 0 && at + next <= headerSize) {
                    when (head[at].toInt() and 0xFF) {
                        0x01 -> name = String(head, at + 1, next - 3, Charsets.ISO_8859_1)
                        0x02 -> dir = String(head, at + 1, next - 3, Charsets.ISO_8859_1)
                    }
                    val following = u16(head, at + next - 2)
                    at += next
                    next = following
                }
                dataOffset = pos + headerSize
            }
            else -> return null
        }
        // Folder parts are separated by 0xFF (level 1 and 2) or a backslash (DOS level 0).
        val full = (if (dir.isEmpty()) name else "$dir/$name")
            .replace('\u00FF', '/').replace('\\', '/').replace(Regex("/+"), "/").trimStart('/')
        return Entry(full, method, dataOffset, packed, size) to (dataOffset + packed)
    }

    // --- The -lh5- decoder (after ar002) -------------------------------------------------

    private class Lh5Decoder(private val input: ByteArray, private val size: Int) {
        private val nc = 510            // 256 letters + 256 lengths + 2 - 3
        private val np = 14             // 13-bit window (8 KB) + 1
        private val nt = 19
        private val pbit = 4
        private val tbit = 5
        private val cbit = 9

        private val left = IntArray(2 * nc - 1)
        private val right = IntArray(2 * nc - 1)
        private val cLen = IntArray(nc)
        private val cTable = IntArray(4096)
        private val ptLen = IntArray(nt.coerceAtLeast(np))
        private val ptTable = IntArray(256)

        private var inPos = 0
        private var bitbuf = 0          // the next 16 bits of input, as an unsigned 16-bit number
        private var subbitbuf = 0
        private var bitcount = 0

        private fun nextByte(): Int = if (inPos < input.size) input[inPos++].toInt() and 0xFF else 0

        /** Moves [n] bits out of the 16-bit window and pulls new ones in behind them. */
        private fun fillbuf(n0: Int) {
            var n = n0
            bitbuf = (bitbuf shl n) and 0xFFFF
            while (n > bitcount) {
                n -= bitcount
                bitbuf = bitbuf or ((subbitbuf shl n) and 0xFFFF)
                subbitbuf = nextByte()
                bitcount = 8
            }
            bitcount -= n
            bitbuf = bitbuf or (subbitbuf ushr bitcount)
        }

        private fun getbits(n: Int): Int {
            if (n == 0) return 0
            val x = bitbuf ushr (16 - n)
            fillbuf(n)
            return x
        }

        /** Builds a lookup table for Huffman codes of [bitlen], up to [tablebits] long; longer ones go in a small tree. */
        private fun makeTable(nchar: Int, bitlen: IntArray, tablebits: Int, table: IntArray) {
            val count = IntArray(17)
            val weight = IntArray(17)
            val start = IntArray(18)
            for (i in 0 until nchar) count[bitlen[i]]++
            for (i in 1..16) start[i + 1] = start[i] + (count[i] shl (16 - i))
            if (start[17] != 1 shl 16) throw IOException("Broken LHA data")
            val jutbits = 16 - tablebits
            for (i in 1..tablebits) {
                start[i] = start[i] ushr jutbits
                weight[i] = 1 shl (tablebits - i)
            }
            for (i in tablebits + 1..16) weight[i] = 1 shl (16 - i)
            var i = start[tablebits + 1] ushr jutbits
            val k0 = 1 shl tablebits
            if (i != k0) while (i != k0) table[i++] = 0
            var avail = nchar
            val mask = 1 shl (15 - tablebits)
            for (ch in 0 until nchar) {
                val len = bitlen[ch]
                if (len == 0) continue
                val nextcode = start[len] + weight[len]
                if (len <= tablebits) {
                    for (j in start[len] until nextcode) table[j] = ch
                } else {
                    // Walk (and grow) the tree under this table slot, one bit at a time.
                    var k = start[len]
                    var where = 0            // 0 = table, 1 = left, 2 = right
                    var index = k ushr jutbits
                    var steps = len - tablebits
                    while (steps != 0) {
                        var node = when (where) { 0 -> table[index]; 1 -> left[index]; else -> right[index] }
                        if (node == 0) {
                            left[avail] = 0; right[avail] = 0
                            node = avail++
                            when (where) { 0 -> table[index] = node; 1 -> left[index] = node; else -> right[index] = node }
                        }
                        where = if (k and mask != 0) 2 else 1
                        index = node
                        k = k shl 1
                        steps--
                    }
                    when (where) { 0 -> table[index] = ch; 1 -> left[index] = ch; else -> right[index] = ch }
                }
                start[len] = nextcode
            }
        }

        private fun readPtLen(nn: Int, nbit: Int, special: Int) {
            val n = getbits(nbit)
            if (n == 0) {
                val c = getbits(nbit)
                for (i in 0 until nn) ptLen[i] = 0
                for (i in 0 until 256) ptTable[i] = c
                return
            }
            var i = 0
            while (i < n) {
                var c = bitbuf ushr 13
                if (c == 7) {
                    var mask = 1 shl 12
                    while (bitbuf and mask != 0) { mask = mask ushr 1; c++ }
                }
                fillbuf(if (c < 7) 3 else c - 3)
                ptLen[i++] = c
                if (i == special) {
                    var zeros = getbits(2)
                    while (--zeros >= 0) ptLen[i++] = 0
                }
            }
            while (i < nn) ptLen[i++] = 0
            makeTable(nn, ptLen, 8, ptTable)
        }

        private fun readCLen() {
            val n = getbits(cbit)
            if (n == 0) {
                val c = getbits(cbit)
                for (i in 0 until nc) cLen[i] = 0
                for (i in 0 until 4096) cTable[i] = c
                return
            }
            var i = 0
            while (i < n) {
                var c = ptTable[bitbuf ushr 8]
                if (c >= nt) {
                    var mask = 1 shl 7
                    do {
                        c = if (bitbuf and mask != 0) right[c] else left[c]
                        mask = mask ushr 1
                    } while (c >= nt)
                }
                fillbuf(ptLen[c])
                if (c <= 2) {
                    var zeros = when (c) { 0 -> 1; 1 -> getbits(4) + 3; else -> getbits(cbit) + 20 }
                    while (--zeros >= 0) cLen[i++] = 0
                } else {
                    cLen[i++] = c - 2
                }
            }
            while (i < nc) cLen[i++] = 0
            makeTable(nc, cLen, 12, cTable)
        }

        private fun decodeC(): Int {
            var j = cTable[bitbuf ushr 4]
            if (j >= nc) {
                var mask = 1 shl 3
                do {
                    j = if (bitbuf and mask != 0) right[j] else left[j]
                    mask = mask ushr 1
                } while (j >= nc)
            }
            fillbuf(cLen[j])
            return j
        }

        private fun decodeP(): Int {
            var j = ptTable[bitbuf ushr 8]
            if (j >= np) {
                var mask = 1 shl 7
                do {
                    j = if (bitbuf and mask != 0) right[j] else left[j]
                    mask = mask ushr 1
                } while (j >= np)
            }
            fillbuf(ptLen[j])
            if (j != 0) j = (1 shl (j - 1)) + getbits(j - 1)
            return j
        }

        fun decode(): ByteArray {
            val out = ByteArray(size)
            var pos = 0
            var blocksize = 0
            fillbuf(16)
            while (pos < size) {
                if (blocksize == 0) {
                    blocksize = getbits(16)
                    readPtLen(nt, tbit, 3)
                    readCLen()
                    readPtLen(np, pbit, -1)
                }
                blocksize--
                val c = decodeC()
                if (c < 256) {
                    out[pos++] = c.toByte()
                } else {
                    // A copy: "go back p + 1 bytes and copy len bytes" (the copy may overlap itself).
                    val len = c - 256 + 3
                    val from = pos - decodeP() - 1
                    if (from < 0) throw IOException("Broken LHA data")
                    for (m in 0 until len) {
                        if (pos >= size) break
                        out[pos] = out[from + m]
                        pos++
                    }
                }
            }
            return out
        }
    }
}

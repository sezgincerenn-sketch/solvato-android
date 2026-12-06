// Küçük, anahtar sırasını koruyan JSON okuyucu/yazıcı. Web'deki JS nesneleri anahtarları ekleme sırasıyla tutar ve bu
// sıra ekranda görünür (ör. eşit yüzdeli zorlandığın notalar). İstatistikler (AppStats) bu tiple okunup yazılır; çıktı
// JSON.stringify ile aynı biçimde. iOS karşılığı Logic/JSON.swift. `core` dış kitaplık kullanmaz.
package com.solvato.core

import kotlin.math.abs

sealed class JSON {
    data object Null : JSON()
    data class Bool(val value: Boolean) : JSON()
    data class Number(val value: Double) : JSON()
    data class Str(val value: String) : JSON()
    data class Arr(val value: List<JSON>) : JSON()
    data class Obj(val value: OrderedMap<JSON>) : JSON()

    // Okuma kolaylıkları
    operator fun get(key: String): JSON? = (this as? Obj)?.value?.get(key)
    val int: Int? get() = (this as? Number)?.value?.let { n ->
        val r = swiftRound(n)
        if (r.isFinite() && r >= Int.MIN_VALUE && r <= Int.MAX_VALUE) r.toInt() else null
    }
    val long: Long? get() = (this as? Number)?.value?.let { n ->
        val r = swiftRound(n)
        if (r.isFinite() && abs(r) < 9.2e18) r.toLong() else null
    }
    val double: Double? get() = (this as? Number)?.value
    val string: String? get() = (this as? Str)?.value
    val bool: Boolean? get() = (this as? Bool)?.value
    val array: List<JSON>? get() = (this as? Arr)?.value
    val obj: OrderedMap<JSON>? get() = (this as? Obj)?.value
    val isNull: Boolean get() = this == Null

    /** Anahtar sırasına bakmadan eşitlik (testlerde) */
    fun sameValue(other: JSON): Boolean = when {
        this is Obj && other is Obj -> value.size == other.value.size &&
            value.keys.all { k -> other.value[k]?.let { value[k]!!.sameValue(it) } ?: false }
        this is Arr && other is Arr -> value.size == other.value.size &&
            value.zip(other.value).all { (a, b) -> a.sameValue(b) }
        else -> this == other
    }

    /** JSON.stringify biçimi: boşluksuz */
    val serialized: String get() = StringBuilder().also { write(it) }.toString()

    private fun write(s: StringBuilder) {
        when (this) {
            Null -> s.append("null")
            is Bool -> s.append(if (value) "true" else "false")
            is Number -> {
                val n = value
                if (n.isFinite() && n == swiftRound(n) && abs(n) < 1e15) s.append(n.toLong()) else s.append(swiftDouble(n))
            }
            is Str -> quote(value, s)
            is Arr -> {
                s.append('[')
                value.forEachIndexed { k, v -> if (k > 0) s.append(','); v.write(s) }
                s.append(']')
            }
            is Obj -> {
                s.append('{')
                value.entries.forEachIndexed { k, e ->
                    if (k > 0) s.append(',')
                    quote(e.first, s)
                    s.append(':')
                    e.second.write(s)
                }
                s.append('}')
            }
        }
    }

    class ParseError(val offset: Int) : Exception("JSON okunamadı: $offset")

    companion object {
        fun of(n: Int): JSON = Number(n.toDouble())
        fun of(n: Long): JSON = Number(n.toDouble())
        fun of(n: Double): JSON = Number(n)
        fun of(s: String): JSON = Str(s)
        fun of(b: Boolean): JSON = Bool(b)
        fun obj(vararg pairs: Pair<String, JSON>): JSON = Obj(OrderedMap(pairs.toList()))

        fun parse(text: String): JSON = parse(text.toByteArray(Charsets.UTF_8))

        fun parse(data: ByteArray): JSON {
            val p = Parser(data)
            p.skipSpace()
            val v = p.value()
            p.skipSpace()
            if (p.i != p.bytes.size) throw ParseError(p.i)
            return v
        }

        fun parseOrNull(text: String?): JSON? = text?.let { runCatching { parse(it) }.getOrNull() }

        private fun quote(str: String, s: StringBuilder) {
            s.append('"')
            var i = 0
            while (i < str.length) {
                val cp = str.codePointAt(i)
                when (cp) {
                    '"'.code -> s.append("\\\"")
                    '\\'.code -> s.append("\\\\")
                    '\n'.code -> s.append("\\n")
                    '\r'.code -> s.append("\\r")
                    '\t'.code -> s.append("\\t")
                    0x08 -> s.append("\\b")
                    0x0C -> s.append("\\f")
                    else -> if (cp < 0x20) s.append("\\u%04x".format(cp)) else s.appendCodePoint(cp)
                }
                i += Character.charCount(cp)
            }
            s.append('"')
        }
    }

    private class Parser(val bytes: ByteArray) {
        var i = 0
        private fun b(k: Int): Int = bytes[k].toInt() and 0xFF

        fun skipSpace() {
            while (i < bytes.size && b(i).let { it == 0x20 || it == 0x09 || it == 0x0A || it == 0x0D }) i += 1
        }

        fun expect(s: String) {
            for (c in s) {
                if (i >= bytes.size || b(i) != c.code) throw ParseError(i)
                i += 1
            }
        }

        fun value(): JSON {
            if (i >= bytes.size) throw ParseError(i)
            when (b(i).toChar()) {
                '{' -> {
                    i += 1
                    val o = OrderedMap<JSON>()
                    skipSpace()
                    if (i < bytes.size && b(i) == '}'.code) { i += 1; return Obj(o) }
                    while (true) {
                        skipSpace()
                        val k = (value() as? Str)?.value ?: throw ParseError(i)
                        skipSpace(); expect(":"); skipSpace()
                        o[k] = value()
                        skipSpace()
                        if (i >= bytes.size) throw ParseError(i)
                        if (b(i) == ','.code) { i += 1; continue }
                        expect("}")
                        return Obj(o)
                    }
                }
                '[' -> {
                    i += 1
                    val a = mutableListOf<JSON>()
                    skipSpace()
                    if (i < bytes.size && b(i) == ']'.code) { i += 1; return Arr(a) }
                    while (true) {
                        skipSpace()
                        a.add(value())
                        skipSpace()
                        if (i >= bytes.size) throw ParseError(i)
                        if (b(i) == ','.code) { i += 1; continue }
                        expect("]")
                        return Arr(a)
                    }
                }
                '"' -> return Str(string())
                't' -> { expect("true"); return Bool(true) }
                'f' -> { expect("false"); return Bool(false) }
                'n' -> { expect("null"); return Null }
                else -> {
                    val start = i
                    while (i < bytes.size && "+-0123456789.eE".indexOf(b(i).toChar()) >= 0) i += 1
                    val s = String(bytes, start, i - start, Charsets.UTF_8)
                    val n = s.toDoubleOrNull() ?: throw ParseError(start)
                    return Number(n)
                }
            }
        }

        fun string(): String {
            i += 1
            val out = java.io.ByteArrayOutputStream()
            val units = StringBuilder()
            fun flushUnits() {
                if (units.isNotEmpty()) {
                    // Eşi olmayan vekil (surrogate) U+FFFD olur (Swift String(decoding:) gibi)
                    out.write(units.toString().toByteArray(Charsets.UTF_8))
                    units.setLength(0)
                }
            }
            while (i < bytes.size) {
                val c = b(i)
                if (c == '"'.code) {
                    i += 1
                    flushUnits()
                    return String(out.toByteArray(), Charsets.UTF_8)
                }
                if (c == '\\'.code) {
                    i += 1
                    if (i >= bytes.size) break
                    val e = b(i)
                    i += 1
                    if (e == 'u'.code) {
                        if (i + 4 > bytes.size) throw ParseError(i)
                        val u = String(bytes, i, 4, Charsets.UTF_8).toIntOrNull(16) ?: throw ParseError(i)
                        i += 4
                        units.append(u.toChar())
                        continue
                    }
                    flushUnits()
                    out.write(
                        when (e.toChar()) {
                            'n' -> 0x0A; 't' -> 0x09; 'r' -> 0x0D; 'b' -> 0x08; 'f' -> 0x0C
                            else -> e // \" \\ \/
                        },
                    )
                    continue
                }
                flushUnits()
                out.write(c)
                i += 1
            }
            throw ParseError(i)
        }
    }
}

/** Sıralı sözlük: yeni anahtar sona eklenir; var olanın yeri değişmez (JS nesnesi gibi). null atamak siler. */
class OrderedMap<V>() {
    private val storage = LinkedHashMap<String, V>()

    constructor(pairs: List<Pair<String, V>>) : this() { for ((k, v) in pairs) this[k] = v }

    val keys: List<String> get() = storage.keys.toList()
    val size: Int get() = storage.size
    val count: Int get() = storage.size
    val isEmpty: Boolean get() = storage.isEmpty()
    val values: List<V> get() = storage.values.toList()
    val entries: List<Pair<String, V>> get() = storage.entries.map { it.key to it.value }

    operator fun get(key: String): V? = storage[key]
    operator fun set(key: String, value: V?) {
        if (value == null) storage.remove(key) else storage[key] = value // LinkedHashMap: var olanın yeri değişmez
    }
    fun containsKey(key: String) = storage.containsKey(key)

    fun <T> mapValues(f: (V) -> T): OrderedMap<T> = OrderedMap<T>().also { o -> for ((k, v) in storage) o[k] = f(v) }

    /** Swift'teki değer kopyası (struct) karşılığı: aynı içerik, ayrı sözlük */
    fun copy(): OrderedMap<V> = OrderedMap(entries)

    override fun equals(other: Any?): Boolean =
        other is OrderedMap<*> && keys == other.keys && storage == other.storageView()
    private fun storageView(): Map<String, V> = storage
    override fun hashCode(): Int = storage.hashCode()
    override fun toString(): String = storage.toString()
}

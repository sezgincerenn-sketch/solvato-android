// Mantık kuralları React'la aynı mı: soru bankası ve seviyeler (K-01, K-02), ünvan (K-06), yıldız (K-09), dönemler
// (K-14), zorlandığın notalar (K-12). Girdi/çıktılar Fixtures/altin'de. iOS: LogicTests.swift.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals

class LogicTest {
    @Test fun questionBankAndLevels() {
        val g = Golden.load("soru-bankasi")
        assertEquals(701, QuestionBank.all.size)
        assertEquals(g["count"]?.int, QuestionBank.all.size)
        assertEquals(701, QuestionBank.all.map { it.id }.toSet().size, "kimlikler tekil")
        val levels = g["levels"]!!.obj!!
        val dist = IntArray(4)
        for (q in QuestionBank.all) {
            val lv = QuestionBank.level(q)
            dist[lv] += 1
            assertEquals(levels[q.id.toString()]?.int, lv, "soru ${q.id} seviyesi")
        }
        assertEquals(listOf(0, 362, 155, 184), dist.toList())
        val cats = QuestionBank.all.groupingBy { it.category }.eachCount()
        assertEquals(564, cats[QuestionCategory.noteIdentification])
        assertEquals(60, QuestionBank.all.count { it.accidental != null })
        assertEquals(70, cats[QuestionCategory.rhythm])
        assertEquals(34, cats[QuestionCategory.musicalTerms])
        assertEquals(33, cats[QuestionCategory.writing])
    }

    @Test fun ranks() {
        for (row in Golden.load("unvan").array!!) {
            val xp = row["xp"]!!.int!!
            val r = Ranks.from(xp)
            assertEquals(row["rank"]?.int, r.rank, "xp $xp")
            assertEquals(row["label"]?.string, r.label, "xp $xp")
            assertEquals(row["nextLabel"]?.string, r.nextLabel, "xp $xp")
            assertEquals(row["nextAt"]?.int, r.nextAt, "xp $xp")
            assertEquals(row["toNext"]?.int, r.toNext, "xp $xp")
            assertEquals(row["pct"]?.int, r.pct, "xp $xp")
        }
    }

    @Test fun stars() {
        val g = Golden.load("yildiz")
        for (row in g["rows"]!!.array!!) {
            val c = row["correct"]!!.int!!
            val t = row["total"]!!.int!!
            assertEquals(row["stars"]?.int, Stars.forRound(c, t), "$c/$t")
        }
        val hints = g["hints"]!!.array!!
        for (s in 0..3) assertEquals(hints[s].string, Stars.nextHint(s))
    }

    @Test fun periods() {
        val clock = Golden.clock("Europe/Istanbul")
        for (row in Golden.load("donem").array!!) {
            val now = dateFromMs(row["now"]!!.long!!)
            val kind = Period.valueOf(row["period"]!!.string!!)
            val offset = row["offset"]!!.int!!
            val r = clock.periodRange(kind, offset, now)
            val label = "${clock.dayKey(now)} $kind $offset"
            assertEquals(row["from"]?.string, clock.dayKey(r.from), label)
            assertEquals(row["to"]?.string, clock.dayKey(r.to), label)
            assertEquals(row["days"]?.int, clock.eachDay(r.from, r.to).size, label)
        }
    }

    @Test fun weakNotes() {
        val g = Golden.load("zayif-notalar")
        for ((i, row) in g["rows"]!!.array!!.withIndex()) {
            val stats = AppStats()
            for ((k, v) in row["noteStats"]!!.obj!!.entries) stats.noteStats[k] = Tally(v["correct"]!!.int!!, v["total"]!!.int!!)
            for ((limit, key) in listOf(6 to "six", 4 to "four")) {
                val mine = WeakNotes.list(stats, limit)
                val web = row[key]!!.array!!
                assertEquals(web.size, mine.size, "örnek $i $key")
                for ((m, w) in mine.zip(web)) {
                    assertEquals(w["key"]?.string, m.key, "örnek $i")
                    assertEquals(w["note"]?.string, m.note, "örnek $i ${m.key}")
                    assertEquals(w["clef"]?.string, m.clef.rawValue)
                    assertEquals(w["pct"]?.int, m.pct)
                    assertEquals(w["total"]?.int, m.total)
                    assertEquals(w["noteY"]?.int, m.noteY)
                    assertEquals(w["ledgerLines"]?.ints, m.ledgerLines)
                    assertEquals(w["accidental"]?.string, m.accidental?.rawValue)
                }
            }
        }
    }
}

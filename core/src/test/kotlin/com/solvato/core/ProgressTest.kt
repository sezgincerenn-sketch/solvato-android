// Tur sonu kuralları React'la aynı mı: seri ve günlük hedef (K-07), istatistik güncellemesi (K-08), yıldız rekoru
// (K-09), kutlama (K-10), seviye atlama (K-04). Senaryolar iki saat diliminde (biri yaz saatli). iOS: ProgressTests.swift.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProgressTest {
    @Test fun streakScenariosIstanbul() = runScenarios("seri-Europe-Istanbul", "Europe/Istanbul")
    @Test fun streakScenariosNewYork() = runScenarios("seri-America-New_York", "America/New_York")

    private fun results(j: JSON): List<SessionResult> = j.array!!.map { r ->
        SessionResult(
            r["questionId"]!!.int!!, QuestionCategory.from(r["category"]!!.string)!!, Clef.from(r["clef"]?.string), r["correct"]!!.bool!!,
            r["timeMs"]!!.int!!, r["hasLedger"]?.bool, r["noteY"]?.int, Accidental.from(r["accidental"]?.string),
        )
    }

    private fun runScenarios(file: String, tz: String) {
        val g = Golden.load(file)
        assertEquals(tz, g["tz"]?.string)
        for (sc in g["scenarios"]!!.array!!) {
            val name = sc["name"]!!.string!!
            val settings = Settings()
            settings.dailyGoal = sc["goal"]!!.int!!
            settings.level = sc["level"]!!.int!!
            var stats = AppStats()
            for ((i, step) in sc["steps"]!!.array!!.withIndex()) {
                val label = "$name adım $i"
                val now = Golden.now(step["now"]!!.long!!, tz)
                val before = step["settingsBefore"]!!
                assertEquals(before["level"]?.int, settings.level, label)
                assertEquals(before["levelProgress"]?.get("n")?.int, settings.levelProgress.n, label)
                val round = step["round"]!!
                val out = if (round["kind"]?.string == "quiz") {
                    Progress.completeQuiz(
                        stats, settings, results(round["results"]!!), FilterCategory.from(round["category"]!!.string)!!,
                        round["label"]?.string, GameCategory.from(round["game"]?.string), now,
                    )
                } else {
                    Progress.completeSpecial(
                        stats, settings, SpecialRound.valueOf(round["special"]!!.string!!), round["correct"]!!.array!!.map { it.bool!! }, now,
                    )
                }
                stats = out.stats
                val after = step["settingsAfter"]!!
                assertEquals(after["level"]?.int, settings.level, label)
                assertEquals(after["levelProgress"]?.get("n")?.int, settings.levelProgress.n, label)
                assertEquals(after["levelProgress"]?.get("c")?.int, settings.levelProgress.c, label)
                assertEquals(step["points"]?.int, out.points, label)
                assertEquals(step["stars"]?.int, out.stars, label)
                assertEquals(step["best"]?.int, out.previousBest, label)
                assertEquals(step["streak"]?.int, stats.streak, label)
                assertEquals(step["lastPlayDate"]?.string, stats.lastPlayDate, label)
                assertEquals(step["totalPoints"]?.int, stats.totalPoints, label)
                assertEquals(step["streakNow"]?.int, Progress.currentStreak(stats, now), label)
                step["streakTomorrow"]?.int?.let { t ->
                    // Web: son turdan 24 ve 48 saat sonra
                    assertEquals(t, Progress.currentStreak(stats, Golden.now(now.ms + 86_400_000, tz)), label)
                    assertEquals(step["streakIn2Days"]?.int, Progress.currentStreak(stats, Golden.now(now.ms + 2 * 86_400_000, tz)), label)
                }
                for (p in step["probe"]?.array ?: emptyList()) {
                    assertEquals(p["streak"]?.int, Progress.currentStreak(stats, Golden.now(p["now"]!!.long!!, tz)), "$label sonra")
                }
                checkCelebration(out.celebration, step["celebration"]!!, label)
                val web = step["stats"]
                if (web != null) {
                    assertNull(Golden.diff(stats.json, web), label)
                    // Ekranda sıra görünen sözlükler: ekleme sırası da aynı olmalı
                    assertEquals(web["noteStats"]?.obj?.keys, stats.noteStats.keys, "$label noteStats sırası")
                    assertEquals(web["dailyTopics"]?.obj?.keys, stats.dailyTopics?.keys, label)
                    for ((k, day) in stats.dailyTopics?.entries ?: emptyList()) {
                        assertEquals(web["dailyTopics"]?.get(k)?.obj?.keys, day.keys, "$label $k konu sırası")
                    }
                    // Kaydedilip yeniden okununca aynı
                    assertEquals(stats, AppStats.from(JSON.parse(stats.json.serialized)), label)
                }
            }
        }
    }

    private fun checkCelebration(c: Celebration?, web: JSON, label: String) {
        if (c == null) {
            assertTrue(web.isNull, "$label: kutlama bekleniyordu")
            return
        }
        assertEquals(web["rankUp"]?.get("rank")?.int, c.rankUp?.rank, label)
        assertEquals(web["rankUp"]?.get("label")?.string, c.rankUp?.label, label)
        assertEquals(web["rankUp"]?.get("nextLabel")?.string, c.rankUp?.nextLabel, label)
        assertEquals(web["goalDone"]?.bool ?: false, c.goalDone, label)
        assertEquals(web["streak"]?.int, c.streak, label)
        assertEquals(web["unlocked"]?.string, c.unlocked, label)
    }

    @Test fun levelProgress() {
        for ((i, row) in Golden.load("seviye").array!!.withIndex()) {
            val s = Settings()
            s.level = row["level"]!!.int!!
            s.levelProgress = LevelProgress(row["start"]!!["n"]!!.int!!, row["start"]!!["c"]!!.int!!)
            for ((k, step) in row["steps"]!!.array!!.withIndex()) {
                val answers = step["correct"]!!.array!!.map { it.bool!! }
                val unlocked = Progress.recordLevelProgress(s, answers.size, answers.count { it })
                val label = "dizi $i adım $k"
                assertEquals(step["unlocked"]?.string, unlocked, label)
                assertEquals(step["level"]?.int, s.level, label)
                assertEquals(step["levelProgress"]?.get("n")?.int, s.levelProgress.n, label)
                assertEquals(step["levelProgress"]?.get("c")?.int, s.levelProgress.c, label)
            }
        }
    }

    @Test fun settingsDefaultsAndPartialJSON() {
        val s = Settings.from(JSON.parse("""{"level":2,"soundFx":false,"notes":["Do","Re","Mi"]}"""))!!
        assertEquals(2, s.level)
        assertEquals(listOf("Do", "Re", "Mi"), s.notes)
        assertEquals(10, s.dailyGoal)
        assertEquals(ClefChoice.both, s.clef)
        assertTrue(s.soundKeys)
        assertEquals("violet", s.avatarColor)
    }
}

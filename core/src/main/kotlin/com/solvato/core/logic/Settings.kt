// Kullanıcı ayarları. iOS karşılığı Logic/Settings.swift (web src/utils/settings.ts): aynı alan adları, aynı
// varsayılanlar, aynı JSON biçimi (depolama anahtarı `pianote_settings_v1`). Kayıtta eksik ya da bozuk alan varsa
// varsayılan kullanılır (Swift Codable `decodeIfPresent ?? varsayılan` gibi).
package com.solvato.core

import kotlin.math.min

val allNotes = listOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Si")

data class LevelProgress(val n: Int, val c: Int)

enum class ClefChoice {
    treble, bass, both;

    val rawValue: String get() = name

    companion object {
        fun from(raw: String?): ClefChoice? = entries.firstOrNull { it.name == raw }
    }
}

enum class InputMode {
    piano, choice;

    val rawValue: String get() = name

    companion object {
        fun from(raw: String?): InputMode? = entries.firstOrNull { it.name == raw }
    }
}

/** Tanıtımdaki öğretmen sorusunun cevabı (web teacherRole: "" | "student" | "self" | "teacher") */
enum class TeacherRole(val rawValue: String) {
    /** Sorulmadı ya da tanıtım atlandı */
    unset(""),
    /** Öğretmenim var */
    student("student"),
    /** Kendi kendime */
    solo("self"),
    /** Ben öğretmenim */
    teacher("teacher");

    companion object {
        fun from(raw: String?): TeacherRole? = entries.firstOrNull { it.rawValue == raw }
    }
}

data class Settings(
    /** Tüm sesler (tuş, doğru/yanlış, kutlama) */
    var soundKeys: Boolean = true,
    /**
     * Nota sorularında çıkacak notalar (öğretmen önerisi); varsayılan hepsi. Sol anahtarı listesi (anahtar adı `notes`
     * eskisinden kalma, yeniden adlandırılmaz; ogretmen-kodu-2.md)
     */
    var notes: List<String> = allNotes,
    /** Fa anahtarı soruları için ayrı liste (`solvato_notesBass`); eski kayıtta yoksa sol listesiyle aynı */
    var notesBass: List<String> = allNotes,
    /** Zaman yarışı: soru başına süre */
    var timer: Boolean = false,
    var haptics: Boolean = true,
    var reminder: Boolean = false,
    var reminderHour: Int = 20,
    /** Hatırlatma dakikası (0–59; saat seçici, tanitim.md R9) */
    var reminderMinute: Int = 0,
    var onboarded: Boolean = false,
    var inputMode: InputMode = InputMode.piano,
    /** Piyano tuşlarında nota adları */
    var keyLabels: Boolean = false,
    /** Günde çözülecek soru */
    var dailyGoal: Int = 10,
    /** Soru seviyesi: 1 Başlangıç, 2 Orta, 3 İleri */
    var level: Int = 1,
    /** Karışık turlarda hangi anahtar */
    var clef: ClefChoice = ClefChoice.both,
    /** Mevcut seviyede çözülen ve doğru bilinen soru sayısı (seviye atlamak için) */
    var levelProgress: LevelProgress = LevelProgress(0, 0),
    var name: String = "",
    /** Profil rengi (palet adı) */
    var avatarColor: String = "violet",
    /** İlk açılış (YYYY-MM-DD) */
    var joinedAt: String = "",
    /** Ana sayfa tanıtımı gösterildi */
    var coachDone: Boolean = false,
    /** Son uygulanan öğretmen kodu, yoksa "" */
    var teacherCode: String = "",
    /** Öğretmenin seçtiği konular (TeacherCode.topics); boş = hepsi */
    var topics: List<String> = emptyList(),
    /** Öğretmen kodu varken diğer konular da Ana sayfada açık gelir (Profil › Öğretmen kodu) */
    var showRestTopics: Boolean = false,
    /** Tanıtımdaki öğretmen sorusu; Profil'deki öğretmen kodu kartının başlığını belirler */
    var teacherRole: TeacherRole = TeacherRole.unset,
    /** Tur sonucundaki "Serini koru" teklifi gösterildi (R8; bir kez) */
    var reminderOffered: Boolean = false,
    /** Tur sonucundaki widget önerisi gösterildi (widget.md; bir kez). Cihaza özel, eşitlenmez. */
    var widgetOffered: Boolean = false,
    /** Karşılama ekranında Misafir seçildi ya da hesap açıldı (hesap.md Revize 1); bir daha gösterilmez. Eşitlenmez. */
    var welcomeDone: Boolean = false,
) {
    /** Profil › Öğretmen kodu › "Kodu kaldır": yalnız öğretmenin konu seçimi kalkar */
    fun removeTeacherCode() {
        teacherCode = ""
        topics = emptyList()
        showRestTopics = false
    }

    /** Anahtarın nota listesi: fa anahtarı soruları `notesBass`'tan, diğerleri `notes`'tan */
    fun notes(clef: Clef?): List<String> = if (clef == Clef.bass) notesBass else notes

    /** Akor turunun seviyesi (Uzman yalnız Çalışma'da) */
    val effectiveChordLevel: Int get() = min(level, 3)

    /** Swift JSONEncoder çıktısıyla aynı alanlar, aynı sırayla */
    val json: JSON
        get() = JSON.Obj(
            OrderedMap(
                listOf(
                    "soundKeys" to JSON.of(soundKeys),
                    "notes" to JSON.Arr(notes.map { JSON.of(it) }),
                    "solvato_notesBass" to JSON.Arr(notesBass.map { JSON.of(it) }),
                    "timer" to JSON.of(timer),
                    "haptics" to JSON.of(haptics),
                    "reminder" to JSON.of(reminder),
                    "reminderHour" to JSON.of(reminderHour),
                    "reminderMinute" to JSON.of(reminderMinute),
                    "onboarded" to JSON.of(onboarded),
                    "inputMode" to JSON.of(inputMode.rawValue),
                    "keyLabels" to JSON.of(keyLabels),
                    "dailyGoal" to JSON.of(dailyGoal),
                    "level" to JSON.of(level),
                    "clef" to JSON.of(clef.rawValue),
                    "levelProgress" to JSON.obj("n" to JSON.of(levelProgress.n), "c" to JSON.of(levelProgress.c)),
                    "name" to JSON.of(name),
                    "avatarColor" to JSON.of(avatarColor),
                    "joinedAt" to JSON.of(joinedAt),
                    "coachDone" to JSON.of(coachDone),
                    "teacherCode" to JSON.of(teacherCode),
                    "topics" to JSON.Arr(topics.map { JSON.of(it) }),
                    "showRestTopics" to JSON.of(showRestTopics),
                    "teacherRole" to JSON.of(teacherRole.rawValue),
                    "reminderOffered" to JSON.of(reminderOffered),
                    "widgetOffered" to JSON.of(widgetOffered),
                    "welcomeDone" to JSON.of(welcomeDone),
                ),
            ),
        )

    companion object {
        const val storageKey = "pianote_settings_v1"

        /** Kayıttan okuma: eksik ya da türü yanlış alan varsayılan kalır. Nesne değilse null (Swift decode hatası). */
        fun from(j: JSON): Settings? {
            if (j.obj == null) return null
            val d = Settings()
            fun strs(x: JSON?): List<String>? = x?.array?.let { a -> a.map { it.string ?: return null } }
            val notes = strs(j["notes"]) ?: d.notes
            return Settings(
                soundKeys = j["soundKeys"]?.bool ?: d.soundKeys,
                notes = notes,
                notesBass = strs(j["solvato_notesBass"]) ?: notes,
                timer = j["timer"]?.bool ?: d.timer,
                haptics = j["haptics"]?.bool ?: d.haptics,
                reminder = j["reminder"]?.bool ?: d.reminder,
                reminderHour = j["reminderHour"]?.int ?: d.reminderHour,
                reminderMinute = j["reminderMinute"]?.int ?: d.reminderMinute,
                onboarded = j["onboarded"]?.bool ?: d.onboarded,
                inputMode = InputMode.from(j["inputMode"]?.string) ?: d.inputMode,
                keyLabels = j["keyLabels"]?.bool ?: d.keyLabels,
                dailyGoal = j["dailyGoal"]?.int ?: d.dailyGoal,
                level = j["level"]?.int ?: d.level,
                clef = ClefChoice.from(j["clef"]?.string) ?: d.clef,
                levelProgress = j["levelProgress"]?.let { lp ->
                    val n = lp["n"]?.int
                    val c = lp["c"]?.int
                    if (n != null && c != null) LevelProgress(n, c) else null
                } ?: d.levelProgress,
                name = j["name"]?.string ?: d.name,
                avatarColor = j["avatarColor"]?.string ?: d.avatarColor,
                joinedAt = j["joinedAt"]?.string ?: d.joinedAt,
                coachDone = j["coachDone"]?.bool ?: d.coachDone,
                teacherCode = j["teacherCode"]?.string ?: d.teacherCode,
                topics = strs(j["topics"]) ?: d.topics,
                showRestTopics = j["showRestTopics"]?.bool ?: d.showRestTopics,
                teacherRole = TeacherRole.from(j["teacherRole"]?.string) ?: d.teacherRole,
                reminderOffered = j["reminderOffered"]?.bool ?: d.reminderOffered,
                widgetOffered = j["widgetOffered"]?.bool ?: d.widgetOffered,
                welcomeDone = j["welcomeDone"]?.bool ?: d.welcomeDone,
            )
        }
    }
}

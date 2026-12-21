// Öğretmen kodu ekranının kuralları: tanıtımdaki seçime göre görünen bölüm (tanitim.md R35), kodu uygulama, öğretmen
// tarafındaki seçimlerin başlangıcı ve konu seçimi. Web TeacherScreen.tsx; iOS App/TeacherContent.swift.
package com.solvato.core

/** Öğretmen kodu ekranında görünen bölüm(ler); tanıtımdaki öğretmen sorusuna (teacherRole) göre */
enum class TeacherSection {
    /** Yalnız kod girme (Evet, öğretmenim var) */
    enter,
    /** Yalnız öğrenci kodu hazırlama (Ben öğretmenim) */
    prepare,
    /** İkisi de (kendi kendime ya da soru atlandı) */
    both;

    val showsEnter: Boolean get() = this != prepare
    val showsPrepare: Boolean get() = this != enter

    /** Ekran başlığı (Profil'deki öğretmen kodu kartının başlığıyla aynı) */
    val title: String
        get() = when (this) {
            enter -> "Öğretmen kodunu gir"
            prepare -> "Öğrenci kodu hazırla"
            both -> "Öğretmen kodu"
        }

    /** Üstteki açıklama */
    val intro: String
        get() = when (this) {
            enter, both ->
                "Öğretmenin hangi notaları ve hangi seviyede çalışacağını bir kodla gönderir. Kodu girince uygulaman o ayarlarla kurulur."
            prepare -> "Öğrencin için konu, seviye, hedef ve notaları seç; kodu WhatsApp ya da mesajla gönder."
        }

    data class SwitchLink(val text: String, val role: TeacherRole)

    /** Altta diğer bölüme geçiş bağlantısı ve dokununca kaydedilecek rol; iki bölüm birden görünüyorsa yok */
    val switchLink: SwitchLink?
        get() = when (this) {
            enter -> SwitchLink("Öğretmen misin? Öğrencin için kod hazırla", TeacherRole.teacher)
            prepare -> SwitchLink("Öğrenci misin? Öğretmeninin kodunu gir", TeacherRole.student)
            both -> null
        }

    companion object {
        fun of(role: TeacherRole): TeacherSection = when (role) {
            TeacherRole.student -> enter
            TeacherRole.teacher -> prepare
            TeacherRole.solo, TeacherRole.unset -> both
        }
    }
}

object TeacherFlow {
    const val invalidMessage = "Kod geçersiz. Karakterleri kontrol et."

    /** Kod kutusuna yazılan metin: büyük harf, en çok 7 karakter (eski kod 6), üçüncüden sonra tire kendiliğinden (R31) */
    fun sanitize(input: String): String = formatCodeInput(input, TeacherCode.length, 3)

    /**
     * "Kodu yapıştır": panodaki metinden öğretmen kodu, 7 ya da eski 6 karakterli (R30). Mesajda 7 harfli bir sözcük
     * ("Solvato") koda benzeyebilir: önce geçerli bir kod olan sözcük aranır, yoksa uzunluğu tutan ilk sözcük.
     */
    fun pasted(text: String): String {
        val lengths = listOf(TeacherCode.length, TeacherCode.legacyLength)
        val valid = text.split(Regex("\\s+")).filter { it.isNotEmpty() }.firstOrNull { w ->
            normalizeCode(w).size in lengths && TeacherCode.decode(w) != null
        }
        return codeFromPaste(valid ?: text, lengths, 3)
    }

    /** Öğretmen tarafı kendi ayarlarıyla dolu başlar; hedef listede yoksa 10 */
    fun initialSetup(s: Settings): TeacherSetup = TeacherSetup(
        s.notes, s.clef, s.level, if (s.dailyGoal in TeacherCode.goals) s.dailyGoal else 10, s.keyLabels, s.topics,
        s.notesBass,
    )

    data class Applied(val code: String, val setup: TeacherSetup)

    /** Kodu ayarlara uygular (`s` değişir). Geçersizse null. Seviye değişirse seviye ilerlemesi sıfırlanır. */
    fun apply(code: String, s: Settings): Applied? {
        val setup = TeacherCode.decode(code) ?: return null
        val clean = TeacherCode.encode(setup)
        if (setup.level != s.level) s.levelProgress = LevelProgress(0, 0)
        s.notes = setup.notes
        s.notesBass = setup.notesBass
        s.clef = setup.clef
        s.level = setup.level
        s.dailyGoal = setup.dailyGoal
        s.keyLabels = setup.keyLabels
        s.topics = setup.topics
        s.teacherCode = clean
        return Applied(clean, setup)
    }

    /** "Hepsi" dışındaki bir konu çipine dokunma; hiç konu kalmazsa "Hepsi"ne döner, sıra listedeki sıradır */
    fun toggleTopic(key: String, topics: List<String>): List<String> {
        val all = TeacherCode.allTopics(topics)
        val on = !all && key in topics
        val cur = if (all) emptyList() else topics
        val next = if (on) cur.filter { it != key } else cur + key
        return TeacherCode.topics.map { it.first }.filter { it in next }
    }

    fun topicSelected(key: String, topics: List<String>): Boolean = !TeacherCode.allTopics(topics) && key in topics
}

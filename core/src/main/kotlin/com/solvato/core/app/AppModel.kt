// Uygulamanın durumu ve akışı (web App.tsx): gezinme, ayarlar, istatistikler, tema, turun soruları, tur sonu ve
// kutlama. Ekranlar bunu okur ve buradaki işlemleri çağırır; kurallar logic/ altında, kayıt Persistence'ta.
// Compose'dan bağımsız: JVM'de derlenir ve testlenir (AppModelTest). iOS karşılığı App/AppModel.swift.
// Gözlem: her değişiklikte `observers` çağrılır; uygulama bunu Compose durumuna bağlar.
package com.solvato.core

import kotlin.math.max
import kotlin.math.min

/** Oyun turu: günün meydan okuması ya da kodla meydan okuma (web GameCtx) */
sealed class GameContext {
    data class Daily(val date: String, override val category: GameCategory, val seed: Int, val number: Int) : GameContext()
    data class ChallengeGame(override val category: GameCategory, val level: Int, val seed: Int, val opponent: Challenge?) : GameContext()

    abstract val category: GameCategory
}

/** Sonuç ekranının bir cevaptan ihtiyacı olan kadarı (web RoundAnswer) */
data class RoundAnswer(val questionId: Int, val correct: Boolean, val timeMs: Int)

/** Tur sonundaki yıldızlar ve konunun önceki en iyisi */
data class StarsResult(val stars: Int, val best: Int?)

class AppModel(
    val persistence: Persistence,
    private val random: RandomSource = ::systemRandom,
    private val clock: () -> Now = { Now() },
) {
    /** Kurulum bitene kadar ayarlar yazılırken kayıt ve olay yok (Swift init'teki gibi) */
    private var ready = false

    /** Durum değişince çağrılır (ekran yeniden çizilir) */
    val observers = mutableListOf<() -> Unit>()
    private fun notifyChanged() = observers.toList().forEach { it() }

    /** Sayılan ekranın açıldığı an (sn); null ise süre sayılmıyor */
    private var studyStart: Double? = null

    var nav = ScreenStack()
        private set

    var stats: AppStats = persistence.loadStats()
        set(value) {
            field = value
            persistence.save(value)
            changed(Change.stats)
            notifyChanged()
        }

    var settings: Settings = Settings()
        set(value) {
            if (!ready) {
                field = value
                return
            }
            val old = field
            field = value
            persistence.save(value)
            changed(Change.settings)
            if (!applyingSync) trackSettings(old)
            notifyChanged()
        }

    /**
     * Ayarların bir alanını değiştirir ve kaydeder (Swift'teki `m.settings.x = …` karşılığı). Kotlin'de `settings.x = …`
     * nesneyi yerinde değiştirir, kayıt ve olay çalışmaz: ekranlar ayarı hep bununla değiştirir.
     */
    fun editSettings(change: (Settings) -> Unit) {
        val s = settings.copy()
        change(s)
        if (s != settings) settings = s
    }

    var themeMode: ThemeMode = persistence.loadTheme()
        set(value) {
            field = value
            persistence.save(value)
            changed(Change.theme)
            notifyChanged()
        }

    /** Eşitlenen bir veri değişti (hesap.md: değişiklik sıraya alınır). Hesap servisi dinler; Misafirde null. */
    enum class Change { stats, settings, theme, reset }
    var onChange: ((Change) -> Unit)? = null
    /** Eşitlemeden gelen veri yazılırken değişiklik bildirilmez */
    private var applyingSync = false
    private fun changed(c: Change) {
        if (!applyingSync) onChange?.invoke(c)
    }

    /** Kullanım olayı (analitik.md). Analitik servisi dinler; kapalıyken ya da UI testlerinde null. */
    var onTrack: ((AnalyticsEvent) -> Unit)? = null
    fun track(e: AnalyticsEvent) {
        onTrack?.invoke(e)
    }

    /** Öğretmen kodu ve hatırlatma değişti */
    private fun trackSettings(old: Settings) {
        if (old.teacherCode != settings.teacherCode) track(AnalyticsEvent.TeacherCodeEvent(settings.teacherCode.isNotEmpty()))
        if (old.reminder != settings.reminder) track(AnalyticsEvent.Reminder(settings.reminder))
    }

    /** Yalnız UI test senaryosunda (TestScenario.answersKey): doğru tuş/şık test kimliğiyle işaretlenir */
    var revealAnswers = false

    var celebrate: Celebration? = null
        set(value) { field = value; notifyChanged() }
    var showSplash = true
        set(value) { field = value; notifyChanged() }
    var showOnboarding: Boolean = false
        set(value) { field = value; notifyChanged() }
    /** Bu açılışta "Solfado'da yenilikler" gösterilecek (yenilikler.md; test senaryosunda yalnız istenirse) */
    var whatsNewPending = false
        set(value) { field = value; notifyChanged() }
    /** Öğren'de açık ders */
    var lessonId = "notes-treble"
        set(value) { field = value; notifyChanged() }

    // Tur
    var currentCategory = FilterCategory.all
        private set
    /** Son turlar listesindeki özel ad ("Zayıf notalar", "Hataların tekrarı"); null ise konu adı */
    var sessionLabel: String? = null
        private set
    var sessionQuestions: List<Question> = emptyList()
        private set
    var game: GameContext? = null
        private set
    var lastResults: List<RoundAnswer> = emptyList()
        private set
    /** Son tur akor turu ya da Ritmi Tut muydu (sonuç başlığı ve "Yeni tur") */
    var lastSpecial: SpecialRound? = null
        private set
    var lastPoints = 0
        private set
    var lastStars = StarsResult(0, null)
        private set
    /** Her yeni turda artar: soru ekranı sıfırdan kurulsun (aynı ekrandan yeni tura geçişte de) */
    var quizToken = 0
        private set
    /** Soru turunda kalınan yer (QuizScreen her cevapta yazar; AppRestore saklar). Başka turun kaydı `token`dan anlaşılır. */
    var quizResume: QuizResume? = null
    /** Her tur bitişinde artar: kutlama yoksa tur sonu sesi çalınır (web `if (!cel) playSessionDone()`) */
    var roundsCompleted = 0
        private set

    init {
        val s = persistence.loadSettings()
        // Profildeki "…'den beri" tarihi: ilk açılışta bir kez
        if (s.joinedAt.isEmpty()) {
            s.joinedAt = clock().todayKey
            persistence.save(s)
        }
        settings = s
        showOnboarding = !s.onboarded
        sessionQuestions = Session.questions(FilterCategory.all, s, random)
        // Yenilikler yalnız güncelleyene: yeni kuran (tanıtımı bitmemiş) için bu baskı görülmüş sayılır
        if (!s.onboarded) persistence.markWhatsNewSeen()
        whatsNewPending = WhatsNew.pending(persistence.whatsNewSeen(), persistence.loadAccount(), clock().date.toEpochMilli())
        ready = true
    }

    /** Kuralların "şimdi"si (testlerde ve UI test senaryolarında sabit) */
    val now: Now get() = clock()
    /** Bugünün meydan okuması oynandıysa ilk denemenin kaydı */
    val todayDaily: DailyRecord? get() = persistence.loadDaily()[clock().todayKey]
    /** Bugünün meydan okuması (konu, tohum, numara) */
    val todayGame: DailyInfo get() = Games.dailyInfo(clock().todayKey)
    /** Oyun serisi: art arda oynanan gün */
    val gameStreak: Int get() = persistence.dailyStreak(clock())
    /** Yeni meydan okumanın tohumu (web newSeed: Math.random ile; testte tohumlu kaynak) */
    fun newGameSeed(): Int = (random() * 65536).toInt()

    /** Ritmi Tut turu: öğrencinin seviyesi, 6 ritim (web pickPatterns: Math.random ile; testte tohumlu kaynak) */
    fun newRhythmRound(): RhythmTapRound = RhythmTapRound(settings.level, random)

    /** Akor turu: öğrencinin akor seviyesi, 10 soru (iOS ChordRound(level:); testte tohumlu kaynak) */
    fun newChordRound(): ChordRound = ChordRound(settings.effectiveChordLevel, random)

    /** Akor düellosunun soruları (web buildDuel: Math.random ile; testte tohumlu kaynak) */
    fun newDuel(level: Int): DuelGame = DuelGame(DuelGame.build(level, random))

    /** Yeni meydan okuma: seçilen konu, öğrencinin seviyesi */
    fun startNewChallenge(category: GameCategory) {
        startGame(GameContext.ChallengeGame(category, settings.level, newGameSeed(), null))
    }

    /** Oyun sonucu ekranının içeriği (son oyun turu) */
    val gameResult: GameResultContent? get() = game?.let { GameResultContent(it, lastResults, settings.name, gameStreak) }

    /** Gösterilen seri (bugün ya da dün hedef tamamlanmadıysa 0) */
    val streak: Int get() = Progress.currentStreak(stats, clock())
    val dailySolved: Int get() = stats.dailyQuestions[clock().todayKey] ?: 0

    // Gezinme
    /** Turlarda geri hareketi: ekranın kendi çıkış onayını açması istenir (sayaç her istekte artar) */
    var exitRequest = 0
        private set
    fun requestExit() {
        // Yeni bir çıkış isteği (✕, geri) bekleyen bağlantıyı düşürür: onay penceresi kapanırsa açılmasın
        linkAfterExit = null
        exitRequest += 1
        notifyChanged()
    }

    /** Açık turda en az bir cevap verildi mi; tur ekranı bildirir (tur-ekranlari.md). Yeni ekranda sıfırlanır. */
    var roundHasAnswers = false
    /** Açık turda cevaplanan soru (yarıda çıkış olayı için); tur ekranı bildirir */
    var roundAnswered = 0

    /**
     * Turdan çıkış (✕ ya da sistem geri): cevap verildiyse ekranın onayı istenir (true), yoksa sormadan önceki ekrana
     * dönülür (false)
     */
    fun exitRound(): Boolean {
        if (roundHasAnswers) {
            requestExit()
            return true
        }
        back()
        return false
    }

    /** Turdan yarıda çıkıldı (✕, geri, çıkış onayı). Düelloda yalnız oyun başlamışsa (kurulumdan geri değil). */
    private fun trackExit() {
        val v = nav.current
        if (!v.confirmsExit || (v == AppView.duel && !roundHasAnswers)) return
        val (kind, topic) = when (v) {
            AppView.chordquiz -> RoundKind.chord to "chords"
            AppView.rhythmtap -> RoundKind.rhythm to "rhythm"
            AppView.duel -> RoundKind.duel to "chords"
            else -> when (val g = game) {
                is GameContext.Daily -> RoundKind.daily to g.category.rawValue
                is GameContext.ChallengeGame -> RoundKind.challenge to g.category.rawValue
                null -> RoundKind.topic to RoundAnalytics.topic(currentCategory, sessionLabel)
            }
        }
        track(AnalyticsEvent.RoundExit(kind, topic, roundAnswered))
    }

    /** Kaydırma hafızası: geri dönülen ekran kalınan yerden açılır (gözlenmez; kaydırırken ekran yeniden çizilmez) */
    val scroll = ScrollMemory()

    fun go(v: AppView) {
        roundHasAnswers = false
        roundAnswered = 0
        scroll.willGo(nav.current, v)
        nav.go(v)
        notifyChanged()
    }

    fun back() {
        trackExit()
        roundHasAnswers = false
        roundAnswered = 0
        scroll.didBack(nav.back())
        notifyChanged()
        // Tur açıkken gelen meydan okuma bağlantısı: çıkış onaylandı, bağlantı şimdi açılır
        linkAfterExit?.let {
            linkAfterExit = null
            openLink(it)
        }
    }

    /**
     * Android sistem geri tuşu ya da hareketi (android.md "Geri tuşu"). Açık alt sayfa, pencere, çıkış onayı ve tanıtım
     * geri tuşunu kendileri karşılar (iç içe geri dinleyicileri); bu kural geri kalanı için. false dönerse uygulama kapanır.
     * Turda (soru, akor, Ritmi Tut, düello) çıkış onayı ya da cevap yoksa sormadan geri; Ana sayfa dışındaki sekme
     * kökünde Ana sayfa; Ana sayfada çıkış; alt ekranlarda bir önceki ekran. Kutlama açıksa kapanır.
     */
    fun systemBack(): Boolean {
        if (showSplash) return false
        if (celebrate != null) {
            celebrate = null
            return true
        }
        val v = nav.current
        return when {
            v.confirmsExit -> {
                exitRound()
                true
            }
            v == AppView.home -> false
            v.isTab -> {
                go(AppView.home)
                true
            }
            else -> {
                back()
                true
            }
        }
    }

    /** Açık sekmeye alt menüden tekrar dokunuldu: her istekte artar, o sekmenin sayfası en üste kayar */
    var scrollTopRequest = 0
        private set
    /** Alt menüden sekme seçildi: başka sekmeyse oraya gidilir (yığın sıfırlanır), açık sekmeyse sayfa en üste kayar */
    fun selectTab(v: AppView) {
        if (nav.current == v) {
            scrollTopRequest += 1
            notifyChanged()
        } else {
            go(v)
        }
    }

    /** Çalışma'dan bir ders açar; son açılan ders "Kaldığın yer" için bu cihazda hatırlanır (yedeğe girmez) */
    fun openLesson(id: String) {
        track(AnalyticsEvent.LessonOpen(id))
        persistence.setLastLesson(id)
        lessonId = id
        go(AppView.lesson)
    }

    /** Widget'tan açılışın sonucu */
    enum class WidgetOpen {
        /** Bugünün turu başladı (Bugün kartının turu) */
        startedRound,
        /** Açık bir tur vardı: yerinde kalındı */
        stayedInRound,
        /** Tanıtım bitmemiş: tanıtım kaldığı yerden açık */
        onboarding,
        /** Eski `solfado://home`: Ana sayfa */
        home,
    }

    /**
     * Widget'a dokunuldu (kilit-ekrani-widget.md). `today`: Ana sayfanın üstünde bugünün turu başlar (Bugün kartıyla aynı
     * `startQuiz(all)`; hedef tamamsa da), turdan çıkınca Ana sayfa. Açık bir tur varsa yerinde kalınır (yarım tur
     * kaybolmaz); tanıtım bitmemişse tanıtım açık kalır. `home` (eski bağlantı): Ana sayfa.
     */
    fun openFromWidget(link: WidgetLink = WidgetLink.today): WidgetOpen {
        if (nav.current.confirmsExit) return WidgetOpen.stayedInRound
        if (showOnboarding) return WidgetOpen.onboarding
        if (nav.current != AppView.home || nav.stack.isNotEmpty()) go(AppView.home)
        if (link != WidgetLink.today) return WidgetOpen.home
        startQuiz(FilterCategory.all)
        return WidgetOpen.startedRound
    }

    // MARK: Meydan okuma bağlantısı
    /** Bağlantıdan açılışın sonucu (meydan-okuma-baglantisi.md) */
    enum class LinkOpen {
        /** Geçerli kod: meydan okumanın turu başladı ("Kabul et"e basmakla aynı) */
        startedChallenge,
        /** Kod bozuk: Arkadaşına meydan oku ekranı, kutuda kod ve "Kod geçersiz" */
        invalidCode, alreadyPlayed,
        /** Bağlantıda kod yok: Arkadaşına meydan oku ekranı boş */
        challengeScreen,
        /** Günün meydan okuması ekranı */
        daily,
        /** Tanıtım bitmemiş: bağlantı bekletildi, tanıtım bitince açılır */
        afterOnboarding,
        /** Cevaplanmış bir tur açık: turun çıkış onayı soruldu; "Çık" denirse bağlantı açılır, "Devam et" denirse açılmaz */
        confirmingExit,
    }

    /** Bağlantıdan gelen geçersiz kod: Arkadaşına meydan oku ekranı kutuya yazar, uyarıyı gösterir ve boşaltır */
    data class ChallengePrefill(val code: String, val error: String)

    var challengePrefill: ChallengePrefill? = null
        set(value) { field = value; notifyChanged() }
    private var linkAfterOnboarding: ChallengeLink? = null
    private var linkAfterExit: ChallengeLink? = null

    /**
     * Paylaşılan meydan okuma bağlantısına dokunuldu (`…/m/KOD`, `…/g`). Tanıtım bitmemişse bekletilir; cevaplanmış bir
     * tur açıksa önce turun çıkış onayı sorulur (cevap verilmemişse sormadan çıkılır). Sonra Ana sayfa › Oyunlar üstünde
     * ilgili ekran açılır; geçerli kodda tur doğrudan başlar.
     */
    fun openChallengeLink(link: ChallengeLink): LinkOpen {
        if (showOnboarding) {
            linkAfterOnboarding = link
            return LinkOpen.afterOnboarding
        }
        if (nav.current.confirmsExit) {
            if (roundHasAnswers) {
                requestExit()
                linkAfterExit = link
                return LinkOpen.confirmingExit
            }
            back()
        }
        return openLink(link)
    }

    /** Turun çıkış onayında "Devam et": bekleyen bağlantı açılmaz */
    fun stayInRound() {
        linkAfterExit = null
    }

    private fun openLink(link: ChallengeLink): LinkOpen {
        if (nav.current != AppView.home || nav.stack.isNotEmpty()) go(AppView.home)
        go(AppView.games)
        return when (link) {
            ChallengeLink.Daily -> {
                go(AppView.gameDaily)
                LinkOpen.daily
            }
            is ChallengeLink.Challenge -> {
                go(AppView.gameChallenge)
                if (link.code.isEmpty()) return LinkOpen.challengeScreen
                acceptChallenge(link.code)?.let { error ->
                    challengePrefill = ChallengePrefill(GameScreens.sanitizeCode(link.code), error)
                    return if (error == GameScreens.alreadyPlayed) LinkOpen.alreadyPlayed else LinkOpen.invalidCode
                }
                LinkOpen.startedChallenge
            }
        }
    }

    /**
     * Arkadaşın kodu ("Kabul et" ya da bağlantı): tur başlar. Başlamazsa kutunun altındaki uyarı döner: kod geçersiz ya
     * da bu telefonda oynanmış (kendi hazırladığı kod dahil; yarıda bırakılan tur sayılmaz)
     */
    fun acceptChallenge(code: String): String? {
        val ch = ChallengeCode.decode(code) ?: return GameScreens.invalidCode
        if (persistence.hasPlayedChallenge(ch.category, ch.level, ch.seed)) return GameScreens.alreadyPlayed
        startGame(GameContext.ChallengeGame(ch.category, ch.level, ch.seed, ch))
        return null
    }

    /**
     * Ana sayfadaki seviye kartı: Ayarlar açılır, seviye seçim penceresi açık gelir (kullanici-testi-revize-2.md §3).
     * Ayarlar ekranı pencereyi açınca `levelPickerRequested` false yapılır.
     */
    var levelPickerRequested = false
    fun openLevelSettings() {
        levelPickerRequested = true
        go(AppView.settings)
    }

    /** Tur sonucunda "Öğren'de çalış": Öğren sekmesi açılır, üstünde ders; dersten geri gelince Öğren */
    fun studyFromResult(id: String) {
        go(AppView.study)
        openLesson(id)
    }

    /** Çalışma › Kaldığın yer: son açılan ders (bilinmeyen kimlik yok sayılır) */
    val lastLesson: Lesson? get() = persistence.lastLesson()?.let { Lessons.byId(it) }
    /** Bir kaplama (açılış, tanıtım, kutlama) açık mı: geri hareketi turdan çıkmaz */
    val overlayOpen: Boolean get() = celebrate != null || showOnboarding || showSplash

    /** Sistem kapattıktan sonra ekran durumuna dönüş (AppRestore) */
    fun applyRestore(r: Restored) {
        r.lessonId?.let { lessonId = it }
        currentCategory = r.category
        sessionLabel = r.label
        game = r.game
        r.questions?.let { sessionQuestions = it }
        quizToken += 1
        quizResume = r.resume?.copy(token = quizToken)
        nav = ScreenStack(r.views.last(), r.views.dropLast(1).toMutableList())
        notifyChanged()
    }

    // Tur başlatma
    fun startQuiz(cat: FilterCategory) {
        quizToken += 1
        sessionLabel = null
        game = null
        currentCategory = cat
        sessionQuestions = Session.questions(cat, settings, random)
        go(AppView.quiz)
    }

    fun startGame(ctx: GameContext) {
        quizToken += 1
        val (level, seed) = when (ctx) {
            is GameContext.Daily -> 2 to ctx.seed
            is GameContext.ChallengeGame -> ctx.level to ctx.seed
        }
        game = ctx
        sessionQuestions = Games.questions(ctx.category, level, seed)
        go(AppView.quiz)
    }

    fun startWeakPractice(keys: List<String>) {
        quizToken += 1
        val qs = Session.weakQuestions(keys, random)
        if (qs.isEmpty()) return
        sessionLabel = "Zayıf notalar"
        game = null
        currentCategory = FilterCategory.all
        sessionQuestions = qs
        go(AppView.quiz)
    }

    /** Sonuçta "Yeni tur" / "Tekrar" */
    fun retry() {
        quizToken += 1
        roundHasAnswers = false
        val s = lastSpecial
        if (s != null) {
            nav.replace(if (s == SpecialRound.chords) AppView.chordquiz else AppView.rhythmtap)
            notifyChanged()
        } else {
            startQuiz(currentCategory)
        }
    }

    /** Sonuçta "Hataları tekrar et": son turda yanlış yapılan sorular, aynı sırayla */
    fun retryWrong() {
        quizToken += 1
        val wrong = lastResults.filter { !it.correct }.map { it.questionId }.toSet()
        val qs = sessionQuestions.filter { it.id in wrong }
        if (qs.isEmpty()) return
        sessionLabel = "Hataların tekrarı"
        sessionQuestions = qs
        go(AppView.quiz)
    }

    // Tur sonu
    /** Soru turu bitti (web handleComplete) */
    fun completeQuiz(results: List<SessionResult>) {
        lastResults = results.map { RoundAnswer(it.questionId, it.correct, it.timeMs) }
        lastSpecial = null
        val now = clock()
        val g = game
        val kind = when (g) {
            is GameContext.Daily -> RoundKind.daily
            is GameContext.ChallengeGame -> RoundKind.challenge
            null -> RoundKind.topic
        }
        trackRoundEnd(
            kind, g?.category?.rawValue ?: RoundAnalytics.topic(currentCategory, sessionLabel), results.count { it.correct }, results.size,
            results.map { it.timeMs }, RoundAnalytics.wrongNotes(results),
        )
        val s = settings.copy()
        val out = Progress.completeQuiz(stats, s, results, currentCategory, sessionLabel, g?.category, now)
        if (s != settings) settings = s
        lastPoints = out.points
        lastStars = StarsResult(out.stars, out.previousBest)
        celebrate = out.celebration
        stats = out.stats
        roundsCompleted += 1
        if (g != null) {
            if (g is GameContext.Daily) {
                val sum = Games.summarize(results.map { it.correct to it.timeMs })
                persistence.saveDaily(DailyRecord(g.date, sum.correct, sum.sec, sum.marks))
            }
            if (g is GameContext.ChallengeGame) persistence.markChallengePlayed(g.category, g.level, g.seed)
            nav.replace(AppView.gameresult)
        } else {
            nav.replace(AppView.result)
        }
        roundHasAnswers = false
        notifyChanged()
    }

    /** Akor turu ya da Ritmi Tut bitti (web handleSpecialComplete) */
    fun completeSpecial(kind: SpecialRound, answers: List<RoundAnswer>) {
        trackRoundEnd(
            if (kind == SpecialRound.chords) RoundKind.chord else RoundKind.rhythm, if (kind == SpecialRound.chords) "chords" else "rhythm",
            answers.count { it.correct }, answers.size, answers.map { it.timeMs }, emptyList(),
        )
        val out = Progress.completeSpecial(stats, settings, kind, answers.map { it.correct }, clock())
        lastStars = StarsResult(out.stars, out.previousBest)
        lastResults = answers
        lastPoints = out.points
        lastSpecial = kind
        sessionQuestions = emptyList() // bu turların "hataları tekrar et"i yok
        celebrate = out.celebration
        stats = out.stats
        roundsCompleted += 1
        nav.replace(AppView.result)
        roundHasAnswers = false
        notifyChanged()
    }

    /** Tur bitti olayı (seviye turdan önceki; tur sonunda seviye atlanabilir) */
    private fun trackRoundEnd(kind: RoundKind, topic: String, correct: Int, total: Int, ms: List<Int>, wrong: List<String>) {
        var level = if (kind == RoundKind.chord) settings.effectiveChordLevel else settings.level
        val g = game
        if (kind == RoundKind.daily) level = 2
        else if (kind == RoundKind.challenge && g is GameContext.ChallengeGame) level = g.level
        track(AnalyticsEvent.RoundEnd(kind, topic, level, total, correct, RoundAnalytics.seconds(ms), wrong))
    }

    /** Akor düellosu bitti (iki oyuncu; doğru sayısı ikisinin toplamı) */
    fun trackDuelEnd(level: Int, questions: Int, correct: Int) {
        track(AnalyticsEvent.RoundEnd(RoundKind.duel, "chords", level, questions, correct, 0, emptyList()))
    }

    // Puan ver (puan-ver.md)
    /** Test senaryosunda kapalı (pencere testlerde ve ekran görüntüsü alımında çıkmaz) */
    var reviewAskEnabled = true

    /** Son tur sonucunda mağaza puanı istensin mi (kutlama açıksa hayır; sonraki uygun tura kalır) */
    fun reviewAskDue(version: String): Boolean {
        if (!reviewAskEnabled) return false
        val n = now
        return ReviewAsk.shouldAsk(
            persistence.reviewAsk(), ReviewAsk.playedDays(stats), lastStars.stars, celebrate != null, version, n.todayKey, n.clock,
        )
    }

    /** Puan istendi: gün ve sürüm saklanır; rated: "Puan ver"e basıldı (bir daha sorulmaz) */
    fun markReviewAsked(version: String, rated: Boolean = false) {
        persistence.save(ReviewAskState(now.todayKey, version, rated))
    }

    // Yenilikler (yenilikler.md)
    /** Pencere şu an açık mı: Ana sayfada; açılış, tanıtım, kutlama ve ipuçları kapalıyken */
    val whatsNewVisible: Boolean get() = whatsNewPending && nav.current == AppView.home && !overlayOpen && settings.coachDone

    /** "Kapat": bir daha çıkmaz */
    fun closeWhatsNew() {
        whatsNewPending = false
        persistence.markWhatsNewSeen()
    }

    /** "Dene": o sayfadaki özellik açılır; geri dönülünce bulunduğu yer (Öğren ya da Oyunlar) */
    fun tryWhatsNew(item: WhatsNewItem) {
        closeWhatsNew()
        when (item.target) {
            WhatsNewTarget.rhythm -> studyFromResult("rhythm-cities")
            WhatsNewTarget.fifths -> studyFromResult("chords-fifths")
            WhatsNewTarget.challenge -> {
                go(AppView.games)
                go(AppView.gameChallenge)
            }
        }
    }

    // Gizlilik onayı
    /** Tanıtımın girişinde "Gizlilik politikasını okudum, onaylıyorum" işaretli mi (bu kurulumda bir kez) */
    val privacyAccepted: Boolean get() = persistence.privacyConsent() != null

    /** Onay işaretlendi ya da kaldırıldı: işaretlendiği gün saklanır */
    fun setPrivacyAccepted(on: Boolean) {
        persistence.setPrivacyConsent(if (on) now.todayKey else null)
        notifyChanged()
    }

    // Çalışma süresi
    /**
     * Ekran ya da uygulamanın ön planda olup olmadığı değişti: o ana kadarki süre eklenir; şimdiki ekran sayılıyorsa ve
     * uygulama öndeyse saat yeniden başlar. Uygulama ekran değişiminde ve arka plana geçince çağırır.
     */
    fun updateStudyClock(active: Boolean, now: Double) {
        studyStart?.let { addStudyTime(now - it) }
        studyStart = if (active && nav.current.countsStudyTime) now else null
    }

    internal fun addStudyTime(seconds: Double) {
        val s = swiftRoundInt(min(max(0.0, seconds), studySegmentCap))
        if (s <= 0) return
        val st = stats.copy()
        st.studySeconds += s
        val day = now.todayKey
        val daily = st.dailyStudy ?: OrderedMap()
        daily[day] = (daily[day] ?: 0) + s
        st.dailyStudy = daily
        stats = st
        track(AnalyticsEvent.StudyTime(s))
    }

    // Ayarlar
    /** Ayarlar › İlerlemeyi sıfırla (hesaplıysa hesaptaki ilerleme de: hesap servisi `reset`i dinler) */
    fun resetProgress() {
        applyingSync = true
        stats = Sync.emptyStats
        applyingSync = false
        changed(Change.reset)
        go(AppView.home)
    }

    // Hesap
    /** Eşitlemenin sonucu telefona yazılır (değişiklik bildirilmez) */
    fun applySynced(l: SyncLocal) {
        applyingSync = true
        try {
            if (l.stats != stats) stats = l.stats
            if (l.settings != settings) settings = l.settings
            if (l.theme != themeMode) themeMode = l.theme
            persistence.saveAllDaily(l.daily)
        } finally {
            applyingSync = false
        }
    }

    /**
     * Var olan hesaba girildi: telefondaki Misafir ilerlemesi (istatistikler, meydan okuma kayıtları) silinir; hesaptaki
     * eşitlemeyle gelir. Ayarlar kalır (hesaptakiler eşitlemede öne geçer). Değişiklik bildirilmez.
     */
    fun discardGuestProgress() {
        applyingSync = true
        try {
            stats = Sync.emptyStats
            persistence.saveAllDaily(emptyMap())
        } finally {
            applyingSync = false
        }
    }

    /** Eşitlenecek veriler (telefondaki) */
    val syncLocal: SyncLocal get() = SyncLocal(stats, settings, themeMode, persistence.loadDaily())

    /** Çıkış yapıldı: bütün kayıtlar silinir, uygulama ilk kurulum gibi açılır ve tanıtım baştan başlar */
    fun wipeForSignOut() {
        persistence.wipeAll()
        applyingSync = true
        try {
            stats = AppStats()
            val s = Settings()
            s.joinedAt = clock().todayKey
            settings = s
            themeMode = ThemeMode.system
            lessonId = "notes-treble"
            nav = ScreenStack()
            showOnboarding = true
        } finally {
            applyingSync = false
        }
    }

    /** Ayarlar › Tanıtımı yeniden göster */
    fun showTutorial() {
        settings = settings.copy(coachDone = false)
        go(AppView.home)
        showOnboarding = true
    }

    /**
     * Tanıtım bitti ya da atlandı: Ana sayfa en üstten açılır (R12). Öğretmen yolunda ("Ben öğretmenim") öğretmen kodu
     * ekranı açılır; oradan geri dönülünce Profil. Tanıtım sırasında meydan okuma bağlantısı geldiyse onun yerine bağlantı
     * açılır. Nasıl bittiği kullanım olayına girer.
     */
    fun finishOnboarding(end: OnboardingEnd = OnboardingEnd.done) {
        val openTeacher = end == OnboardingEnd.teacher
        settings = settings.copy(onboarded = true)
        track(AnalyticsEvent.OnboardingEndEvent(end, settings.level, settings.clef, settings.dailyGoal))
        showOnboarding = false
        go(AppView.home)
        scrollTopRequest += 1
        // Tanıtım sırasında gelen meydan okuma bağlantısı şimdi açılır (öğretmen yolunda da bağlantı önce gelir)
        linkAfterOnboarding?.let {
            linkAfterOnboarding = null
            openLink(it)
            return
        }
        if (openTeacher) {
            go(AppView.profile)
            go(AppView.teacher)
        }
    }

    companion object {
        /** Soru başına süre (zaman yarışı açıkken, web TIMER_SECONDS) */
        const val timerSeconds = 5
        /** Tek parçada en çok sayılan süre (sn): ekran açık bırakılıp unutulursa toplam şişmesin */
        const val studySegmentCap = 30.0 * 60
    }
}

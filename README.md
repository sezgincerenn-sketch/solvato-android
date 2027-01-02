# Solfado (Android)

Piyano öğrencileri için nota okuma, ritim, akor ve müzik terimleri pratiği. iOS sürümünün (`solvato-ios`) **birebir
aynısı**, native: **Kotlin + Jetpack Compose**. Ölçüt `solvato-ios` `docs/ozellikler/android.md`; çalışma kuralları
`CLAUDE.md`. Eski React/Capacitor kopyası `react-arsiv` dalında.

## Yapı

| Klasör                      | Ne                                                                                              | iOS karşılığı              |
| --------------------------- | ----------------------------------------------------------------------------------------------- | -------------------------- |
| `core/`                     | Saf Kotlin/JVM: mantık, metinler, TalkBack metinleri, nota çizim verisi, ses sentezi, kalıcılık | `SolvatoCore`              |
| `app/`                      | Compose ekranları (yalnız çizer), etkinlik, bildirim, paylaşım; `widget/` ana ekran widget'ı    | `Solvato`, `SolvatoWidget` |
| `scripts/ortak-dosyalar.py` | iOS'la ortak veri dosyalarını kopyalar / denetler                                               | —                          |

`core` kendi başına bir Gradle yapısı (`./gradlew -p core test`, Android SDK gerekmez); uygulama onu `includeBuild`
ile `com.solvato:core` olarak kullanır. Paket adı `com.solvato.app`, en düşük Android 8.0 (API 26), hedef API 36.

### Çekirdek (`core`)

iOS `SolvatoCore`'un dosya dosya karşılığı, tek paket `com.solvato.core`: `logic/` (soru bankası, tur seçimi, ilerleme,
kodlar, eşitleme, kalıcılık), `app/` (ekranların içerikleri ve metinleri, `AppModel`), `notation/` (nota, porte, piyano
çizim verisi), `audio/` (ses sentezi). Testler iOS'takilerin karşılığı (238 test) ve altın tablolarla React'ın sonucunu
karşılaştırır.

Swift'ten farklar: değer türleri (`struct`) değiştirilebilir sınıf + açık `copy()`; Swift `Date` yerine `Instant`;
yuvarlama Swift/JS kurallarıyla (`swiftRound`, `jsRound`). **Ayarlar ekranlardan hep `model.editSettings { … }` ile
değiştirilir**: `model.settings.x = …` nesneyi yerinde değiştirir, kayıt ve olay çalışmaz.

### Uygulama (`app`)

`com.solvato.app`, iOS `Solvato` klasörünün karşılığı:

- `design/`: `Theme.kt` (token → Compose rengi, tema seçimi, CSS açılı gradyan, gölge), `Typography.kt` (Outfit,
  JetBrains Mono, müzik terimleri Liberation Serif italik — iOS'taki Times New Roman Android'de yok, lisansı
  `core/src/main/resources/hukuk-android.json`, Lisanslar sayfasında ortak listenin sonunda; `AppText.ui/mono/term` yazı boyutu ayarıyla büyür, `…Fixed` büyümez; sınır
  `AppTypeSize`: uygulama 1,35×, turlar 1,235×).
- `ui/`: ortak parçalar, iOS `UI/` adlarıyla: `AppButton`, `AppCard`, `Icon`/`SvgShape`, `Avatar`, `BackButton`,
  `ToastView`, `PlayChip`, `TopicLink`, `ExitConfirm`, `RoundCloseButton`, `PercentRing`, `Stars`, `TabletColumn`;
  `Tabs.kt` (telefonda alt sekme çubuğu, tablette üstte kapsül), `TopBar.kt` (sekme kökünde büyük başlık, alt ekranda
  "‹ Profil" geri düğmeli çubuk), `Press.kt` (basılıyken soluklaşma, dalga efekti yok).
- `AppRoot.kt`: sekmeler, alt ekranlar (sağdan kayarak), tam ekran turlar, ekran yönü (telefonda yalnız soru ve akor
  turu yan döner), sistem çubuğu simgeleri. **Geri tuşu** `AppModel.systemBack()` (çekirdekte testli): turda çıkış
  onayı, sekme kökünde Ana sayfa, Ana sayfada çıkış; açık pencere ve çıkış onayı kendi geri dinleyicisiyle önce kapanır.
- `ModelState.kt`: model değişince ekranlar yeniden çizilir. **Modeli parametre alan her ekran `observedModel()`
  çağırır** (Compose aynı nesneyi alan parçayı atlar).
- `ui/` (A3): `Choice.kt` (`Segmented`, `ChoiceCard`), `SettingsRows.kt` (`ToggleRow`, `TimeRow` — saat Android'in
  saat seçicisiyle, 24 saat — `SettingsDivider`), `Solfie`, `ScoreRing`, `Badges`, `Coachmark`, `Logo`, `GoalBar`.
- `screens/`: `SplashScreen` (açılış animasyonu), `OnboardingScreen` (tanıtım; sistem geri bir önceki adıma),
  `HomeScreen`, `QuizScreen`, `ResultScreen` (+ kutlama, "Puan ver" penceresi: `ui/Shell.kt` `ConfirmDialog`, kural `core` `ReviewAsk`; "Solfado'da yenilikler": `ui/WhatsNewDialog.kt`, kural `core` `WhatsNew`), `LegalScreen` (Gizlilik, Lisanslar); A4: `ProfileScreen`,
  `SettingsScreen` (+ `NotesSettingsScreen`, `NotesPicker`), `HelpScreen`, `TeacherScreen`, `ProgressScreen`, `StudyScreen` (Öğren + `LessonScreen`), `ContactScreen` (Bize yaz, e-posta uygulaması yoksa adres; varsa `MailOpener.kt` açar),
  `GamesScreen` (Oyunlar, Günün meydan okuması, Arkadaşına meydan oku, oyun sonucu), `ChordQuizScreen` (akor turu),
  `ChordDuelScreen` (akor düellosu; oyunda üst çubuk `NavBarState` ile gizli), `RhythmTapScreen` (Ritmi Tut);
  `screens/lessons/` dersler (notalar, ezber, diyez-bemol, ritim, akorlar, terimler; `CityRhythmLesson` Şehirlerle
  ritim ve `CircleOfFifthsLesson` Beşliler çemberi, veri ve akış `core` `CityRhythm`, `CityRhythmSession`,
  `CircleOfFifths`, porte `Staves.keyScale`; sayma ışıkları `ui/BeatCountLights`, Ritmi Tut da kullanır). Ortak: `Chip`, `SegmentTrack`,
  `ChoiceRow` / `LinkRow` / `SettingsGroup` (alt sayfada seçim), `CodeField`, `panel` / `labeledClick` (`ui/Panel.kt`).
  `account/`: ilerleme kullanıcının kendi Google Drive'ında (`solvato-ios` `docs/ozellikler/veri-kullanici-hesabinda.md`).
  `AccountService` (giriş, hesap açma, çıkış, silme, eşitleme, eski sunucu hesabından geçiş; `LocalAccount`),
  `AccountNetwork` (Credential Manager ile hesap seçimi, Drive izni `AuthorizationClient`, HTTPS istekleri; eski oturum anahtarı
  yalnız geçiş bitene kadar), `AccountViews` (karşılama, Hesap aç, yaş, Ayarlar › Hesap). Kurallar `core` `CloudSync`,
  `DriveStore`. Baştan sona akış testi `HesapAkisiTest`. `AnalyticsService.kt`: kimliksiz sayımlar (sıra, toplu gönderim,
  anahtar, güncelleme bildirimi; `LocalAnalytics`). Ağ isteği yalnız Google'a ve kendi sunucumuza (sayımlar, geçiş), yalnız
  bu iki yerden.
- `Reminder.kt`: günlük hatırlatma bildirimi (AlarmManager; alarm çalınca ertesi güne yeniden kurulur, telefon yeniden
  başlayınca ve saat değişince de). Android 13+'ta izin hatırlatıcı açılırken sorulur (`rememberReminderEnabler`:
  Ayarlar, tanıtımın Ayarların adımı, tur sonundaki "Serini koru"); verilmezse anahtar kapalı kalır, not dokununca
  sistem bildirim ayarını açar. Metinler core `ReminderText`.
- `widget/` (iOS `SolvatoWidget`): Glance ile "Solfado · Bugün", küçük (2×2) ve orta (4×2). Halka, alev, Solfie, gün
  daireleri ve yazılar `WidgetArt` ile resim olarak üretilir (Android widget'ı serbest çizim ve yazı tipi desteklemez);
  temaya göre değişen parçalar beyaz maske, widget açık/koyu moda göre boyar. Veri aynı süreçteki modelden
  (`WidgetBridge`: özet değişince ve arka plana geçerken yeniler; 18:00, 22:00, 23:00 ve gece yarısı için alarm).
  Dokununca `solfado://today` → `MainActivity` → `model.openFromWidget`. Tur sonunda tek seferlik widget önerisi ve
  "Nasıl eklenir?" (Android adımları). Görüntüler `WidgetTest` (`widget-*`).
- Meydan okuma bağlantısı (iOS `meydan-okuma-baglantisi.md`): paylaşım metninin son satırı
  `https://solvato.solfado.workers.dev/m/KOD` ya da `/g` (`core` `ChallengeLink.kt`). Manifestte App Links
  (`autoVerify`); dokununca `MainActivity` → `model.openChallengeLink`. Doğrulama için sunucunun `assetlinks.json`'ı Play
  imza anahtarının SHA-256 parmak izini ister (`solvato-admin` `wrangler.toml` `ANDROID_CERT_SHA256`).

Ekran görüntüleri: `./gradlew :app:testDebugUnitTest` (Robolectric + Roborazzi, `app/src/test/.../EkranlarTest.kt`)
→ `app/build/outputs/roborazzi/{telefon,tablet}/`. CI `main`e gönderimde `ekranlar` dalına koyar. Uygulamayı burada
derlemek için Android SDK `/opt/android-sdk` (ortamın kurulum betiği kurar, `local.properties` yazar).

Uygulama simgesi: uyarlanabilir simge (`res/mipmap-anydpi-v26/ic_launcher.xml`; zemin ve tuşlar `res/drawable/
ic_launcher_*.xml`, `LogoMark` geometrisi). Görüntüsü `SimgeTest` (`simge.png`: maskesiz, daire, yuvarlak kare).

**Google Play görselleri** (`magaza/`): `scripts/magaza-gorselleri.sh` iOS'un 9 App Store karesinin karşılığını,
aynı tasarımla (renkli zemin, iki satır başlık, cihaz çerçevesi, büyütülmüş eğik kart, ilk karede Solfie) üretir:
ekranları çeker (`TelefonEkranlari`, dikey tablet `MagazaTablet`, `MagazaSolfie`; son ikisi olağan koşuda atlanır,
`-Pmagaza` ile koşar), `scripts/magaza-cerceve.py` birleştirir. Telefon 1080×1920, tablet 1500×2000; başlıklar ve kart
kesitleri betikte. `magaza/play-simge.png` (512×512, iOS simgesinden) ve `magaza/one-cikan.png` (öne çıkan görsel, 1024×500)
elle üretildi; simge ya da logo değişirse yeniden üretilir.

### Ortak veri dosyaları

iOS'tan kopyalanır, elle düzenlenmez; CI (`cekirdek-testleri.yml`) her gönderimde ve her sabah `solvato-ios` `main` ile
bayt bayt aynı olduğunu denetler: soru bankası, SMuFL, hukuk metni (`core/src/main/resources`), altın tablolar ve
`tokens.json` / `icons.json` / `ses.json` (`core/src/test/resources/Fixtures`), ekran test senaryoları
(`app/src/test/resources/senaryolar.json`), yazı tipleri Outfit ve JetBrains Mono (`app/src/main/res/font`, adlar küçük
harfe çevrilir).

## CI (GitHub Actions)

- **Çekirdek testleri** (`cekirdek-testleri.yml`): ortak dosya denetimi + `core` testleri.
- **Derleme** (`derleme.yml`): hata ayıklama APK'sı (indirilebilir çıktı olarak 7 gün durur).
- **Dahili test** (`dahili-test.yml`, elle): imzalı AAB → Google Play dahili test kanalı. Sürüm kodu 2000 + koşu
  numarası. Sırlar: `IMZA_ANAHTARI` (yükleme anahtarı .jks, base64), `IMZA_ADI`, `IMZA_SIFRESI`, `PLAY_HIZMET_HESABI`.
  Play ilk AAB'yi yalnız Console'dan elle kabul eder: ilk koşunun `solfado-aab` çıktısı indirilip Console › Dahili
  test'e yüklenir.
- **Yükleme anahtarı üret** (`anahtar-uret.yml`, elle, bir kez): yükleme anahtarını GitHub'ın makinesinde üretir; 1 gün
  duran çıktıdaki metinler yukarıdaki üç `IMZA_*` sırrına girer (solvato-ios `docs/PLAY-REHBERI.md`).

## Aşamalar

| #   | İş                                                                                                      | Durum   |
| --- | ------------------------------------------------------------------------------------------------------- | ------- |
| A0  | Repo, Gradle, CI (testler, derleme, imzalı AAB, dahili test yüklemesi), ortak dosya eşitleme betiği     | bitti   |
| A1  | `core`: SolvatoCore'un Kotlin'e taşınması, bütün testleri ve altın tablolar                             | bitti   |
| A2  | Tasarım sistemi (token, yazı tipi, ortak parçalar), sekmeler ve gezinme, geri tuşu                      | bitti   |
| A3  | Karşılama, tanıtım, Ana sayfa, soru turları, tur sonucu, kutlamalar, ses ve titreşim                    | bitti¹  |
| A4  | Öğren, İlerleme, Profil, Ayarlar, oyunlar, Ritmi Tut, öğretmen kodu, paylaşım ve haftalık rapor         | bitti   |
| A5  | Hesap (Google) ve eşitleme, kullanım verisi, Bize yaz, hatırlatıcı, widget; sunucu ve panel değişikliği | bitti   |
| A6  | Tablet düzeni, TalkBack ve yazı boyutu denetimi, performans, iOS görüntüleriyle karşılaştırma           | bitti   |
| A7  | Play kaydı, görseller, veri güvenliği, kapalı test (12 kişi × 14 gün), yayın                            | sürüyor |

¹ Karşılama ekranı (Misafir / Google) ve tanıtımdaki hatırlatma bildirimi hesapla ve hatırlatıcıyla birlikte A5'te
yapıldı.

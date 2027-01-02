# CLAUDE.md

Claude Code'un bu repoda nasıl çalışacağı. Bu repo Solfado'nun **native Android sürümü** (Kotlin + Jetpack Compose).
Ölçüt `solvato-ios` reposundaki `docs/ozellikler/android.md`; kodun yapısı ve aşamalar `README.md`'de. Ürün kararları
ve yol haritası `solvato-ios` `docs/URUN.md`'de (tek kaynak orası).

## Kiminle çalışıyorsun

- Proje sahibi **Ceren**. Kod yazmıyor; ürünü, tasarımı ve yayını o yönetiyor. Kodu ileride bir geliştirici arkadaşı
  devralacak.
- **Her zaman Türkçe yanıt ver.** Teknik terimleri gerektiği kadar kullan, ne değiştiğini ekranda göreceği haliyle anlat,
  dosya ve fonksiyon adlarını yalnızca gerekirse an.
- **Ajanlarla İngilizce:** alt ajanlara (`inceleyici` dahil) verdiğin görevleri İngilizce yaz; raporlarını da İngilizce
  iste. Ceren'e aktarırken Türkçeye çevir.
- Ceren'in bilgisayarında git, IDE ve Android Studio yok; bulut oturumlarından ve telefondan çalışıyor. Commit ve push'u
  sen yaparsın; o sonucu GitHub'da ve Google Play dahili testinde görür. Android derlemesi GitHub Actions'ta alınır.

## Repolar

- **Bu repo (`solvato-android`)**: Android, telefon + tablet. Değişiklikler buraya, `main`e.
- **`solvato-ios` referanstır**: Android, iOS uygulamasının **birebir** aynısı (ekranlar, metinler, renkler, ölçüler,
  animasyonlar, sesler, kurallar). Bilinçli farklar yalnız `android.md` "Bilinçli farklar" tablosunda; yeni bir fark
  gerekiyorsa önce Ceren'e sor ve tabloya yaz. iOS'a gelen her değişiklik buraya da yapılır.
- Eski React/Capacitor kopyası **`react-arsiv`** dalında; ona commit atma.
- **`solvato` reposu yedek: ona hiçbir şekilde dokunma.**

## Çalışma şekli

- Küçük, net istekleri doğrudan yap. Geri dönmesi zor ya da birden çok yoruma açık işlerde önce tek soru sor.
- Yeni özellik burada tasarlanmaz: önce iOS'ta (özellik dokümanı `solvato-ios` `docs/ozellikler/`), sonra buraya taşınır.
- Kod değiştiren her işi **`bitir`** becerisiyle bitir (testler, ortak dosyalar, derleme, README, commit, push).
- Bir aşama bitince main'e göndermeden önce **`inceleyici`** ajanına inceletebilirsin; yalnız doğruluk bulgularını
  düzelt.
- **Google Play'de yayında olan derleme: 2015** (commit `e5e6fc0`, 2 Ocak 2027). Yayındaki davranışı sorarken buna bak; yeni
  sürüm yayınlanınca bu satırı güncelle.
- Kanıtla konuş: "geçti" deme, komutu ve sonucunu ya da ekran görüntüsünü göster.

## Komutlar

```bash
./gradlew -p core test                       # çekirdek testleri (Linux'ta, Android SDK'sız)
python3 scripts/ortak-dosyalar.py            # ortak dosyaları ../solvato-ios'tan kopyala
python3 scripts/ortak-dosyalar.py --kontrol  # bayt bayt aynı mı (CI da bakar)
./gradlew :app:assembleDebug                 # uygulama (Android SDK gerekir; bulut oturumunda yok, CI derler)
npx prettier --write README.md               # dokümanları biçimle
```

## Kod kuralları

- **Taşıma kuralı:** her Kotlin dosyası iOS'taki karşılığının adını taşır (`Logic/Rank.swift` → `logic/Rank.kt`) ve
  aynı işi yapar. `SolvatoCore`'daki her test dosyasının `core/src/test` altında karşılığı olur, aynı girdi ve
  beklentilerle. Altın tablolar aynı çıktıyı vermeli.
- **Ham renk ve sayı yok**: tasarım değerleri `core` `Tokens.kt` / `Colors.kt`. Okunan yazıda `textFaint` kullanma.
- Mantık ve kullanıcıya görünen metinler `core`'da (testiyle); Compose dosyası yalnız çizer. TalkBack metinleri
  `core` `AccessibilityText.kt` (iOS VoiceOver metinleriyle aynı).
- Ayarlar ekranlardan **`model.editSettings { it.x = … }`** ile değiştirilir (Swift'teki `m.settings.x = …`).
  `model.settings.x = …` nesneyi yerinde değiştirir: kayıt, eşitleme bildirimi ve olay çalışmaz.
- Modeli parametre alan her Compose ekranı başta **`observedModel()`** çağırır; yoksa model değişince ekran
  yeniden çizilmez (Compose aynı nesneyi alan parçayı atlar).
- Ölçü `Space`/`Radius`/`Touch` token'larından (`Space.s4.dp`); kenar çizgisi `Hairline`. Çizim ölçüsü olan sayının bir
  üst satırına `// ölçekten değil: …` yazılır (`TokensTest.noRawSpacingInScreens`).
- **Tekrar yok**: ortak arayüz parçaları `app/.../ui/` altında, iOS'taki adlarıyla (`ExitConfirm`, `PlayChip`…).
- Dosyanın başına bir-iki satır Türkçe açıklama yaz: ne yapar, iOS'taki karşılığı.
- **Bağımlılık:** yalnız Kotlin standart kitaplığı, Android platformu ve AndroidX/Jetpack (Compose, Glance, Credential
  Manager ve Google kimlik kitaplığı, WorkManager). Başka üçüncü taraf kod, analitik ya da reklam SDK'sı **yok**. `core`'un
  çalışma zamanı bağımlılığı yok (JSON dahil kendi kodu).
- Depolama anahtarları ve JSON biçimi iOS ile **aynı**; yeniden adlandırma. Yeni anahtar `solvato_` önekiyle.
- Kullanıcıya görünen metin iOS'tan harfi harfine. Yazım kuralları iOS'takiyle aynı (%40, 0,4 sn, "öğretmen",
  "ünvan", Do Re Mi…).

## Tuzaklar

- Ortak dosyalar (`core/src/main/resources/*.json`, `core/src/test/resources/Fixtures/`,
  `app/src/test/resources/senaryolar.json`, `app/src/main/res/font/`) **elle düzenlenmez**; betik onları iOS'takiyle
  eşitler ve oraya konan başka dosyayı siler.
- `core` ayrı bir Gradle yapısı (`includeBuild`); uygulama onu `com.solvato:core` olarak kullanır.
- Ağ isteği yalnız Google'a (giriş, kullanıcının kendi Drive'ı) ve kendi sunucumuza (kimliksiz sayımlar, 60 günlük geçiş).
  **Sunucumuza kişisel veri gitmez** (`solvato-ios` `docs/ozellikler/veri-kullanici-hesabinda.md`). Başka bir şey gönderen
  özellik için önce Ceren'e sor.
- Reklam kimliği (AD_ID) izni manifestten bilerek kaldırılıyor; geri ekleme.

## Ürün ilkeleri (kısa)

- Uygulama **öğretmenle birlikte** kullanılan bir pratik aracı; dersin yerini almaz.
- Yayında **reklam yok**. Hesap isteğe bağlı (Misafir ya da Google); ilerleme kullanıcının kendi Drive'ında.
- Solfie (maskot) az görünür: tanıtım, tur sonucu, kutlama.

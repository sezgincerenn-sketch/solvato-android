---
name: bitir
description: Solfado Android'de bir değişikliği bitirme adımları — çekirdek testleri, ortak dosyalar, derleme, README, commit, push ve dahili test. Kod değiştiren her işin sonunda kullan.
---

# Değişikliği bitir

Sırayla yap; bir adım geçmezse düzelt, atlama. Atladığın adım olursa özette söyle.

1. **Çekirdek:** `./gradlew -p core test` temiz geçmeli (Linux'ta, Android SDK'sız). Mantık değiştiyse önce testine
   örnek ekle; test iOS'taki karşılığıyla aynı girdi ve beklentiyi kullanır.
2. **Ortak dosyalar:** `python3 scripts/ortak-dosyalar.py --kontrol` "aynı" demeli. Farklıysa değişiklik önce
   solvato-ios'ta yapılır, sonra `python3 scripts/ortak-dosyalar.py` ile buraya kopyalanır.
3. **Derleme:** uygulama (app, widget dahil) burada derlenmez (Android SDK indirilemiyor); gönderince GitHub Actions
   `derleme.yml` derler. Sonucuna bak (`gh api repos/sezgincerenn-sketch/solvato-android/actions/runs`), kırmızıysa
   düzelt.
4. **README:** ilgili bölümü ve aşama tablosunu güncelle. Markdown'ı `npx prettier --write` ile biçimle.
5. **Commit ve push:** her mantıksal değişiklik ayrı commit; mesaj Türkçe ("core: seri ve ünvan hesabı"). Oturumun
   çalışma dalına push et, sonra `git push origin HEAD:main` (ileri sarılamıyorsa zorlamadan dur ve Ceren'e söyle).
6. **Dahili test (uygulama değiştiyse ve sırlar girildiyse):** `dahili-test.yml`'i başlat (ref `main`); sürüm kodunu
   (2000 + koşu) özette söyle.
7. **Özet (Türkçe, kısa):** ne değişti, Ceren telefonda ne görecek, kararı gereken bir şey var mı, atlanan adım.

#!/usr/bin/env python3
# iOS ile ortak veri dosyalarını (altın tablolar, soru bankası, SMuFL, test senaryoları, tasarım değerleri, sesler,
# hukuk metni, yazı tipleri) solvato-ios'tan kopyalar ya da bayt bayt aynı olduklarını denetler. docs: solvato-ios
# docs/ozellikler/android.md "Teknik çerçeve". Bu dosyalar Android'de elle düzenlenmez: değişiklik önce iOS'ta yapılır.
#   python3 scripts/ortak-dosyalar.py                    # ../solvato-ios'tan kopyala
#   python3 scripts/ortak-dosyalar.py --kontrol          # aynı mı (CI); farklıysa hata koduyla biter
#   python3 scripts/ortak-dosyalar.py --ios /yol/solvato-ios
import argparse
import filecmp
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CORE = "ios-native/SolvatoCore"
# Yalnız Android'de olan dosyalar: müzik terimi yazı tipi (iOS'taki Times New Roman Android'de yok; android.md)
YALNIZ_ANDROID = {
    "liberationserif_regular.ttf", "liberationserif_bold.ttf", "liberationserif_italic.ttf", "liberationserif_bolditalic.ttf",
}

# (iOS yolu, Android yolu); klasörse içindeki her dosya
ESLEME = [
    (f"{CORE}/Sources/SolvatoCore/Resources/soru-bankasi.json", "core/src/main/resources/soru-bankasi.json"),
    (f"{CORE}/Sources/SolvatoCore/Resources/smufl.json", "core/src/main/resources/smufl.json"),
    (f"{CORE}/Sources/SolvatoCore/Resources/hukuk.json", "core/src/main/resources/hukuk.json"),
    (f"{CORE}/Tests/SolvatoCoreTests/Fixtures", "core/src/test/resources/Fixtures"),
    ("ios-native/SolvatoUITests/senaryolar.json", "app/src/test/resources/senaryolar.json"),
]
# Yazı tipleri: Android kaynak adları küçük harf olmalı (Outfit_700Bold.ttf → outfit_700bold.ttf)
YAZI_TIPLERI = "ios-native/Solvato/Resources/Fonts"
YAZI_HEDEF = "app/src/main/res/font"


def ciftler(ios: Path):
    for kaynak, hedef in ESLEME:
        k = ios / kaynak
        if k.is_dir():
            for f in sorted(p for p in k.rglob("*") if p.is_file()):
                yield f, ROOT / hedef / f.relative_to(k)
        else:
            yield k, ROOT / hedef
    for f in sorted((ios / YAZI_TIPLERI).glob("*.ttf")):
        yield f, ROOT / YAZI_HEDEF / f.name.lower()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--ios", default=str(ROOT.parent / "solvato-ios"))
    ap.add_argument("--kontrol", action="store_true")
    a = ap.parse_args()
    ios = Path(a.ios)
    if not (ios / CORE).is_dir():
        sys.exit(f"solvato-ios bulunamadı: {ios}")

    beklenen = set()
    sorun = []
    for k, h in ciftler(ios):
        if not k.exists():
            sorun.append(f"iOS'ta yok: {k.relative_to(ios)}")
            continue
        beklenen.add(h)
        if a.kontrol:
            if not h.exists():
                sorun.append(f"eksik: {h.relative_to(ROOT)}")
            elif not filecmp.cmp(k, h, shallow=False):
                sorun.append(f"farklı: {h.relative_to(ROOT)}")
        else:
            h.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(k, h)
    # iOS'ta silinmiş ama burada kalmış dosyalar (yalnız eşlenen klasörlerde; yalnız Android'e ait dosyalar hariç)
    for kaynak, hedef in ESLEME + [(YAZI_TIPLERI, YAZI_HEDEF)]:
        d = ROOT / hedef
        if d.is_dir():
            for f in d.rglob("*"):
                if f.is_file() and f not in beklenen and f.name not in YALNIZ_ANDROID:
                    if a.kontrol:
                        sorun.append(f"iOS'ta silinmiş: {f.relative_to(ROOT)}")
                    else:
                        f.unlink()
    if sorun:
        print("\n".join(sorun))
        sys.exit(f"{len(sorun)} ortak dosya solvato-ios ile aynı değil; `python3 scripts/ortak-dosyalar.py` çalıştır")
    print(f"{len(beklenen)} ortak dosya {'aynı' if a.kontrol else 'kopyalandı'}.")


if __name__ == "__main__":
    main()

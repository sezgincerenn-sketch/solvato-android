#!/usr/bin/env bash
# Google Play mağaza görselleri (android.md "Google Play hazırlığı"): iOS'un mağaza karelerinin (ScreenshotTests
# testMagaza 1–9) karşılığı, koyu tema. Telefon 1233×2400 (MagazaTelefon), tablet yatay 2360×1640 (TabletEkranlari).
# Çıktı magaza/telefon ve magaza/tablet altında JPEG (Play: 24 bit PNG ya da JPEG, kenar 320–3840, oran en çok 2:1).
#   scripts/magaza-gorselleri.sh
set -euo pipefail
cd "$(dirname "$0")/.."
# test adı → kare adı (iOS sırası)
KARELER=(
  "pratik:1-ana-sayfa:pratik"
  "soruNotaDogru:2-soru:soru-nota-dogru"
  "sonucTam:3-sonuc:sonuc-tam"
  "dersSol:4-ogren:ders-notes-treble"
  "ilerleme:5-ilerleme:ilerleme"
  "ritmiTut:6-ritmi-tut:ritmi-tut"
  "oyunSonucuKod:7-meydan-oku:oyun-sonucu-kod"
  "duelloOyun:8-duello:duello-oyun"
  "ogretmenKodu:9-ogretmen-kodu:ogretmen-kodu"
)
args=()
for k in "${KARELER[@]}"; do
  t=${k%%:*}
  args+=(--tests "*MagazaTelefon.$t" --tests "*TabletEkranlari.$t")
done
./gradlew :app:testDebugUnitTest -Pmagaza --rerun --max-workers=1 -q "${args[@]}"
for cihaz in telefon tablet; do
  kaynak=app/build/outputs/roborazzi/$([ $cihaz = telefon ] && echo magaza || echo tablet)
  mkdir -p magaza/$cihaz
  for k in "${KARELER[@]}"; do
    IFS=: read -r _ ad dosya <<<"$k"
    python3 - "$kaynak/$dosya-dark.png" "magaza/$cihaz/$ad.jpg" <<'PY'
import sys
from PIL import Image
Image.open(sys.argv[1]).convert("RGB").save(sys.argv[2], quality=92)
PY
  done
done
ls -la magaza/telefon magaza/tablet

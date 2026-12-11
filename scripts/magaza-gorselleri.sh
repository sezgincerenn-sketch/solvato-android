#!/usr/bin/env bash
# Google Play mağaza görselleri (android.md "Google Play hazırlığı"): iOS'un App Store karelerinin karşılığı, koyu tema,
# çerçeveli (renkli zemin, iki satır başlık, cihaz çerçevesi, büyütülmüş kart; Ceren, 11 Aralık). Önce ekranlar çekilir
# (telefon TelefonEkranlari 393×852 dp, tablet dikey MagazaTablet 820×1180 dp, Solfie MagazaSolfie), sonra
# scripts/magaza-cerceve.py birleştirir. Çıktı magaza/telefon (1080×1920) ve magaza/tablet (1500×2000), JPEG.
#   scripts/magaza-gorselleri.sh
set -euo pipefail
cd "$(dirname "$0")/.."
args=(--tests "*MagazaSolfie*")
for t in pratik soruNotaDogru sonucTam dersSol ilerleme ritmiTut oyunSonucuKod duelloOyun ogretmenKodu; do
  args+=(--tests "*TelefonEkranlari.$t" --tests "*MagazaTablet.$t")
done
./gradlew :app:testDebugUnitTest -Pmagaza --rerun --max-workers=1 -q "${args[@]}"
python3 scripts/magaza-cerceve.py

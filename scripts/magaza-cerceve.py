#!/usr/bin/env python3
# Google Play mağaza görselleri, çerçeveli (iOS App Store karelerinin Android karşılığı; Ceren, 11 Aralık): renkli
# zemin, iki satır başlık (beyaz + vurgu rengi), cihaz çerçevesinde ekran ve ekrandan büyütülüp hafif eğik duran bir
# kart. scripts/magaza-gorselleri.sh çağırır; girdi Roborazzi çıktıları (telefon: TelefonEkranlari, tablet:
# MagazaTablet, Solfie: MagazaSolfie). Çıktı magaza/telefon (1080×1920) ve magaza/tablet (1500×2000), JPEG.
#   python3 scripts/magaza-cerceve.py
import os
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

KOK = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RR = os.path.join(KOK, "app/build/outputs/roborazzi")
FONT = os.path.join(KOK, "app/src/main/res/font/outfit_800extrabold.ttf")
ZEMIN = (11, 11, 20)

# ad, ekran dosyası, başlık, vurgu satırı, parıltı rengi, vurgu rengi, kart (telefon), kart (tablet), eğim
# Kart kutuları ekranın oranıyla: (sol, üst, sağ, alt)
KARELER = [
    ("1-ana-sayfa", "pratik", "Her gün birkaç dakika", "nota okumayı öğren", (109, 40, 217), (196, 181, 253),
     (0.04, 0.29, 0.96, 0.485), (0.10, 0.255, 0.90, 0.40), 2.5),
    ("2-soru", "soru-nota-dogru", "Notayı gör,", "piyano tuşuna dokun", (4, 120, 87), (110, 231, 183),
     (0.0, 0.69, 1.0, 0.91), (0.0, 0.765, 1.0, 0.935), -1.5),
    ("3-sonuc", "sonuc-tam", "Yıldız topla,", "rekorunu kır", (180, 83, 9), (252, 211, 77),
     (0.10, 0.03, 0.90, 0.18), (0.25, 0.025, 0.75, 0.135), 2.0),
    ("4-ogren", "ders-notes-treble", "Zorlandığın konuyu", "Öğren'de çalış", (3, 105, 161), (125, 211, 252),
     (0.06, 0.52, 0.94, 0.73), (0.04, 0.405, 0.96, 0.535), -2.0),
    ("5-ilerleme", "ilerleme", "Haftanı gör,", "öğretmenine gönder", (190, 24, 93), (249, 168, 212),
     (0.03, 0.08, 0.97, 0.39), (0.03, 0.115, 0.50, 0.33), 2.0),
    ("6-ritmi-tut", "ritmi-tut", "Ritmi metronomla", "dokunarak çal", (194, 65, 12), (253, 186, 116),
     (0.04, 0.21, 0.96, 0.31), (0.27, 0.14, 0.73, 0.205), -2.5),
    ("7-meydan-oku", "oyun-sonucu-kod", "Arkadaşınla yarış,", "kim daha iyi okuyor?", (67, 56, 202), (165, 180, 252),
     (0.10, 0.495, 0.90, 0.575), (0.28, 0.355, 0.72, 0.41), 2.0),
    ("8-duello", "duello-oyun", "Aynı telefonda", "akor düellosu", (162, 28, 175), (240, 171, 252),
     (0.03, 0.59, 0.97, 0.81), (0.03, 0.645, 0.97, 0.785), -2.0),
    ("9-ogretmen-kodu", "ogretmen-kodu", "Öğretmenin kodla", "çalışmanı ayarlasın", (15, 118, 110), (94, 234, 212),
     (0.04, 0.475, 0.96, 0.66), (0.10, 0.575, 0.90, 0.675), 2.0),
]

CIHAZLAR = {
    # tuval, ekran klasörü, ekran genişliği, ekranın üstü, başlık punto, başlık üstü, satır aralığı, köşe
    "telefon": dict(boyut=(1080, 1920), klasor="telefon", ekran_g=640, ust=450, punto=96, baslik_y=120, satir=112,
                    kose=70, cerceve=16, kart_buyut=1.25),
    "tablet": dict(boyut=(1500, 2000), klasor="magaza-tablet", ekran_g=1110, ust=500, punto=124, baslik_y=110,
                   satir=146, kose=56, cerceve=14, kart_buyut=2.0),
}


def zemin(boyut, renk):
    """Üstte ortada renkli parıltı, aşağı doğru koyu zemin"""
    w, h = boyut
    k = 4
    kucuk = Image.new("RGB", (w // k, h // k), ZEMIN)
    px = kucuk.load()
    cx, cy = w / k / 2, h / k * 0.14
    r = max(w, h) / k * 0.62
    for y in range(h // k):
        for x in range(w // k):
            d = ((x - cx) ** 2 + ((y - cy) * 1.25) ** 2) ** 0.5 / r
            t = max(0.0, 1 - d) ** 1.6
            dikey = max(0.0, 1 - y / (h / k * 0.75)) * 0.35
            a = min(1.0, t + dikey * (1 - t))
            px[x, y] = tuple(int(ZEMIN[i] + (renk[i] - ZEMIN[i]) * a) for i in range(3))
    return kucuk.resize(boyut, Image.BICUBIC).filter(ImageFilter.GaussianBlur(6))


def yuvarlak_maske(boyut, r):
    m = Image.new("L", boyut, 0)
    ImageDraw.Draw(m).rounded_rectangle([0, 0, boyut[0] - 1, boyut[1] - 1], r, fill=255)
    return m


def golge(tuval, kutu, r, guc=150, bulanik=40, kayma=24):
    g = Image.new("L", tuval.size, 0)
    x0, y0, x1, y1 = kutu
    ImageDraw.Draw(g).rounded_rectangle([x0, y0 + kayma, x1, y1 + kayma], r, fill=guc)
    g = g.filter(ImageFilter.GaussianBlur(bulanik))
    tuval.paste(Image.new("RGB", tuval.size, (0, 0, 0)), (0, 0), g)


def baslik(ciz, tuval_g, metin, y, punto, renk):
    font = ImageFont.truetype(FONT, punto)
    while font.getlength(metin) > tuval_g * 0.9:
        punto -= 4
        font = ImageFont.truetype(FONT, punto)
    ciz.text((tuval_g / 2, y), metin, font=font, fill=renk, anchor="mt")


def solfie():
    s = Image.open(f"{RR}/solfie-siyah.png").convert("RGB")
    b = Image.open(f"{RR}/solfie-beyaz.png").convert("RGB")
    fark = ImageChops.subtract(b, s).convert("L")
    alfa = fark.point(lambda v: 255 - v)
    out = Image.new("RGBA", s.size)
    sp, ap, op = s.load(), alfa.load(), out.load()
    for y in range(s.height):
        for x in range(s.width):
            a = ap[x, y]
            if a < 2:
                continue
            r, g, bb = sp[x, y]
            op[x, y] = (min(255, r * 255 // a), min(255, g * 255 // a), min(255, bb * 255 // a), a)
    return out.crop(out.getbbox())


def kare(cihaz, ayar, k, maskot):
    ad, dosya, ust_satir, alt_satir, parilti, vurgu, kart_t, kart_k, egim = k
    W, H = ayar["boyut"]
    tuval = zemin((W, H), parilti)
    ciz = ImageDraw.Draw(tuval)
    baslik(ciz, W, ust_satir, ayar["baslik_y"], ayar["punto"], (255, 255, 255))
    baslik(ciz, W, alt_satir, ayar["baslik_y"] + ayar["satir"], ayar["punto"], vurgu)

    ekran = Image.open(f"{RR}/{ayar['klasor']}/{dosya}-dark.png").convert("RGB")
    eg = ayar["ekran_g"]
    eh = round(ekran.height * eg / ekran.width)
    ekran = ekran.resize((eg, eh), Image.LANCZOS)
    c = ayar["cerceve"]
    ex, ey = (W - eg) // 2, ayar["ust"]
    kutu = (ex - c, ey - c, ex + eg + c, ey + eh + c)
    golge(tuval, kutu, ayar["kose"] + c, guc=170, bulanik=50, kayma=30)
    ImageDraw.Draw(tuval).rounded_rectangle(kutu, ayar["kose"] + c, fill=(24, 24, 32),
                                            outline=tuple(int(v * 0.55) for v in vurgu), width=3)
    tuval.paste(ekran, (ex, ey), yuvarlak_maske((eg, eh), ayar["kose"]))

    # Kart: ekrandan kesit, büyütülmüş ve eğik
    x0, y0, x1, y1 = kart_t if cihaz == "telefon" else kart_k
    kesit = ekran.crop((round(x0 * eg), round(y0 * eh), round(x1 * eg), round(y1 * eh)))
    olcek = min(ayar["kart_buyut"], (W * 0.92) / kesit.width)
    kw, kh = round(kesit.width * olcek), round(kesit.height * olcek)
    kesit = kesit.resize((kw, kh), Image.LANCZOS)
    r = round(28 * W / 1080)
    pay = 80
    katman = Image.new("RGBA", (kw + 2 * pay, kh + 2 * pay), (0, 0, 0, 0))
    gol = Image.new("L", katman.size, 0)
    ImageDraw.Draw(gol).rounded_rectangle([pay, pay + 20, pay + kw, pay + kh + 20], r, fill=190)
    gol = gol.filter(ImageFilter.GaussianBlur(30))
    katman.paste(Image.new("RGBA", katman.size, (0, 0, 0, 255)), (0, 0), gol)
    katman.paste(kesit, (pay, pay), yuvarlak_maske((kw, kh), r))
    ImageDraw.Draw(katman).rounded_rectangle([pay, pay, pay + kw - 1, pay + kh - 1], r,
                                             outline=(255, 255, 255, 46), width=3)
    katman = katman.rotate(egim, resample=Image.BICUBIC, expand=True)
    merkez_x = W / 2
    merkez_y = ey + (y0 + y1) / 2 * eh
    tuval.paste(katman, (round(merkez_x - katman.width / 2), round(merkez_y - katman.height / 2)), katman)

    if maskot is not None:
        boy = round(W * (0.24 if cihaz == "telefon" else 0.22))
        m = maskot.resize((boy, round(maskot.height * boy / maskot.width)), Image.LANCZOS)
        # Başlığın altında, cihazın sağ üst köşesine oturur
        alt = ayar["baslik_y"] + ayar["satir"] + ayar["punto"] + 20
        tuval.paste(m, (ex + eg - round(boy * 0.6), max(alt, ey - round(m.height * 0.6))), m)
    return tuval


def main():
    maskot = solfie()
    for cihaz, ayar in CIHAZLAR.items():
        hedef = os.path.join(KOK, "magaza", cihaz)
        os.makedirs(hedef, exist_ok=True)
        for i, k in enumerate(KARELER):
            img = kare(cihaz, ayar, k, maskot if i == 0 else None)
            img.save(os.path.join(hedef, k[0] + ".jpg"), quality=92)
            print(cihaz, k[0], img.size)


if __name__ == "__main__":
    main()

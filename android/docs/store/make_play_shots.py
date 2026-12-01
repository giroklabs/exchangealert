"""환율알라미 Play 스크린샷(1080x1920)·그래픽 이미지(1024x500). iOS 프로 세트와 같은 노란 틀."""
import sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont
RAW, OUT, ICON = sys.argv[1], sys.argv[2], sys.argv[3]
W, H = 1080, 1920
YELLOW = (250, 199, 12); INK = (28, 24, 10); SUB = (90, 70, 5)
FONT = "/System/Library/Fonts/AppleSDGothicNeo.ttc"
def font(s, bold=True): return ImageFont.truetype(FONT, s, index=6 if bold else 2)
def mask(size, r):
    m = Image.new("L", size, 0); ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0]-1, size[1]-1), r, fill=255); return m
def shadow(c, box, r, blur=36, off=20, a=70):
    l = Image.new("RGBA", c.size, (0,0,0,0)); x0,y0,x1,y1 = box
    ImageDraw.Draw(l).rounded_rectangle((x0, y0+off, x1, y1+off), r, fill=(60,40,0,a)); c.alpha_composite(l.filter(ImageFilter.GaussianBlur(blur)))
def phone(c, shot, top, width=700, crop_top=0):
    img = Image.open(shot).convert("RGBA")
    if crop_top: img = img.crop((0, crop_top, img.width, img.height))
    img = img.resize((width, round(img.height*width/img.width)), Image.LANCZOS)
    b = 20; x = (W-width)//2
    frame = (x-b, top-b, x+width+b, top+img.height+b)
    shadow(c, frame, 96); ImageDraw.Draw(c).rounded_rectangle(frame, 96, fill=(18,18,18))
    c.paste(img, (x, top), mask(img.size, 80))
def headline(c, title, sub, top=150):
    d = ImageDraw.Draw(c); y = top
    for line in title.split("\n"):
        f = font(80); w = d.textlength(line, font=f); d.text(((W-w)/2, y), line, font=f, fill=INK); y += 104
    y += 14; f = font(40, False)
    for line in sub.split("\n"):
        w = d.textlength(line, font=f); d.text(((W-w)/2, y), line, font=f, fill=SUB); y += 56
def badge(c, text, top=64):
    d = ImageDraw.Draw(c); f = font(34); w = d.textlength(text, font=f); px, h = 30, 62; x0 = (W-w)/2-px
    d.rounded_rectangle((x0, top, x0+w+px*2, top+h), 31, fill=INK); d.text((x0+px, top+10), text, font=f, fill=YELLOW)
def base(): return Image.new("RGBA", (W, H), YELLOW+(255,))
def save(c, n): c.convert("RGB").save(f"{OUT}/phone/{n}", "PNG")

c = base(); headline(c, "목표 환율에 닿으면\n바로 알려 드려요", "22개 통화 · 상한선·하한선·변동폭 알림"); phone(c, f"{RAW}/main.png", 560); save(c, "01.png")
c = base(); headline(c, "환율 흐름을\n차트로 한눈에", "1개월~1년 추이 · 프로는 평단·목표가 선까지")
card = Image.open(f"{RAW}/chart.png").convert("RGBA").crop((42, 1447, 1038, 2284)); tw = 1000
card = card.resize((tw, round(card.height*tw/card.width)), Image.LANCZOS); x = (W-tw)//2; top = 520
shadow(c, (x, top, x+tw, top+card.height), 48); c.paste(card, (x, top), mask(card.size, 48))
phone(c, f"{RAW}/main.png", top+card.height+110, width=640); save(c, "02.png")
c = base(); headline(c, "달러 환차익\n바로 계산", "매수 기록으로 미실현·실현 손익 확인"); phone(c, f"{RAW}/calc.png", 560); save(c, "03.png")
# 위젯: 홈 화면에서 위젯 부분을 크게
c = base(); badge(c, "PRO"); headline(c, "앱을 열지 않아도\n홈 화면에서 바로", "고른 통화의 환율과 전일 대비", top=170)
wid = Image.open(f"{RAW}/widget_home.png").convert("RGBA").crop((57, 545, 519, 1131)); tw = 620
wid = wid.resize((tw, round(wid.height*tw/wid.width)), Image.LANCZOS); x = (W-tw)//2; top = 700
shadow(c, (x, top, x+tw, top+wid.height), 80); c.paste(wid, (x, top), mask(wid.size, 80))
d = ImageDraw.Draw(c); f = font(36, False); t = "장중에는 시장 환율, 그 밖에는 고시 환율"; w = d.textlength(t, font=f); d.text(((W-w)/2, top+wid.height+80), t, font=f, fill=SUB)
save(c, "04.png")
c = base(); headline(c, "받은 알림은\n한곳에 모아서", "놓친 알림도 알림 센터에서 다시 확인"); phone(c, f"{RAW}/noti.png", 560); save(c, "05.png")
c = base(); badge(c, "환율알라미 PRO"); headline(c, "한 번 결제로\n평생 사용", "구독 아님 · 광고 제거 · 위젯 · 차트 평단선", top=170); phone(c, f"{RAW}/pro.png", 640); save(c, "06.png")

# 그래픽 이미지 1024x500
g = Image.new("RGBA", (1024, 500), YELLOW+(255,)); d = ImageDraw.Draw(g)
ic = Image.open(ICON).convert("RGBA").resize((220, 220), Image.LANCZOS)
shadow(g, (90, 140, 310, 360), 50, blur=24, off=12, a=60); g.paste(ic, (90, 140), mask(ic.size, 50))
d.text((360, 150), "환율알라미", font=font(96), fill=INK)
d.text((364, 280), "목표 환율 알림 · 환율 추이 · 환차익 계산기", font=font(34, False), fill=SUB)
g.convert("RGB").save(f"{OUT}/feature-1024x500.png", "PNG")
print("ok")

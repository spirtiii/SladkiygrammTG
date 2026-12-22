# python3 splash.py — цвета системной заставки под темы: пишет res/values-v31/sg_splash.xml и таблицу в SladkiySplashColors.java
import colorsys, json, os, re
here = os.path.dirname(os.path.abspath(__file__))
main = os.path.join(here, '../../TMessagesProj/src/main')
rgb = lambda h: [int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)]
def lum(c): return sum(k * (x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4) for k, x in zip((.2126, .7152, .0722), c))
white = lambda c: 1.05 / (lum(c) + .05)
hexed = lambda c: '#%02x%02x%02x' % tuple(round(x * 255) for x in c)
def look(color, dark):
    """Фон насыщенный, того же оттенка, что тема; у светлых тем заметно светлее. Полоски на белой конфете."""
    h, s, v = colorsys.rgb_to_hsv(*rgb(color))
    s = min(1, max(s, .12) * 1.02); v = .3 if dark else .46
    while white(colorsys.hsv_to_rgb(h, s, v)) < (9.5 if dark else 6): v -= .01
    stripe = min(.86, colorsys.rgb_to_hsv(*rgb(color))[2] * 1.06)
    while white(colorsys.hsv_to_rgb(h, s, stripe)) < 3.2: stripe -= .01
    return hexed(colorsys.hsv_to_rgb(h, s, v)), hexed(colorsys.hsv_to_rgb(h, s, stripe))
rows = [(t['id'].capitalize(), t['out'][0], *look(t['out'][0], t['dark'])) for t in json.load(open(os.path.join(here, 'themes.json')))]
rows += [(n, c, *look(c, False)) for n, c in (('Teal', '#1b8f8a'), ('Grey', '#66707c'))]   # своя тема и стандартные цвета Telegram
rows = [('Violet', '#8a4ce8', '#241442', '#8a4ce8') if r[0] == 'Space' else r for r in rows]  # родной цвет иконки
xml = '''<?xml version="1.0" encoding="utf-8"?>
<!-- SladkiyGram: системная заставка в цвет темы. Файл пишет sladkiy/art/splash.py, выбирает стиль SladkiySplashColors. -->
<resources>
''' + ''.join(f'''    <style name="SgSplash.{n}" parent="Theme.TMessages.Start">
        <item name="android:windowSplashScreenBackground">{bg}</item>
        <item name="sgSplashStripe">{st}</item>
    </style>
''' for n, _, bg, st in rows) + '''    <style name="SgSplash.Monet" parent="Theme.TMessages.Start">
        <item name="android:windowSplashScreenBackground">@android:color/system_accent1_800</item>
        <item name="sgSplashStripe">@android:color/system_accent1_600</item>
    </style>
</resources>
'''
open(os.path.join(main, 'res/values-v31/sg_splash.xml'), 'w').write(xml)
path = os.path.join(main, 'java/org/telegram/messenger/SladkiySplashColors.java')
if os.path.exists(path):
    table = ''.join(f'            {{R.style.SgSplash_{n}, 0xFF{c[1:].upper()}, 0xFF{bg[1:].upper()}, 0xFF{st[1:].upper()}}},\n' for n, c, bg, st in rows)
    s = open(path).read()
    open(path, 'w').write(re.sub(r'(ALL = \{\n).*?(        \};)', lambda m: m[1] + table + m[2], s, flags=re.S))
for r in rows: print(*r)

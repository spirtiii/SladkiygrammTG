# python3 veil.py — насколько прикрыть рисунок темы цветом фона на главном экране, чтобы имена и текст чатов читались
# Числа стоят в SladkiyHome.VEIL
import json, os
import numpy as np
from PIL import Image
here = os.path.dirname(os.path.abspath(__file__))
rgb = lambda h: np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float)
def lum(c):
    c = c / 255
    c = np.where(c <= .04045, c / 12.92, ((c + .055) / 1.055) ** 2.4)
    return c @ [.2126, .7152, .0722]
def worst(text, art):
    a, b = lum(rgb(text)), lum(art)
    return np.percentile((np.maximum(a, b) + .05) / (np.minimum(a, b) + .05), 2)
for t in json.load(open(os.path.join(here, 'themes.json'))):
    art = np.asarray(Image.open(os.path.join(here, f'../../TMessagesProj/src/main/assets/sladkiy_themes/{t["id"]}.webp')).convert('RGB').resize((270, 600)), float).reshape(-1, 3)
    clear = worst(t['sub'], np.array([rgb(t['bg'])]))
    for v in np.arange(.4, .96, .02):
        mixed = art * (1 - v) + rgb(t['bg']) * v
        s, m, a = worst(t['sub'], mixed), worst(t['text'], mixed), worst(t['accent'], mixed)
        if s >= min(4, clear * .9) and m >= 7 and a >= 3.6: break
    print(f"{t['id']:10} {v:.2f}  серый {s:.2f} (на чистом фоне {clear:.2f}), имя {m:.2f}, акцент {a:.2f}")

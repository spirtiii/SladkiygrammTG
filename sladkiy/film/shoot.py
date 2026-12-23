"""Сцены ролика. Запуск: shoot.py <группа>. Каждая группа снимается на своём телефоне."""
import os, re, subprocess, sys, time, traceback; sys.path.insert(0, 'sladkiy/film')
from film import *
GROUP = sys.argv[1]; MAR, LEO, TIM = 700000002, 700000003, 700000004
p = Phone()

def begin(theme=None):
    clean_bar()
    for go in range(4):
        p.start(14); p.do('langs'); time.sleep(5); p.do('langs'); time.sleep(2); p.do('ru'); ok = False
        for _ in range(8):
            time.sleep(2)
            if p.stuck: break
            if 'в сети' in p.do('langis'): ok = True; break
        if ok: break
        print('ЕЩЁ РАЗ', go, flush=True)
    else: raise SystemExit('нет русского языка')
    # сеть выключаем до входа: иначе сервер узнаёт, что аккаунт придуманный, и приложение выходит из него
    for go in range(5):
        adb('cmd connectivity airplane-mode enable'); time.sleep(4); p.do('login'); time.sleep(3); p.start(12); p.do('online')
        if 'MainTabs' in p.do('stack'): break
        print('ВХОД НЕ УДЕРЖАЛСЯ', go, flush=True)
    else: raise SystemExit('не вошли')
    clean_bar(); p.do('prefs'); p.do('people'); p.do('fill'); p.do('short'); time.sleep(3); p.do('people'); p.do('stack')
    if theme: p.do('theme', theme); time.sleep(3)
    p.shot('begin')

def scene(f):
    try: print('=====', f.__name__, flush=True); f()
    except Exception: traceback.print_exc(); p.stuck = True
    if p.stuck or not p.alive():
        print('ПЕРЕЗАПУСК после', f.__name__, flush=True); p.shot('stuck-' + f.__name__); p.start(12); p.do('online'); p.do('people'); clean_bar()

def chat(who): p.do('chat', who); time.sleep(3)
def back(): p.do('back'); time.sleep(2)
def at(t, *a): return (t, lambda: p.do(*a))

# ---------- темы ----------
def small(name):
    import numpy as np; from PIL import Image
    return np.asarray(Image.open(f'out/{name}.png').convert('RGB').resize((54, 108))).astype(int)
def again():
    print('ЗАСТЫЛО, запускаем заново', flush=True); p.start(12); p.do('online'); p.do('people'); clean_bar(); chat(LEO)
def themes(part):
    names = p.do('themes').split(); half = names[part * 8 - 8:part * 8]
    chat(LEO); p.shot('short'); last = small('short')
    for i, n in enumerate(half):
        for go in range(2):
            p.do('theme', n); time.sleep(3); p.shot('t-' + n); now = small('t-' + n)
            if abs(now - last).mean() > 4 or go: break
            again()
        last = now; p.rec('t-' + n, 1.4, [at(.3, 'typing', LEO)] if i % 2 == 0 else []); p.do('cells', 't-' + n, True); p.shot('t-' + n)
        if n in ('ocean', 'sakura', 'neon', 'candy', 'strawberry', 'space', 'tokyo', 'aurora'):
            w = 'chatListView,chatInputViewsContainer,chatActivityEnterView,actionBar'; p.do('hide', w); time.sleep(1); p.rec('bare-' + n, 1.4); p.shot('bare-' + n); p.do('show', w); time.sleep(1)
def themes1(): themes(1)
def themes2(): themes(2)
def themes3(): themes(3)

# ---------- главный экран, заставка ----------
def homes():
    for n in ('space', 'sakura', 'tokyo', 'candy', 'ocean', 'halloween', 'aurora', 'newyear'):
        p.do('flag', 'homeArt=2'); p.do('flag', 'homeDecor=1'); p.do('theme', n); time.sleep(4); p.shot('h-' + n); p.rec('h-' + n, 1.4, [at(.1, 'swipe', '540,1500,540,1000,550'), at(.8, 'swipe', '540,1000,540,1500,500')])
def splash():
    for n in ('candy', 'neon', 'newyear'):
        p.do('theme', n); time.sleep(4); p.rec('splash-' + n, 2.4, [at(.05, 'splash')], 12)
def intro():
    for n in ('candy', 'neon', 'newyear'):
        p.do('theme', n); time.sleep(3); p.do('splashfilm', n)
    sh(f'adb pull /data/data/{P}/files/film {OUT}/splash')
def plain():
    p.do('plain', 'Blue'); time.sleep(4); p.shot('plain-home'); p.rec('plain-home', 2, [at(.4, 'swipe', '540,1500,540,900,500')]); chat(LEO); p.shot('plain-chat'); p.rec('plain-chat', 2.4, [at(.3, 'typing', LEO), at(1.3, 'in', f'{LEO}|Ок')]); p.do('cells', 'plain'); back()

# ---------- чат ----------
def deleted():
    p.do('conf', 'keepDeleted=true'); p.do('conf', 'keepEdits=true'); p.do('conf', 'deletedFaded=false'); chat(MAR); a = p.do('in', f'{MAR}|Я съела твой торт'); b = p.do('in', f'{MAR}|Буду в 18:00'); time.sleep(2)
    p.rec('deleted', 3, [at(.5, 'delete', a), at(1.6, 'edit', f'{MAR}|{b}|Буду в 21:00')]); p.shot('deleted'); p.do('cells', 'deleted'); back()
def lively():
    chat(MAR); p.rec('typing', 3, [at(.1, 'typing', MAR), at(1.2, 'in', f'{MAR}|Поезд уже в пути'), at(2, 'in', f'{MAR}|Ты где?')]); back()
def sending():
    chat(MAR); r = p.do('type', 'Уже бегу 🍬'); time.sleep(2); x, y, w, h = map(int, r.split(',')); p.shot('type')
    p.rec('send', 2, [at(.3, 'swipe', f'{x + w // 2},{y + h // 2},{x + w // 2},{y + h // 2},60'), at(.6, 'sent'), at(1.2, 'sent')]); p.do('sent'); p.shot('send'); back()
def effects():
    chat(MAR); p.do('flag', 'wordFx=true')
    for k in (1, 2, 3, 4): p.rec(f'fx{k}', 1.6, [at(.15, 'effect', k)], 8); p.shot(f'fx{k}')
    back()
def voices():
    chat(MAR); p.do('voice', MAR); time.sleep(2); p.do('voiceplay'); time.sleep(1); p.rec('voice', 2.4); p.shot('voice'); p.do('cells', 'voice'); p.do('stop'); back()
def pets():
    p.do('flag', 'pet=true'); chat(MAR); time.sleep(3); p.shot('pet'); p.do('views', 'Pet'); p.rec('pet', 3, [at(.8, 'in', f'{MAR}|Кто это у нас тут?')]); p.do('flag', 'pet=false'); back()
def homepets():
    p.do('flag', 'pet=true'); p.do('pump', 1)
    for n in ('sakura', 'space', 'mint'):
        p.do('theme', n); time.sleep(2); p.start(12); p.do('online'); p.do('people'); clean_bar(); time.sleep(2); r = p.do('views', 'SladkiyPet'); print(r); p.shot('pet-' + n); p.do('view', f'petview-{n}|SladkiyPet|0')
        x, y, w, h = map(int, r.split('\n')[0].split(' ')[0].split(',')) if r and r[0].isdigit() else (24, 1700, 252, 294); c = f'{x + w // 2},{y + h * 2 // 3}'
        p.rec('pet-' + n, 2.4, [at(.3, 'swipe', f'{c},{c},60'), at(1.3, 'in', f'{LEO}|Какой милый')], 10); p.shot('petz-' + n)
def year():
    p.do('theme', 'caramel'); print(p.do('months', MAR)); time.sleep(8); chat(MAR); time.sleep(3); p.do('timeline'); time.sleep(5); p.shot('timeline'); r = p.do('rail')
    if r and r[0].isdigit(): x, y, w, h = map(int, r.split(' ')[0].split(',')); p.rec('timeline', 2.4, [at(.2, 'swipe', f'{x + w // 2},{y + h - 20},{x + w // 2},{y + 20},1500,500')], 10); p.shot('timeline2')
def times():
    chat(MAR); p.do('timeline'); time.sleep(4); p.shot('timeline'); p.rec('timeline', 1.4); p.do('timeline'); p.do('tools'); time.sleep(3); p.shot('tools'); adb('input keyevent 4'); time.sleep(2); back()
def record():
    p.do('theme', 'neon'); time.sleep(2); chat(MAR); p.rec('record', 2.6, [at(.05, 'rec')]); p.shot('record'); p.do('text')
    p.start(12); p.do('online'); p.do('people')

# ---------- экраны мода ----------
LOOKS = {'SladkiyRulesActivity': 'lavender', 'SladkiyFindActivity': 'mint', 'SladkiyYearActivity': 'sunset', 'SladkiyPluginsActivity': 'candy', 'SladkiyVibrationActivity': 'peach', 'SladkiyLookActivity': 'sakura', 'page0': 'candy', 'page4': 'blueberry', 'page12': 'strawberry'}
def pages(): screens(('page0', 'page1', 'page3', 'page4', 'page5', 'page6', 'page7', 'page12', 'page14', 'page16'))
def tools(): screens(('SladkiyRulesActivity', 'SladkiyFindActivity', 'SladkiyYearActivity', 'SladkiyPluginsActivity', 'SladkiyVibrationActivity', 'SladkiyLookActivity'))
def screens(names):
    p.do('rules'); print(p.do('year')); time.sleep(6)
    for n in names:
        if n in LOOKS: p.do('theme', LOOKS[n]); time.sleep(3)
        p.do('open', n); time.sleep(6 if n != 'SladkiyYearActivity' else 12); p.shot('s-' + n); p.do('text')
        p.rec('s-' + n, 1.8, [at(.35, 'swipe', '540,1600,540,700,600')], 8); p.shot('s2-' + n); back()
def calm():
    """Замедленное приложение система иногда считает зависшим, и при следующем запуске оно предлагает отчёт: закрываем окно."""
    r = [z for z in (p.do('find', 'Закрыть', True) or '').split('\n') if z]
    if r: x, y, w, h = map(int, r[0].split(' ')[0].split(',')); p.do('swipe', f'{x + w // 2},{y + h // 2},{x + w // 2},{y + h // 2},60'); time.sleep(4)
def ghost():
    p.do('pump', 1); p.do('theme', 'blueberry'); time.sleep(3); p.do('open', 'page4'); time.sleep(5); calm(); r = p.do('find', 'Включить всё', True); print(r); p.shot('ghost0'); x, y, w, h = map(int, [z for z in r.split('\n') if z][0].split(' ')[0].split(',')); p.rec('ghost', 1.8, [at(.4, 'click', 'Включить всё')]); p.shot('ghost'); back()
def look():
    p.do('open', 'SladkiyLookActivity'); time.sleep(5); p.do('text'); p.rec('look', 2.6, [at(.3, 'swipe', '300,700,760,700,900,650')]); p.shot('look'); back()
def lock():
    p.do('pump', 1); p.do('theme', 'neon'); time.sleep(3); calm(); p.do('lock'); time.sleep(4); p.shot('lock'); print(adb('dumpsys window windows | grep -E "Window #|fl=|mAttrs" | head -24'), flush=True); p.do('view', 'lockview|PasscodeView|0'); p.do('views', 'Passcode'); p.do('find', '2'); p.rec('lock', 1.8, [at(.3 + .3 * i, 'swipe', f'{x},{y},{x},{y},90') for i, (x, y) in enumerate([(540, 1230), (240, 1440), (840, 1440), (540, 1650)])]); p.do('text')
    p.start(12); p.do('online'); p.do('people')

# ---------- камера ----------
REAL = GROUP == 'camera-real'
def feed(**k):
    open('feed.json', 'w').write(__import__('json').dumps(k)); m = str(os.path.getmtime('feed.json'))
    for _ in range(60):
        if os.path.exists('feed.ok') and open('feed.ok').read() == m: break
        time.sleep(1)
    time.sleep(3)
def spot(name):
    """Где на снимке белая точка: доли от чёрного круга."""
    import numpy as np; from PIL import Image
    p.shot(name); a = np.asarray(Image.open(f'out/{name}.png').convert('L')).astype(int)[300:1700]; d = a < 40; ys, xs = np.where(d); x0, x1 = np.percentile(xs, [.5, 99.5]); y0, y1 = np.percentile(ys, [.5, 99.5]); r = (x1 - x0) / 2; cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
    Y, X = np.mgrid[0:a.shape[0], 0:a.shape[1]]; w = (a > 200) & ((X - cx) ** 2 + (Y - cy) ** 2 < (r * .93) ** 2); print('круг', cx, cy + 300, r, 'точка', w.sum(), flush=True); return (X[w].mean() - cx) / r, (Y[w].mean() - cy) / r
def center():
    """Кружок показывает только часть кадра камеры. Две точки говорят, какую, и кукла встаёт ровно туда."""
    asp = 4 / 3; P = [(.5, .5), (.4, .42)]; r = []
    for i, q in enumerate(P): feed(dot=q); r.append(spot(f'dot{i}'))
    kx = (r[1][0] - r[0][0]) / (P[1][0] - P[0][0]); ky = (r[1][1] - r[0][1]) / (P[1][1] - P[0][1]); cx, cy = P[0][0] - r[0][0] / kx, P[0][1] - r[0][1] / ky; size = 2 / abs(ky); print('середина', cx, cy, 'размер', size, 2 / abs(kx) * asp, flush=True); feed(doll=[cx, cy, size * 1.04])
def masks():
    chat(MAR); p.do('mask', 0); p.do('round', 0); time.sleep(9); p.do('long'); p.shot('round0'); center(); p.shot('round1'); p.do('mask', 7); time.sleep(8); p.shot('round7'); p.do('gl'); p.do('picker'); time.sleep(4); p.shot('round8')
    order = [7, 14, 10, 1, 18, 15, 20, 13, 4, 16]
    p.rec('masks', .55 * len(order) + .3, [at(.55 * i, 'mask', m) for i, m in enumerate(order)], 6, REAL); p.shot('round2'); p.do('gl')
    p.do('picker'); time.sleep(2)
    for m in (7, 14, 10, 18, 15, 20, 21, 11, 12, 19):
        p.do('mask', m); time.sleep(4); p.rec(f'm{m}', 1.6, k=6, real=REAL); p.shot(f'm{m}')
    p.do('mask', 7); time.sleep(3); p.rec('filters', 2.4, [at(.1 + .4 * i, 'filter', f) for i, f in enumerate([8, 2, 7, 5, 6])], 6, REAL); p.do('filter', 0); p.do('round', 2); time.sleep(3); back()

# ---------- музыка и звонок ----------
def player():
    p.do('play'); time.sleep(2); p.do('seek', '.2'); p.do('player'); time.sleep(5); p.shot('player'); p.do('text'); p.rec('player', 2.6)
    if p.press('екст'): time.sleep(3); p.shot('lyrics'); p.rec('lyrics', 2)
    adb('input keyevent 4'); time.sleep(2); p.do('eq'); time.sleep(3); p.shot('eq'); p.rec('eq', 1.4); adb('input keyevent 4'); time.sleep(2); p.do('open', 'SladkiyMusicActivity'); time.sleep(5); p.shot('music'); p.rec('music', 1.4); back(); p.do('stop')
def call():
    p.do('call', MAR); time.sleep(4); p.do('callshow'); time.sleep(4); p.shot('call0'); p.rec('call0', 2); p.do('callon'); time.sleep(4); p.do('talk', 1); time.sleep(1); p.shot('call1'); p.do('text'); p.rec('call1', 2.6)
    if p.press('🍬') or p.press('Sladkiy'): time.sleep(3); p.shot('call2'); p.rec('call2', 1.4)

# ---------- VPN ----------
def vpn():
    p.do('open', 'SladkiyVpnActivity'); time.sleep(6); p.shot('vpn0'); p.rec('vpnkey', 2.4, [at(.6, 'vpnadd', 'vless://' + str(__import__('uuid').uuid4()) + '@10.0.2.2:24443?encryption=none&type=tcp&security=none#Мой сервер')]); p.shot('vpn1')
    p.rec('vpnon', 3.2, [at(.3, 'vpnstate', 1), at(1.5, 'vpnstate', 2)], 12); p.do('vpn'); p.shot('vpn2'); p.do('text'); p.rec('vpnlive', 2, k=12); p.do('vpnstate', 0); back(); time.sleep(2)
    p.rec('vpnhome', 2.4, [at(.4, 'vpnstate', 1), at(1.2, 'vpnstate', 2)]); p.shot('vpnhome')

# ---------- планшет ----------
def tablet():
    for n in ('mint', 'ocean', 'tokyo', 'sakura'):
        p.do('theme', n); time.sleep(3); chat(LEO); p.shot('tab-' + n); p.snaps('tab-' + n, 1.6, [at(.4, 'typing', LEO), at(1.1, 'in', f'{LEO}|И на планшете тоже')])

ALL = {'private': ('blueberry', [lock]), 'life': ('sakura', [year, homepets]), 'sound': ('strawberry', [voices, record]), 'intro': ('candy', [plain, intro]), 'themes1': ('candy', [themes1]), 'themes2': ('candy', [themes2]), 'themes3': ('candy', [themes3]), 'home': ('candy', [homes, splash, plain]), 'chat': ('strawberry', [deleted, lively, sending, effects]), 'chat2': ('strawberry', [pets, times, voices, record]),
       'screens': ('space', [tools, look]), 'screens2': ('space', [ghost, lock, pages]), 'camera': ('lavender', [masks]), 'camera-real': ('lavender', [masks]), 'camera-hd': ('lavender', [masks]), 'call': ('sunset', [player, call]), 'vpn': ('aurora', [vpn]), 'tablet': ('mint', [tablet]), 'tablet2': ('ocean', [tablet]), 'voip': ('sunset', [call]), 'voip2': ('neon', [call]), 'private2': ('sakura', [lock])}
theme, todo = ALL[GROUP]; begin(theme)
for f in todo: scene(f)

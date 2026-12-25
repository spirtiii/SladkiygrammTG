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
    if GROUP in ('photo13', 'photo13b', 'call13', 'menub', 'hundb'): # языки перевода скачиваются один раз, пока есть сеть
        for _ in range(45):
            if 'жду' not in p.do('models'): break
            time.sleep(4)
    # сеть выключаем до входа: иначе сервер узнаёт, что аккаунт придуманный, и приложение выходит из него
    for go in range(5):
        adb('cmd connectivity airplane-mode enable'); time.sleep(4); p.do('login'); time.sleep(3); p.start(12); p.do('online')
        if 'MainTabs' in p.do('stack'): break
        print('ВХОД НЕ УДЕРЖАЛСЯ', go, flush=True)
    else: raise SystemExit('не вошли')
    clean_bar(); p.do('prefs'); p.do('people'); p.do('fill'); p.do('short'); time.sleep(3); p.do('people'); p.do('stack')
    if GROUP[-1] == 'b' or GROUP == 'home13': p.do('nohints'); p.do('motion', 'motionBlur=0')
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

# ---------- 13.0 ----------
def xy(cmd, arg='', n=0):
    """Середина найденного на экране: «x,y», или пусто."""
    l = [z for z in (p.do(cmd, arg, True) or '').split('\n') if z and z[0].isdigit()]
    if len(l) <= n: print('НЕТ НА ЭКРАНЕ', cmd, arg, flush=True); return ''
    x, y, w, h = map(int, l[n].split(' ')[0].split(',')); return f'{x + w // 2},{y + h // 2}'
def hit(t, c): return at(t, 'swipe', f'{c},{c},60')
def tapp(c): p.do('swipe', f'{c},{c},60'); time.sleep(2)
def ready(key, sec=60):
    for _ in range(sec // 2):
        g = p.do('got', '', True)
        if key + '=' in g and key + '=жду' not in g: break
        time.sleep(2)
    print('ГОТОВО', key, g[-700:], flush=True)
YON = 700000010
def signs():
    """Перевод текста на фото: настоящий просмотр фото, меню и сам перевод."""
    p.do('pump', 1)
    for n, who, say in (('sperr', LEO, 'Что тут написано? 😅'), ('danger', TIM, 'Тут можно гулять?')):
        p.do('translate', n); ready('перевод ' + n); chat(who); p.do('photo', f'{who}|{n}|{say}'); time.sleep(4); p.shot('sign-' + n); a = p.do('photoat'); c = ','.join(a.split(',')[:2])
        if not c[0].isdigit(): continue
        # проба: где кнопка меню и пункт перевода
        tapp(c); time.sleep(3); p.shot('sign-open-' + n); p.do('viewermenu'); time.sleep(3); p.shot('sign-menu-' + n); m = xy('find', 'Перевести текст'); p.do('text'); adb('input keyevent 4'); time.sleep(2); p.do('closephoto'); time.sleep(3); p.shot('sign-closed-' + n)
        if not m: continue
        p.rec('sign-' + n, 4.4, [hit(.5, c), at(1.4, 'viewermenu'), hit(2.1, m)]); time.sleep(3); p.shot('sign-done-' + n); p.do('closephoto'); time.sleep(2); back()
def clean():
    """Чистое фото: редактор перед отправкой, кнопка с каплей, найденное закрыто."""
    p.do('pump', 1); p.do('cleanfile', 'card'); ready('чисто card', 120); chat(LEO); p.do('editor', 'card'); time.sleep(6); p.shot('clean0'); l = [z for z in (p.do('views', 'ImageView', True) or '').split('\n') if z]; print('\n'.join(l), flush=True); p.do('text')
    d = p.do('field', 'PhotoViewer|sgCleanItem'); c = ','.join(str(v) for v in (lambda x, y, w, h: (x + w // 2, y + h // 2))(*map(int, d.split(',')))) if d and d[0].isdigit() else ''
    if not c: return
    p.rec('clean', 5, [hit(.7, c)]); time.sleep(8); p.shot('clean1'); p.do('text'); g = xy('find', 'Готово')
    if g: p.rec('cleanok', 2.4, [hit(.4, g)]); time.sleep(3); p.shot('clean2')
    p.do('closephoto'); time.sleep(2)
def guards():
    p.do('pump', 1); p.do('flag', 'guard=true'); chat(TIM)
    p.do('in', f'{TIM}|Тебе подарили Premium на год! Забери до вечера: https://telegram-podarok.example'); time.sleep(3); p.shot('link0'); p.rec('link', 2.6, [at(.7, 'link', 'https://telegram-podarok.example')]); p.shot('link1'); p.do('text'); adb('input keyevent 4'); time.sleep(2); back()
    TWIN, SUP = 700000011, 700000012
    p.do('in', f'{TWIN}|Привет! Это мой новый номер'); p.do('in', f'{TWIN}|Скинь 200 € до завтра, очень надо'); time.sleep(2); p.do('people'); p.rec('twin', 3, [at(.3, 'chat', TWIN)]); time.sleep(2); p.shot('twin'); p.do('text'); adb('input keyevent 4'); time.sleep(2); p.shot('twin2'); back()
    p.do('in', '777000|Код для входа в Telegram: 52816. Не давайте код никому, даже если его требуют от имени Telegram!'); p.do('in', f'{SUP}|Это поддержка Telegram. Пришлите код из сообщения, иначе аккаунт удалят'); time.sleep(3); p.do('people'); chat(SUP); time.sleep(2); p.shot('code0'); adb('input keyevent 4') if xy('find', 'Понятно') else None; time.sleep(2)
    c = p.do('type', '52816'); time.sleep(2); p.shot('code1')
    if c and c[0].isdigit(): x, y, w, h = map(int, c.split(',')); p.rec('code', 2.6, [hit(.6, f'{x + w // 2},{y + h // 2}')]); p.shot('code2'); p.do('text')
def talk13():
    """Субтитры: экран и перевод настоящие, а фразы вписаны рукой: движок речи раздаёт сервер Telegram, без входа его нет."""
    p.do('flag', 'callCaptions=true'); p.do('flag', 'captionsTranslate=true'); p.do('call', YON); time.sleep(4); p.do('callshow'); time.sleep(4); p.do('callon'); time.sleep(4); p.do('talk', 1); time.sleep(2); p.shot('cap0'); p.do('text')
    A = ['Hallo!', 'Hallo! Wir treffen uns', 'Hallo! Wir treffen uns morgen um acht', 'Hallo! Wir treffen uns morgen um acht am Bahnhof.']; B = ['Bring bitte', 'Bring bitte warme', 'Bring bitte warme Schuhe mit!']
    for i, t in enumerate(A + B): p.do('cap', f'{900 + (i >= len(A))}|{int(i in (len(A) - 1, len(A + B) - 1))}|{t}'); time.sleep(2)
    time.sleep(2); p.shot('cap1'); p.do('text'); time.sleep(22)
    acts = [at(.4 + .42 * i, 'cap', f'1|{int(i == len(A) - 1)}|{t}') for i, t in enumerate(A)] + [at(2.7 + .42 * i, 'cap', f'2|{int(i == len(B) - 1)}|{t}') for i, t in enumerate(B)]
    p.rec('cap', 5, acts, 10); p.shot('cap2')
NEW = ('park', 'jungle', 'cafe', 'pixel', 'castle')
def fresh():
    """Пять новых тем: чат и главный экран."""
    p.do('pump', 1); p.do('flag', 'homeArt=2'); p.do('flag', 'homeDecor=1')
    for n in NEW:
        p.do('theme', n); time.sleep(3); who = p.do('say13', n); time.sleep(2); chat(who); p.shot('n-' + n); p.rec('n-' + n, 2.4, [at(.4, 'typing', who)]); p.do('cells', 'n-' + n, True); back()
        p.shot('nh-' + n); p.rec('nh-' + n, 1.4, [at(.1, 'swipe', '540,1500,540,1000,550'), at(.8, 'swipe', '540,1000,540,1500,500')])
def icons():
    p.do('pump', 1); p.do('theme', 'castle'); time.sleep(3); p.do('icons'); time.sleep(5); p.shot('icons0'); p.do('text'); p.rec('icons', 3, [at(.4, 'swipe', '540,1700,540,900,700'), at(1.5, 'swipe', '540,1700,540,900,700')]); p.shot('icons1'); adb('input keyevent 4'); time.sleep(2)
    for n in ('DEFAULT', 'SG_PARK', 'SG_CASTLE', 'SG_PIXEL', 'SG_CAFE', 'SG_JUNGLE'):
        p.do('icon', n); time.sleep(6); adb('input keyevent 3'); time.sleep(3); p.swipe(540, 1900, 540, 500, 350); time.sleep(4); p.shot('phone-' + n); adb('input keyevent 3'); time.sleep(2); adb(f'am start -n $(cmd package resolve-activity --brief -c android.intent.category.LAUNCHER {P} | tail -1)'); time.sleep(5)

def signs2(only=None):
    """Таблички переводит само приложение. Переводчику на виртуальном телефоне нужно несколько настоящих секунд, поэтому кнопку нажимаем заранее."""
    L = [x for x in (('menu', LEO, 'Что тут написано? 😅'), ('hund', TIM, 'А тут что?')) if only in (None, x[0])]
    for x in L: p.do('translate', x[0]); ready('перевод ' + x[0], 40)
    for n, who, say in L:
        chat(who); p.do('photo', f'{who}|{n}|{say}'); time.sleep(5); p.shot('sign-' + n); a = p.do('photoat'); c = ','.join(a.split(',')[:2]); p.do('pump', 1)
        p.rec('open-' + n, 1.6, [hit(.4, c)]); p.do('pump', 0); time.sleep(3); p.shot('open-' + n); p.do('viewermenu'); time.sleep(3); p.shot('menu-' + n); p.do('phototr'); time.sleep(20); p.shot('done-' + n); p.do('closephoto'); time.sleep(3); back()
def clean2():
    p.do('cleanfile', 'card'); ready('чисто card', 120); chat(LEO); p.do('editor', 'card'); time.sleep(6); p.shot('clean0'); p.do('pump', 1); d = p.do('field', 'PhotoViewer|sgCleanItem'); x, y, w, h = map(int, d.split(',')); p.rec('clean', 5, [hit(.7, f'{x + w // 2},{y + h // 2}')]); time.sleep(8); p.shot('clean1'); p.do('text'); g = xy('find', 'Готово')
    if g: p.rec('cleanok', 2.4, [hit(.4, g)]); time.sleep(3); p.shot('clean2')
    p.do('pump', 0); p.do('closephoto'); time.sleep(2)
def twin2():
    TWIN = 700000011; p.do('flag', 'guard=true'); p.do('in', f'{TWIN}|Привет! Это мой новый номер'); p.do('in', f'{TWIN}|Скинь 200 € до завтра, очень надо'); time.sleep(2); p.do('people'); chat(TWIN); time.sleep(4); p.shot('twin0'); p.do('text')
    if xy('find', 'Понятно'): adb('input keyevent 4'); time.sleep(3)
    p.do('pump', 1); p.rec('twin', 3, [at(.6, 'guard')]); p.shot('twin1'); p.do('text'); adb('input keyevent 4'); time.sleep(2); p.do('pump', 0); back()
    chat(TIM); p.do('in', f'{TIM}|Тебе подарили Premium на год! Забери до вечера: https://telegram-podarok.example'); time.sleep(4); p.do('pump', 1); p.rec('link', 2.6, [at(.7, 'link', 'https://telegram-podarok.example')]); p.shot('link1')
def homes2():
    p.do('flag', 'homeArt=2'); p.do('flag', 'homeDecor=1')
    for n in NEW:
        p.do('pump', 0); p.do('theme', n); time.sleep(6); p.shot('nh-' + n); p.do('pump', 1); p.rec('nh-' + n, 1.6, [at(.1, 'swipe', '540,1500,540,1000,550'), at(.9, 'swipe', '540,1000,540,1500,500')])
    p.do('pump', 0); p.do('theme', 'park'); time.sleep(3); chat(LEO); time.sleep(3); p.do('pump', 1); p.shot('n-park'); p.rec('n-park', 2.4, [at(.4, 'typing', LEO)])

def check1301():
    """Проверка 13.0.1: двойник предупреждает сам при обычном открытии чата, пароль закрыт строкой ниже подписи."""
    TWIN = 700000011; p.do('flag', 'guard=true'); p.do('in', f'{TWIN}|Привет! Это мой новый номер'); time.sleep(2); p.do('people')
    p.do('chat', TWIN); time.sleep(9); p.shot('twin-first'); p.do('text'); print('ДВОЙНИК', bool(xy('find', 'Понятно')), flush=True); adb('input keyevent 4'); time.sleep(2); back()
    p.do('chat', TWIN); time.sleep(3); p.shot('twin-again'); p.do('text'); back()
    p.do('cleanfile', 'card2'); ready('чисто card2', 120)

# ---------- ролики-истории: экран ниже и крупнее, чтобы переписка читалась на телефоне и не пряталась под подписью TikTok ----------
def tall(on=True):
    adb('wm size 1080x1296' if on else 'wm size reset'); adb('wm density 470' if on else 'wm density reset'); time.sleep(3)
def ask(who, text): return p.do('in', f'{who}|{text}')
def restart(theme):
    p.start(12); p.do('online'); p.do('people'); clean_bar(); p.do('nohints'); p.do('motion', 'motionBlur=0'); p.do('theme', theme); time.sleep(4)
def story():
    """Друг удалил сообщение, а оно осталось."""
    tall(); restart('tokyo'); p.do('conf', 'keepDeleted=true'); p.do('conf', 'deletedFaded=false'); chat(TIM); p.do('read', TIM); p.do('out', f'{TIM}|Давай! Как там моя приставка?'); p.do('read', TIM); time.sleep(3); p.shot('st0'); p.do('text'); p.do('pump', 1)
    p.rec('st0', 1.4); box = []
    p.rec('st1', 2.2, [at(.1, 'typing', TIM), (.9, lambda: box.append(ask(TIM, 'Я пролил на неё борщ')))]); p.shot('st1')
    p.rec('st2', 2, [(.3, lambda: p.do('delete', box[0]))]); p.shot('st2')
    p.rec('st3', 2.6, [at(.1, 'typing', TIM), at(1.2, 'in', f'{TIM}|Отлично! Работает как новая')]); p.shot('st3')
    line = 'А борщ вкусный был?'; r = []
    p.rec('st4', 3, [(.1 + i * .09, lambda k=i: r.append(p.do('type', line[:k + 1]))) for i in range(1, len(line), 2)] + [(1.5, lambda: p.do('type', line))]); p.shot('st4'); r = p.do('type', line); time.sleep(1); x, y, w, h = map(int, r.split(',')); c = f'{x + w // 2},{y + h // 2}'
    p.rec('st5', 2, [hit(.3, c), at(.6, 'sent'), at(.9, 'sent'), at(1.3, 'read', TIM)]); p.do('sent'); p.do('read', TIM); p.shot('st5'); p.do('text')
    p.rec('st6', 2.6, [at(.1, 'typing', TIM)]); p.shot('st6'); p.do('typing', TIM)
    p.rec('st7', 2, [at(.3, 'in', f'{TIM}|КАК ТЫ УЗНАЛ 😱')]); p.shot('st7'); p.do('cells', 'story'); p.do('pump', 0); back(); tall(False)
def twins():
    """Две Марины: у одной вся переписка на месте, вторая — двойник."""
    TWIN = 700000011; tall(); restart('lavender'); p.do('flag', 'guard=true'); p.do('flag', 'homeArt=0'); ask(TWIN, 'Привет! Как твои дела?'); time.sleep(1); ask(MAR, 'Выручи! Очень срочно'); time.sleep(3); p.do('people'); p.shot('tw0'); p.do('text')
    rows = [z.split(' ')[0] for z in p.do('views', 'DialogCell').split('\n') if z and z[0].isdigit()]; print('СТРОКИ', rows[:4], flush=True); mid = []
    for r in rows[:2]: x, y, w, h = map(int, r.split(',')); mid.append(f'{x + w // 2},{y + h // 2}')
    p.do('pump', 1); p.rec('tw0', 2.4); p.rec('tw1', 2.4, [hit(.3, mid[0])]); time.sleep(3); p.shot('tw1'); p.do('text'); p.rec('tw1b', 2.6, [at(.1, 'typing', MAR), at(1.1, 'in', f'{MAR}|Забери мой торт до шести')]); p.shot('tw1b'); back(); time.sleep(3); p.shot('tw2-home')
    rows = [z.split(' ')[0] for z in p.do('views', 'DialogCell').split('\n') if z and z[0].isdigit()]; x, y, w, h = map(int, rows[1].split(','))
    p.rec('tw2', 4, [hit(.3, f'{x + w // 2},{y + h // 2}')]); p.shot('tw2'); p.do('text'); g = xy('find', 'Понятно')
    if g: p.rec('tw3', 1.6, [hit(.3, g)]); time.sleep(2)
    p.shot('tw3'); p.rec('tw4', 3, [at(.1, 'typing', TWIN), at(.9, 'in', f'{TWIN}|Это мой новый номер'), at(1.9, 'in', f'{TWIN}|Скинь 300 € до завтра, верну!')]); time.sleep(1); p.shot('tw4'); p.do('text'); p.do('pump', 0); back(); tall(False)
def desk():
    """Фото стола, на котором пять вещей нельзя показывать."""
    p.do('cleanfile', 'desk'); ready('чисто desk', 120); chat(LEO); p.do('editor', 'desk'); time.sleep(6); p.shot('dk0'); p.do('pump', 1); d = p.do('field', 'PhotoViewer|sgCleanItem'); x, y, w, h = map(int, d.split(',')); print('КНОПКА', d, flush=True)
    p.rec('dk', 5, [hit(.7, f'{x + w // 2},{y + h // 2}')]); time.sleep(8); p.shot('dk1'); p.do('text'); g = xy('find', 'Готово')
    if g: p.rec('dkok', 2.4, [hit(.4, g)]); time.sleep(3); p.shot('dk2')
    p.do('pump', 0); p.do('closephoto'); time.sleep(2)

# ---------- ролик про все функции ----------
def paper(name, theme, what='open', arg=None, sec=1.5, wait=5, acts=None, k=8, clean=True):
    """Один экран: открыть, дать прорисоваться, снять с прокруткой."""
    if theme: p.do('theme', theme); time.sleep(3)
    p.do(what, name if arg is None else arg); time.sleep(wait); clean and calm(); p.shot('f-' + name); p.do('text')
    p.rec('f-' + name, sec, acts if acts is not None else [at(.3, 'swipe', '540,1600,540,900,600')], k); p.shot('f2-' + name)
def set1():
    for n, t in (('page4', 'blueberry'), ('page9', 'dark'), ('page1', 'candy'), ('page2', 'lavender'), ('page3', 'space'), ('page10', 'sakura'), ('page11', 'ocean')): paper(n, t); back()
def set2():
    for n, t in (('page6', 'mint'), ('page14', 'neon'), ('page15', 'peach'), ('page12', 'strawberry'), ('page16', 'halloween'), ('page17', 'matcha'), ('page5', 'tokyo'), ('page8', 'aurora')): paper(n, t); back()
def report():
    """Окна в чате: у них есть своя кнопка «Закрыть», поэтому calm() здесь не зовём."""
    p.do('conf', 'keepDeleted=true'); p.do('theme', 'jungle'); print(p.do('months', MAR)); time.sleep(8); chat(MAR); time.sleep(2)
    paper('stats', None, 'stats', MAR, acts=[], wait=7, clean=False); adb('input keyevent 4'); time.sleep(3)
    p.do('theme', 'castle'); time.sleep(3); paper('recap', None, 'recap', '', acts=[], wait=5, clean=False); adb('input keyevent 4'); time.sleep(3); print('СТЕК', p.do('stack'))
    paper('tools', None, 'tools', '', acts=[], wait=3, clean=False)
def archive():
    p.do('conf', 'keepDeleted=true'); p.do('conf', 'keepEdits=true'); p.do('theme', 'cotton'); time.sleep(3); chat(MAR); a = [ask(MAR, t) for t in ('Я съела твой торт', 'Никому не говори')]; b = ask(MAR, 'Буду в 18:00'); time.sleep(2); p.do('edit', f'{MAR}|{b}|Буду в 21:00'); p.do('delete', ','.join(a)); time.sleep(2); back()
    chat(LEO); a = [ask(LEO, t) for t in ('Это я разбил вазу', 'Не читай это')]; time.sleep(2); p.do('delete', ','.join(a)); time.sleep(3); back()
    for n, t in (('SladkiyArchiveActivity', 'cotton'), ('SladkiyHiddenActivity', 'watermelon'), ('SladkiyDoubleActivity', 'rain')): paper(n, t, acts=[], clean=False); back()
def more2():
    p.do('theme', 'sunset'); time.sleep(3); chat(MAR); paper('shot', None, 'shotpic', 5, wait=8, acts=[]); back(); back()
    for n in ('sakura', 'pixel'): p.do('theme', n); time.sleep(3); p.do('profile', MAR); time.sleep(5); p.shot('f-profile-' + n); p.do('text'); p.rec('f-profile-' + n, 1.6, [at(.3, 'swipe', '540,1100,540,1500,500')], 8); p.shot('f2-profile-' + n); back()
    p.do('theme', 'desert'); time.sleep(3); p.do('play'); time.sleep(2); p.do('eq'); time.sleep(4); p.shot('f-eq'); p.do('text'); p.rec('f-eq', 1.5, [at(.2, 'swipe', '250,1500,250,1350,400'), at(.8, 'swipe', '540,1450,540,1600,400')], 8); p.shot('f2-eq'); adb('input keyevent 4'); time.sleep(2)
    paper('SladkiyMusicActivity', 'desert'); back(); p.do('stop')
def calls():
    p.do('call', MAR); time.sleep(4); p.do('callshow'); time.sleep(4); p.do('callon'); time.sleep(4); p.do('talk', 1); time.sleep(1); p.shot('cp0'); print(p.do('callpanel')); time.sleep(3)
    for i in range(3): p.do('calltab', i); time.sleep(2); p.shot(f'cp-{i}'); p.do('text')
    p.do('calltab', 0); time.sleep(1); p.do('callpanel'); time.sleep(2); p.rec('cp', 4.2, [at(.2, 'callpanel'), at(1.6, 'calltab', 1), at(2.9, 'calltab', 2)], 10)

def recap():
    p.do('theme', 'castle'); time.sleep(3); chat(LEO)
    for w, t in (('in', 'Поезд в субботу в 9:40, встречаемся у главного входа в девять'), ('in', 'Палатку берёт Тимур, с тебя спальник и фонарик'), ('out', 'Ок, возьму ещё плед и термос с чаем'), ('in', 'На озере обещают дождь до обеда, так что возьми дождевик'), ('out', 'А кто берёт еду?'), ('in', 'Еду купим по дороге, скидываемся по 20 евро')): p.do(w, f'{LEO}|{t}'); time.sleep(.5)
    time.sleep(3); p.shot('recap0'); paper('recap', None, 'recap', '', acts=[], wait=6, clean=False)
def pins():
    p.do('theme', 'lavender'); time.sleep(3); p.shot('pin0'); print(p.do('pinall')); time.sleep(4); p.shot('pins'); p.do('text'); p.rec('pins', 1.6, [at(.3, 'swipe', '540,1500,540,1000,600')], 8); p.shot('pins2')
def splits():
    """Два чата рядом: система сама делит экран. Второе окно открывает приложение, как по кнопке в меню чата."""
    p.do('theme', 'ocean'); time.sleep(3); chat(LEO); p.do('split', MAR); time.sleep(9); p.shot('split0'); p.do('stack'); adb('dumpsys activity activities | grep -iE "ResumedActivity|windowingMode=multi" | head -5'); p.rec('split', 2, [at(.4, 'typing', LEO), at(1, 'in', f'{LEO}|Два чата сразу')], 8); p.shot('split1')
def shapes():
    p.do('theme', 'candy'); time.sleep(3); p.do('home'); time.sleep(3)
    for i in range(4): p.do('flag', f'avatarShape={i}'); p.do('home'); time.sleep(3); p.shot(f'shape{i}')
    p.do('flag', 'avatarShape=1'); p.do('flag', 'compact=true'); restart('lavender'); p.shot('compact'); p.rec('compact', 1.2, [at(.2, 'swipe', '540,1500,540,1000,500')], 8); p.do('flag', 'compact=false')
    p.do('flag', 'swipeRepeat=true'); chat(LEO); p.shot('rep0'); p.rec('repeat', 1.6, [at(.2, 'swipe', '900,1500,420,1500,700,200')], 10); p.shot('rep1')

ALL = {'recapb': ('castle', [recap]), 'pinsb': ('lavender', [pins]), 'splitb': ('ocean', [splits]), 'shapeb': ('candy', [shapes]), 'setb': ('candy', [set1]), 'set2b': ('mint', [set2]), 'reportb': ('jungle', [report]), 'archb': ('cotton', [archive]), 'more2b': ('sunset', [more2]), 'callb': ('ocean', [calls]), 'storyb': ('tokyo', [story]), 'twinsb': ('lavender', [twins]), 'deskb': ('candy', [desk]), 'checkb': ('candy', [check1301]), 'menub': ('cafe', [lambda: signs2('menu')]), 'hundb': ('cafe', [lambda: signs2('hund')]), 'cleanb': ('cafe', [clean2]), 'photo13b': ('cafe', [signs2, clean2]), 'guard13b': ('candy', [twin2]), 'home13': ('park', [homes2]), 'photo13': ('dark', [signs, clean]), 'guard13': ('candy', [guards]), 'call13': ('castle', [talk13]), 'new13': ('park', [fresh]), 'icons13': ('castle', [icons]), 'private': ('blueberry', [lock]), 'life': ('sakura', [year, homepets]), 'sound': ('strawberry', [voices, record]), 'intro': ('candy', [plain, intro]), 'themes1': ('candy', [themes1]), 'themes2': ('candy', [themes2]), 'themes3': ('candy', [themes3]), 'home': ('candy', [homes, splash, plain]), 'chat': ('strawberry', [deleted, lively, sending, effects]), 'chat2': ('strawberry', [pets, times, voices, record]),
       'screens': ('space', [tools, look]), 'screens2': ('space', [ghost, lock, pages]), 'camera': ('lavender', [masks]), 'camera-real': ('lavender', [masks]), 'camera-hd': ('lavender', [masks]), 'call': ('sunset', [player, call]), 'vpn': ('aurora', [vpn]), 'tablet': ('mint', [tablet]), 'tablet2': ('ocean', [tablet]), 'voip': ('sunset', [call]), 'voip2': ('neon', [call]), 'private2': ('sakura', [lock])}
theme, todo = ALL[GROUP]; begin(theme)
for f in todo: scene(f)

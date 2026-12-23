"""Сцены ролика. Запуск: shoot.py <группа>. Каждая группа снимается на своём телефоне."""
import os, re, sys, time, traceback; sys.path.insert(0, 'sladkiy/film')
from film import *
GROUP = sys.argv[1]; MAR, LEO, TIM = 700000002, 700000003, 700000004
p = Phone()

def begin(theme=None):
    clean_bar(); p.start(14)
    p.do('langs'); time.sleep(6); p.do('langs'); time.sleep(2); p.do('ru')
    for _ in range(12):
        time.sleep(3)
        if 'в сети' in p.do('langis'): break
    if GROUP == 'vpn': print(sh('for n in 149.154.160.0/20 91.108.0.0/16 91.105.192.0/23 185.76.151.0/24 95.161.64.0/20; do sudo iptables -I OUTPUT -d $n -j REJECT; done; sudo iptables -L OUTPUT -n | head'))
    else: adb('cmd connectivity airplane-mode enable')
    p.do('login'); time.sleep(3); p.start(12); clean_bar(); p.do('online'); p.do('prefs'); p.do('people'); p.do('fill'); p.do('short'); time.sleep(3); p.do('people'); p.do('stack')
    if theme: p.do('theme', theme); time.sleep(3)
    p.shot('begin')

def scene(f):
    try: print('=====', f.__name__, flush=True); f()
    except Exception: traceback.print_exc(); p.stuck = True
    if p.stuck:
        print('ПЕРЕЗАПУСК после', f.__name__, flush=True); p.stuck = False; p.shot('stuck-' + f.__name__); p.start(12); p.do('online'); p.do('people'); clean_bar()

def chat(who): p.do('chat', who); time.sleep(3)
def back(): p.do('back'); time.sleep(2)
def at(t, *a): return (t, lambda: p.do(*a))

# ---------- темы ----------
def themes(part):
    names = p.do('themes').split(); half = names[:12] if part == 1 else names[12:]
    chat(LEO); p.shot('short')
    for i, n in enumerate(half):
        p.do('theme', n); time.sleep(3); p.rec('t-' + n, 1.4, [at(.45, 'in', f'{LEO}|Вау')] if i % 3 == 0 else []); p.do('cells', 't-' + n, True); p.shot('t-' + n)
def themes1(): themes(1)
def themes2(): themes(2)

# ---------- главный экран, заставка ----------
def homes():
    for n in ('space', 'sakura', 'tokyo', 'candy', 'ocean', 'halloween', 'aurora', 'newyear'):
        p.do('flag', 'homeArt=2'); p.do('flag', 'homeDecor=1'); p.do('theme', n); time.sleep(4); p.rec('h-' + n, 1.2); p.shot('h-' + n)
def splash():
    for n in ('candy', 'neon'):
        p.do('theme', n); time.sleep(4); d = p.spawn(); p.pace(8)
        proc = subprocess.Popen(['adb', 'shell', f'screenrecord --bit-rate 24000000 --time-limit 32 /sdcard/s.mp4']); time.sleep(1); d.resume(p.pid); proc.wait(); sh(f'adb pull /sdcard/s.mp4 {OUT}/splash-{n}-x8.mp4'); p.shot('splash-' + n); p.pace(1); time.sleep(2); p.do('online'); p.do('people')
def plain():
    p.do('plain', 'Day'); time.sleep(4); p.shot('plain-home'); p.rec('plain-home', 2, [(.4, lambda: p.swipe(540, 1500, 540, 900, 2500))]); chat(LEO); p.shot('plain-chat'); p.rec('plain-chat', 2.4, [at(.3, 'typing', LEO), at(1.3, 'in', f'{LEO}|Ок')]); p.do('cells', 'plain'); back()

# ---------- чат ----------
def deleted():
    p.do('conf', 'keepDeleted=true'); p.do('conf', 'keepEdits=true'); p.do('conf', 'deletedFaded=true'); chat(MAR); a = p.do('in', f'{MAR}|Я съела твой торт'); b = p.do('in', f'{MAR}|Буду в 18:00'); time.sleep(2)
    p.rec('deleted', 3, [at(.5, 'delete', a), at(1.6, 'edit', f'{MAR}|{b}|Буду в 21:00')]); p.shot('deleted'); p.do('cells', 'deleted'); back()
def lively():
    chat(MAR); p.rec('typing', 3, [at(.1, 'typing', MAR), at(1.2, 'in', f'{MAR}|Поезд уже в пути'), at(2, 'in', f'{MAR}|Ты где?')]); back()
def sending():
    chat(MAR); r = p.do('type', 'Уже бегу 🍬'); time.sleep(2); x, y, w, h = map(int, r.split(',')); p.shot('type')
    p.rec('send', 2, [(.3, lambda: p.tap(x + w / 2, y + h / 2)), at(.6, 'sent'), at(1.2, 'sent')]); p.do('sent'); p.shot('send'); back()
def effects():
    chat(MAR); p.do('flag', 'wordFx=true')
    for k in (0, 1, 2, 3, 4): p.rec(f'fx{k}', 1.6, [at(.15, 'effect', k)], 8); p.shot(f'fx{k}')
    back()
def voices():
    chat(MAR); p.do('voice', MAR); time.sleep(2); p.do('voiceplay'); time.sleep(1); p.rec('voice', 2.4); p.shot('voice'); p.do('cells', 'voice'); p.do('stop'); back()
def pets():
    p.do('flag', 'pet=true'); chat(MAR); time.sleep(3); p.shot('pet'); p.do('views', 'Pet'); p.rec('pet', 3, [at(.8, 'in', f'{MAR}|Кто это у нас тут?')]); p.do('flag', 'pet=false'); back()
def times():
    chat(MAR); p.do('timeline'); time.sleep(4); p.shot('timeline'); p.rec('timeline', 1.4); p.do('timeline'); p.do('tools'); time.sleep(3); p.shot('tools'); adb('input keyevent 4'); time.sleep(2); back()
def record():
    chat(MAR); r = [x for x in p.do('find', 'Record voice', True).split('\n') + p.do('find', 'голосово', True).split('\n') if x]; print(r); p.shot('mic')
    if r: x, y, w, h = map(int, r[-1].split(' ')[0].split(',')); p.rec('record', 2.4, [(.1, lambda: subprocess.Popen(['adb', 'shell', f'input swipe {x + w // 2} {y + h // 2} {x + w // 2} {y + h // 2} 21000']))]); p.shot('record')
    p.start(12); p.do('online'); p.do('people')

# ---------- экраны мода ----------
def screens():
    p.do('rules'); print(p.do('year')); time.sleep(6)
    for n in ('page0', 'page1', 'page3', 'page4', 'page5', 'page6', 'page7', 'page12', 'page14', 'page16', 'SladkiyLookActivity', 'SladkiyRulesActivity', 'SladkiyVibrationActivity', 'SladkiyFindActivity', 'SladkiyMusicActivity', 'SladkiyYearActivity', 'SladkiyPluginsActivity'):
        p.do('open', n); time.sleep(6 if n != 'SladkiyYearActivity' else 12); p.shot('s-' + n); p.do('text')
        p.rec('s-' + n, 1.8, [(.35, lambda: p.swipe(540, 1600, 540, 700, 5000))], 8); p.shot('s2-' + n); back()
def ghost():
    p.do('open', 'page4'); time.sleep(4); r = p.do('find', 'ризрак', True); print(r); p.shot('ghost0'); p.rec('ghost', 1.8, [(.4, lambda: p.press('ризрак'))]); p.shot('ghost'); back()
def look():
    p.do('open', 'SladkiyLookActivity'); time.sleep(5); p.do('text'); p.rec('look', 2.6, [(.3, lambda: subprocess.Popen(['adb', 'shell', 'input draganddrop 300 700 760 700 12000']))]); p.shot('look'); back()
def lock():
    p.do('lock'); time.sleep(4); p.shot('lock'); p.rec('lock', 1.6); p.do('text')
    p.start(12); p.do('online'); p.do('people')

# ---------- камера ----------
def masks():
    chat(MAR); p.do('mask', 0); p.do('round', 0); time.sleep(5); p.shot('round0'); p.do('picker'); time.sleep(3); p.shot('round1')
    order = [7, 14, 10, 1, 18, 15, 20, 13, 4, 16]
    p.rec('masks', .55 * len(order) + .3, [at(.55 * i, 'mask', m) for i, m in enumerate(order)], 8); p.shot('round2')
    p.rec('filters', 2.4, [at(0, 'mask', 7)] + [at(.1 + .4 * i, 'filter', f) for i, f in enumerate([8, 2, 7, 5, 6])], 8); p.do('filter', 0)
    p.do('round', 2); time.sleep(3); p.shot('round3'); back()
def masks_each():
    chat(MAR)
    for m in (7, 14, 10, 18, 15, 20, 21, 11, 12, 19):
        p.do('mask', m); p.do('round', 0); time.sleep(4); p.rec(f'm{m}', 1.2, k=6); p.shot(f'm{m}'); p.do('round', 2); time.sleep(3)
    back()

# ---------- музыка и звонок ----------
def player():
    p.do('play'); time.sleep(2); p.do('seek', '.2'); p.do('player'); time.sleep(5); p.shot('player'); p.do('text'); p.rec('player', 2.6)
    if p.press('екст'): time.sleep(3); p.shot('lyrics'); p.rec('lyrics', 2)
    adb('input keyevent 4'); time.sleep(2); p.do('eq'); time.sleep(3); p.shot('eq'); p.rec('eq', 1.4); adb('input keyevent 4'); time.sleep(2); p.do('open', 'SladkiyMusicActivity'); time.sleep(5); p.shot('music'); p.rec('music', 1.4); back(); p.do('stop')
def call():
    p.do('call', MAR); time.sleep(4); p.do('callshow'); time.sleep(4); p.shot('call0'); p.rec('call0', 2); p.do('callon'); time.sleep(4); p.shot('call1'); p.do('text'); p.rec('call1', 2.6)
    if p.press('🍬') or p.press('Sladkiy'): time.sleep(3); p.shot('call2'); p.rec('call2', 1.4)

# ---------- VPN ----------
def vpn():
    adb(f'appops set {P} ACTIVATE_VPN allow'); adb('cmd connectivity airplane-mode disable'); time.sleep(5); print(adb('ping -c 2 10.0.2.2'), adb('curl -sI https://www.gstatic.com/generate_204 | head -1'))
    key = open('key.txt').read().strip(); p.do('open', 'SladkiyVpnActivity'); time.sleep(4); p.shot('vpn0'); p.rec('vpn0', 1.4); p.do('vpnadd', key); time.sleep(5); p.shot('vpn1'); p.do('vpn')
    sh('pkill -STOP xray'); p.rec('vpnon', 3.4, [at(.3, 'vpnon'), (1.7, lambda: sh('pkill -CONT xray'))], 5); p.do('vpn'); p.shot('vpn2'); p.do('text')
    for _ in range(8):
        if p.do('vpn').startswith('2') or 'включён' in p.do('vpn', '', True): break
        time.sleep(3)
    p.shot('vpn3'); p.rec('vpnlive', 2.4); print(adb('dumpsys connectivity | grep -i vpn | head -5')); print(sh('tail -5 xray.log'))
    p.do('views', 'ImageView', True); back(); p.shot('vpnhome')

# ---------- планшет ----------
def tablet():
    for n in ('mint', 'ocean', 'tokyo', 'sakura'):
        p.do('theme', n); time.sleep(3); chat(LEO); p.shot('tab-' + n); p.rec('tab-' + n, 2, [at(.4, 'typing', LEO), at(1.1, 'in', f'{LEO}|И на планшете тоже')])

ALL = {'themes1': ('candy', [themes1]), 'themes2': ('candy', [themes2]), 'home': ('candy', [homes, splash, plain]), 'chat': ('strawberry', [deleted, lively, sending, effects, voices, pets, times, record]),
       'screens': ('space', [screens, ghost, look, lock]), 'camera': ('lavender', [masks, masks_each]), 'call': ('sunset', [player, call]), 'vpn': ('aurora', [vpn]), 'tablet': ('mint', [tablet])}
theme, todo = ALL[GROUP]; begin(theme)
for f in todo: scene(f)

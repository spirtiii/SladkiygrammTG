import sys, time; sys.path.insert(0, 'sladkiy/film')
from film import *
p = Phone(); clean_bar(); p.start(14)
print(p.do('login')); time.sleep(3); p.start(12); clean_bar()
p.do('online'); p.do('people'); p.do('fill'); time.sleep(5); p.do('people'); p.shot('home0'); p.do('text')
MAR = 700000002
p.do('chat', MAR); time.sleep(3); p.shot('chat0'); p.do('text')
p.do('theme', 'sakura'); time.sleep(3); p.shot('chat-sakura'); print(p.do('cells', 'sakura'))
p.rec('test1', 3, [(0, lambda: p.do('typing', MAR)), (.8, lambda: p.do('in', f'{MAR}|Ну что, едем?')), (1.6, lambda: p.do('theme', 'neon'))])
p.shot('chat-neon'); p.do('back'); time.sleep(3); p.shot('home-neon'); p.do('text')
for n in ('page0', 'SladkiyVpnActivity', 'SladkiyYearActivity', 'SladkiyLookActivity', 'SladkiyMusicActivity', 'SladkiyStoreActivity', 'SladkiyRulesActivity', 'SladkiyFindActivity', 'page14', 'page16', 'page1', 'page12', 'SladkiyVibrationActivity', 'SladkiyArchiveActivity'):
    p.do('open', n); time.sleep(7); p.shot('s-' + n); p.do('back'); time.sleep(3)

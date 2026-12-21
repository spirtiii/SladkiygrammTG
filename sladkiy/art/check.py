# python3 check.py — читается ли текст в каждой теме (контраст WCAG)
import json, os
def L(h):
    c = [int(h[i:i + 2], 16) / 255 for i in (1, 3, 5)]
    c = [x / 12.92 if x <= .04045 else ((x + .055) / 1.055) ** 2.4 for x in c]
    return .2126 * c[0] + .7152 * c[1] + .0722 * c[2]
C = lambda a, b: (max(L(a), L(b)) + .05) / (min(L(a), L(b)) + .05)
for t in json.load(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'themes.json'))):
    top, bottom = t['out']
    pairs = [('outText', top, 4.5), ('outText', bottom, 4.5), ('outSub', top, 3.4), ('outSub', bottom, 3.4), ('text', t['in'], 7), ('text', t['bg'], 7),
             ('sub', t['bg'], 4.5), ('sub', t['bar'], 4.5), ('sub', t['in'], 4.4), ('sub', t['hover'], 4), ('accent', t['in'], 4.5), ('accent', t['bar'], 4.5), ('onAccent', t['accent'], 4.5)]
    bad = [f'{n} на {b}: {C(t[n], b):.2f} < {k}' for n, b, k in pairs if C(t[n], b) < k]
    print(t['name'], 'читается' if not bad else bad)

# палитры в приложении и в вебе должны совпадать с themes.json
import re
here = os.path.dirname(os.path.abspath(__file__))
java = open(os.path.join(here, '../../TMessagesProj/src/main/java/org/telegram/messenger/SladkiyThemes.java')).read()
for t in json.load(open(os.path.join(here, 'themes.json'))):
    want = [t['accent'], *t['out'], t['outSub'], t['in'], t['bg'], t['bar'], t['hover'], t['line'], t['text'], t['sub']]
    row = re.search(r'new Sweet\(%d, "%s", "%s", %s, ([^)]*)\)' % (t['android'], t['id'], t['name'], str(t['dark']).lower()), java)
    have = row and ['#' + c.lower() for c in re.findall(r'0xFF(\w{6})', row[1])]
    if have != want: print(t['name'], 'в SladkiyThemes.java другие цвета:', have)
print('сверка с приложением закончена')

#!/usr/bin/env python3
"""Словарь «Найди мне» для веба: берёт его из SladkiyFindQuery.java, чтобы у приложения и сайта он был один.
python3 sladkiy/words.py <папка telegram-tt>/src/sladkiy/findWords.json"""
import json, os, re, sys

here = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(here, '../TMessagesProj/src/main/java/org/telegram/messenger/SladkiyFindQuery.java'), encoding='utf-8').read()


def strings(name):
    body = re.search(r'\b' + name + r' = (.*?);\n', src, re.S).group(1)
    return re.findall(r'"((?:[^"\\]|\\.)*)"', body)


out = {
    'types': strings('TYPE_NAMES'),
    'themes': strings('THEMES'),
    'stop': ''.join(strings('STOP')).replace('\\\\s+', '').split(),
    'names': strings('NAMES'),
    'months': strings('MONTHS'),
    'monthNames': strings('MONTH_NAMES'),
    'endings': strings('ENDINGS'),
}
# что видно на фото, сайт не распознаёт
out['themes'] = [';'.join(t.split(';')[:2]) for t in out['themes']]
assert len(out['themes']) > 60 and len(out['names']) > 25 and len(out['months']) == 12 and len(out['endings']) > 40, {k: len(v) for k, v in out.items()}
with open(sys.argv[1], 'w', encoding='utf-8') as f:
    f.write('{\n' + ',\n'.join('  %s: %s' % (json.dumps(k), json.dumps(v, ensure_ascii=False)) for k, v in out.items()) + '\n}\n')
print({k: len(v) for k, v in out.items()})

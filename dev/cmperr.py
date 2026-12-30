"""Compare Japanese javac logs: python -I dev/cmperr.py <first.log> <second.log>."""

import re, sys
from collections import Counter

PATTERN = re.compile(r'mekanismtweaks[\\/](.+?\.java):(\d+): エラー: (.*)')


def errors(path):
    found = set()
    lines = open(path, encoding='utf-8', errors='replace').read().split('\n')
    for i, line in enumerate(lines):
        if line.startswith('  '):
            continue
        m = PATTERN.search(line)
        if m:
            detail = lines[i + 3].strip() if i + 3 < len(lines) and 'シンボル' in lines[i + 3] else ''
            found.add((m.group(1), int(m.group(2)), m.group(3)[:60], detail))
    return found


a, b = errors(sys.argv[1]), errors(sys.argv[2])
print(f'{sys.argv[1]}: {len(a)}, {sys.argv[2]}: {len(b)}; only first {len(a - b)}, only second {len(b - a)}, both {len(a & b)}')
for label, diff in (('only first', a - b), ('only second', b - a)):
    print(label + ':')
    for (msg, detail), n in Counter((x[2], x[3]) for x in diff).most_common(12):
        print(f'  {n:3} {msg} {detail}')

"""Which mixin targets exist where: python -I dev/targets.py <workspace> <mekanism7.jar> <mekanism8.jar> <mekanism9.jar> <minecraft1.7.10.jar>"""
import os
import re
import sys
import zipfile

ws = sys.argv[1]
jars = [set(n[:-6].replace('/', '.') for n in zipfile.ZipFile(j).namelist() if n.endswith('.class')) for j in sys.argv[2:6]]
labels = '789M'
root = os.path.join(ws, 'common/src/main/java/dev/felnull/mekanismtweaks')  # The Mixins are in each category's mixin package (upgrade/mixin).


simple = [{} for _ in jars]
for i, js in enumerate(jars):
    for c in js:
        simple[i].setdefault(c.rsplit('.', 1)[-1].rsplit('$', 1)[-1], []).append(c)


def flags(cands):
    out = ''.join(labels[i] if any(c in jars[i] for c in cands) else '-' for i in range(4))
    if '-' in out:  # Moved: the same simple name elsewhere.
        name = cands[0].rsplit('.', 1)[-1]
        moved = {labels[i] + ':' + ','.join(sorted(set(simple[i].get(name, [])))) for i in range(4) if out[i] == '-' and simple[i].get(name)}
        if moved:
            out += ' moved ' + ' '.join(sorted(moved))
    return out


for d, _, fs in os.walk(root):
    for f in sorted(fs):
        if not f.endswith('.java') or f == 'package-info.java' or os.sep + 'mixin' not in d:
            continue
        p = os.path.join(d, f)
        s = open(p, encoding='utf-8').read()
        imports = {i.split('.')[-1]: i for i in re.findall(r'^import ([\w.]+);', s, re.M)}
        m = re.search(r'@Mixin\((.*?)\)\s*\n\s*(?:public|abstract|class|interface)', s, re.S)
        rel = os.path.relpath(p, root).replace(os.sep, '/')
        if not m:
            print(rel, '?')
            continue
        out = []
        for n in re.findall(r'([\w.]+)\.class', m.group(1)):
            head = n.split('.')[0]
            fq = imports[head] + n[len(head):] if head in imports else n
            dots = [k for k, c in enumerate(fq) if c == '.']
            cands = [fq] + [fq[:k] + '$' + fq[k + 1:] for k in reversed(dots)]
            out.append(f'{n}[{flags(cands)}]')
        for block in re.findall(r'targets\s*=\s*(\{[^}]*\}|"[^"]*")', m.group(1)):
            for t in re.findall(r'"([\w.$]+)"', block):
                out.append(f'{t}[{flags([t])}]')
        print(rel, ' '.join(out))

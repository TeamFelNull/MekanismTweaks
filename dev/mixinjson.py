"""Keep a version's Mixin JSONs listing its Mixin classes: python -I dev/mixinjson.py <version> [<group>] [--check].

Each category has a JSON, src/main/resources/mekanismtweaks.<category>.mixins.json, whose package is the category's
mixin package (dev.felnull.mekanismtweaks.upgrade.mixin). Its Mixins are the classes under that package in
the version's src/main/java that have @Mixin. One a JSON lists without its class is dropped; one it does not list is
added, sorted, to "client" when every class it targets is the client's (in a .client. package, or @SideOnly(Side.CLIENT)
in the reference sources under the version's build/rfg), otherwise to "mixins". With --check it only prints what it
would change. A changed JSON is saved as the group's patch (the default group is 1.7.10), as patchsave.py does.
patchsave.py runs this after saving Java files, so adding or deleting a Mixin keeps the JSONs in step.
"""
import collections
import json
import os
import re
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))  # -I leaves out the script's folder.
import compose  # noqa: E402

DEV = os.path.dirname(os.path.abspath(__file__))
ws = os.path.dirname(DEV)  # The workspace, above dev/.
RESOURCES = 'src/main/resources'
JSON_NAME = re.compile(r'^mekanismtweaks\.\w+\.mixins\.json$')
REFERENCE = ('minecraft-src/java', 'mekanism-src/java', 'mod-reference-src/java')


def json_files(context):
    folder = os.path.join(compose.version_dir(context), RESOURCES)
    names = sorted(RESOURCES + '/' + f for f in os.listdir(folder) if JSON_NAME.match(f)) if os.path.isdir(folder) else []
    if not names:
        raise SystemExit(f'{context} has no Mixin JSON')
    return names


MIXIN_CLASS = re.compile(r'@Mixin\s*\((.*?)\)\s*(?://[^\n]*\s*)?(?:@\w+(?:\([^)]*\))?\s*)*(?:public\s+)?(?:abstract\s+)?(?:final\s+)?(?:class|interface)\s+(\w+)', re.S)  # A file may hold several, the others not public.


def targets_of(text, start=0):
    """The fully qualified classes a Mixin's @Mixin names (value = X.class, or targets = "a.b.C"): the first from [start] in its file's text."""
    m = MIXIN_CLASS.search(text, start)
    if not m:
        return []
    body = m.group(1)
    imports = dict((i.rsplit('.', 1)[1], i) for i in re.findall(r'^import\s+([\w.]+);', text, re.M))
    package = re.search(r'^package\s+([\w.]+);', text, re.M).group(1)
    out = [t.replace('/', '.') for t in re.findall(r'"([\w./$]+)"', body.split('remap')[0]) if '.' in t or '/' in t]
    for simple in re.findall(r'([\w.]+)\.class', body):
        head = simple.split('.')[0]
        out.append(simple if '.' in simple and head[0].islower() else imports.get(head, package + '.' + head) + simple[len(head):])
    return out


def client_only(context, fqcn):
    if '.client.' in fqcn:
        return True
    path = fqcn.split('$')[0].replace('.', '/') + '.java'
    for root in REFERENCE:
        source = os.path.join(compose.version_dir(context), 'build/rfg', root, path)
        if os.path.exists(source):
            with open(source, encoding='utf-8', errors='replace') as f:
                head = f.read().split('class ' + fqcn.split('$')[0].rsplit('.', 1)[1], 1)[0]
            return '@SideOnly(Side.CLIENT)' in head[-300:]
    return False


def sync_one(context, name, check):
    """Brings one JSON in step with its package's Mixins; whether it changed."""
    path = os.path.join(compose.version_dir(context), name)
    with open(path, encoding='utf-8', newline='') as f:
        text = f.read().replace('\r\n', '\n')
    data = json.loads(text, object_pairs_hook=collections.OrderedDict)
    root = os.path.join(compose.version_dir(context), 'src/main/java', data['package'].replace('.', '/'))
    found = {}
    for d, _, files in os.walk(root):
        for f in files:
            if f.endswith('.java') and f != 'package-info.java':
                with open(os.path.join(d, f), encoding='utf-8') as r:
                    source = r.read()
                package = os.path.relpath(d, root).replace(os.sep, '.')
                for m in MIXIN_CLASS.finditer(source):
                    found[('' if package == '.' else package + '.') + m.group(2)] = (source, m.start())
    changes = []
    for key in ('mixins', 'client', 'server'):
        for entry in list(data.get(key, [])):
            if entry not in found:
                data[key].remove(entry)
                changes.append(f'removed {key} {entry}')
    listed = {e for key in ('mixins', 'client', 'server') for e in data.get(key, [])}
    for entry in sorted(found.keys() - listed):
        targets = targets_of(*found[entry])
        key = 'client' if targets and all(client_only(context, t) for t in targets) else 'mixins'
        data.setdefault(key, []).append(entry)
        data[key].sort()
        changes.append(f'added {key} {entry} (targets {", ".join(targets) or "unknown"})')
    for c in changes:
        print(f'{context}: {name.rsplit("/", 1)[1]}: {c}')
    if changes and not check:
        with open(path, 'w', encoding='utf-8', newline='\n') as w:
            w.write(json.dumps(data, indent=2, ensure_ascii=False) + '\n')
    return bool(changes)


def sync(context, group='1.7.10', check=False):
    changed = [name for name in json_files(context) if sync_one(context, name, check)]
    if changed and not check:
        subprocess.run([sys.executable, '-I', os.path.join(DEV, 'patchsave.py'), ws, group, context, '--no-json', *changed], check=True)
    return bool(changed)


if __name__ == '__main__':
    args = [a for a in sys.argv[1:] if a != '--check']
    sync(args[0], args[1] if len(args) > 1 else '1.7.10', '--check' in sys.argv)

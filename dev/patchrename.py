"""Rename or move Java classes in the common files and every patch group at once, then compose the versions.

usage: python -I dev/patchrename.py <workspace> <old> <new> [<old> <new>...]

A class is its name under the mod's package, as misc.mixin.SoundRestart. The class's file is moved in common/ and in each
group (its patch, or the file the group puts), and its name is replaced in the text of common/src and patches/: the
qualified name, the path, the name in its category's Mixin JSON (under <category>.mixin) and the simple name as a word.
The moved files get their new package. The Mixin JSONs' lists are sorted again, as mixinjson.py keeps them, and a group's
patch of a JSON is made again from the version's JSON with the new names, as its lines move with the sorting. A Mixin
moved to another category is not moved between the JSONs here; mixinjson.py on each version does it. A Mixin's handlers
keep their approved calls in mixinsites.approved.json under the new name.
"""
import collections
import json
import os
import re
import subprocess
import sys

ROOT = 'dev.felnull.mekanismtweaks'
DEV = os.path.dirname(os.path.abspath(__file__))  # The scripts' folder.


def path_of(name):
    return 'src/main/java/' + (ROOT + '.' + name).replace('.', '/') + '.java'


def mixin_of(name):
    """(category, name in its JSON) of a Mixin (upgrade.mixin.BulkInstall), or None."""
    m = re.match(r'(\w+)\.mixin\.(.+)$', name)
    return (m.group(1), m.group(2)) if m else None


def json_category(file):
    """The category of a Mixin JSON or its patch (mekanismtweaks.upgrade.mixins.json), or None."""
    m = re.match(r'mekanismtweaks\.(\w+)\.mixins\.json(\.patch)?$', file.rsplit('/', 1)[-1])
    return m.group(1) if m else None


def renamed(text, pairs, category=None):
    for old, new in pairs:
        text = re.sub(re.escape(ROOT + '.' + old) + r'(?!\w)', ROOT + '.' + new, text).replace(path_of(old), path_of(new))
        if category and mixin_of(old) and mixin_of(new) and mixin_of(old)[0] == mixin_of(new)[0] == category:
            text = text.replace('"' + mixin_of(old)[1] + '"', '"' + mixin_of(new)[1] + '"')
        simple = re.escape(old.rsplit('.', 1)[-1])
        if re.search(r'^import\s+(?!' + re.escape(ROOT + '.' + old) + r';)[\w.]+\.' + simple + r';', text, re.M):
            continue  # The simple name is another class here, as Mekanism's ItemUpgrade.
        word = re.compile(r'(?<!\.)\b' + simple + r'\b')  # Not a class of another package, as mekanism.common.item.ItemUpgrade.
        parts = re.split(r'("(?:\\.|[^"\\\n])*")', text)  # Not in string literals: a setting may be named as the class is.
        text = ''.join(part if i % 2 else word.sub(new.rsplit('.', 1)[-1], part) for i, part in enumerate(parts))
    return text


def sorted_imports(text):
    """The imports in IntelliJ's order: the others, a blank line, javax and java, a blank line, the static ones."""
    crlf = '\r\n' in text
    lines = text.replace('\r\n', '\n').split('\n')
    at = [i for i, line in enumerate(lines) if line.startswith('import ')]
    if not at or any(line.strip() and not line.startswith('import ') for line in lines[at[0]:at[-1] + 1]):
        return text
    imports = [line for line in lines[at[0]:at[-1] + 1] if line.strip()]
    name = lambda line: line.split()[-1].rstrip(';')
    static = sorted((line for line in imports if line.startswith('import static ')), key=name)
    java = sorted((line for line in imports if not line.startswith('import static ') and name(line).startswith(('java.', 'javax.'))), key=lambda line: (not name(line).startswith('javax.'), name(line)))
    other = sorted((line for line in imports if line not in static and line not in java), key=name)
    block = []
    for group in (other, java, static):
        if group:
            block += group + ['']
    lines[at[0]:at[-1] + 1] = block[:-1]
    text = '\n'.join(lines)
    return text.replace('\n', '\r\n') if crlf else text


def renamed_imports(text, pairs):
    """Whether the renaming changes an import line of the text (a file or a patch)."""
    return any(re.search(r'^[ +-]?import\s+' + re.escape(ROOT + '.' + old) + r';', text, re.M) for old, _ in pairs)


def save_java_patches(ws, pairs, names):
    """
    Makes every group's patch of the Java files whose imports the renaming changed again, in the groups' order, from its first
    version no later group changes the file in: the version's file as composed before, renamed, with its imports sorted if
    the renaming changed them there. Sorted imports in common/ move the lines a later patch removes, so it would not apply.
    """
    import compose
    groups = compose.groups()
    for group in groups:
        for name in sorted(n for n in names if compose.group_files(group).get(n, '').endswith('.patch')):
            later = [g for g in groups[groups.index(group) + 1:] if name in compose.group_files(g)]
            version = next((v for v in compose.targets(group) if os.path.isdir(compose.version_dir(v)) and not any(v in compose.targets(g) for g in later)), None)
            if version is None:
                continue
            path = os.path.join(compose.version_dir(version), name)
            if not os.path.exists(path):
                subprocess.run([sys.executable, '-I', os.path.join(DEV, 'patchsave.py'), ws, group, version, '--no-json', '--delete', name], check=True)
                continue
            with open(path, encoding='utf-8', newline='') as r:
                text = r.read()
            out = renamed(text, pairs)
            with open(path, 'w', encoding='utf-8', newline='') as w:
                w.write(sorted_imports(out) if renamed_imports(text, pairs) else out)
            subprocess.run([sys.executable, '-I', os.path.join(DEV, 'patchsave.py'), ws, group, version, '--no-json', name], check=True)


def sorted_json(text):
    data = json.loads(text, object_pairs_hook=collections.OrderedDict)
    for key in ('mixins', 'client', 'server'):
        if key in data:
            data[key].sort()
    return json.dumps(data, indent=2, ensure_ascii=False) + '\n'


def move(ws, src, dst):
    if os.path.exists(dst):
        raise SystemExit(f'{os.path.relpath(dst, ws)} is there already')
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    os.replace(src, dst)
    print(f'moved {os.path.relpath(src, ws)} -> {os.path.relpath(dst, ws)}')


def save_json_patches(ws, pairs, snapshots):
    """Makes each group's patches of the Mixin JSONs again from the JSONs as they were, renamed and sorted, of its first version no later group changes them in."""
    import compose
    groups = compose.groups()
    for group in groups:
        for name in sorted(n for n in compose.group_files(group) if json_category(n)):
            later = [g for g in groups[groups.index(group) + 1:] if name in compose.group_files(g)]
            version = next((v for v in compose.targets(group) if name in snapshots.get(v, {}) and not any(v in compose.targets(g) for g in later)), None)
            if version is None:
                continue
            with open(os.path.join(compose.version_dir(version), name), 'w', encoding='utf-8', newline='\n') as w:
                w.write(sorted_json(renamed(snapshots[version][name], pairs, json_category(name))))
            subprocess.run([sys.executable, '-I', os.path.join(DEV, 'patchsave.py'), ws, group, version, '--no-json', name], check=True)


def main():
    ws = os.path.abspath(sys.argv[1])
    pairs = list(zip(sys.argv[2::2], sys.argv[3::2]))
    if not pairs or len(sys.argv) % 2:
        raise SystemExit(__doc__)
    sys.path.insert(0, DEV)
    import compose
    import mixinjson
    common = os.path.join(ws, 'common')
    snapshots = {}
    for version in compose.versions():
        if os.path.isdir(compose.version_dir(version)):
            snapshots[version] = {}
            for name in mixinjson.json_files(version):
                with open(os.path.join(compose.version_dir(version), name), encoding='utf-8', newline='') as r:
                    snapshots[version][name] = r.read().replace('\r\n', '\n')

    moved = []
    for old, new in pairs:
        places = [(os.path.join(common, path_of(old)), os.path.join(common, path_of(new)))]
        for group in compose.groups():
            base = os.path.join(compose.PATCHES, group)
            places += [(os.path.join(base, path_of(old) + ext), os.path.join(base, path_of(new) + ext)) for ext in ('.patch', '')]
        found = [(s, d) for s, d in places if os.path.exists(s)]
        if not found:
            raise SystemExit(f'{old}: no file in common/ or the groups')
        for s, d in found:
            move(ws, s, d)
            moved.append((os.path.normpath(d), (ROOT + '.' + old).rsplit('.', 1)[0], (ROOT + '.' + new).rsplit('.', 1)[0]))

    java_files = set()  # The Java files whose imports the renaming changes, as their paths in a version.
    for top in (os.path.join(common, 'src'), compose.PATCHES):
        for d, _, fs in os.walk(top):
            for f in fs:
                if not f.endswith(('.java', '.json', '.patch')):
                    continue
                path = os.path.normpath(os.path.join(d, f))
                with open(path, encoding='utf-8', newline='') as r:
                    text = r.read()
                out = renamed(text, pairs, json_category(f))
                if renamed_imports(text, pairs) and f.endswith(('.java', '.java.patch')):
                    top_dir = os.path.join(common, 'src') if path.startswith(os.path.join(common, 'src')) else None
                    name = os.path.relpath(path, common if top_dir else os.path.join(compose.PATCHES, os.path.relpath(path, compose.PATCHES).split(os.sep)[0]))
                    name = name.replace(os.sep, '/')
                    java_files.add(name[:-len('.patch')] if name.endswith('.patch') else name)
                    if f.endswith('.java'):
                        out = sorted_imports(out)
                for moved_path, old_package, new_package in moved:
                    if path == moved_path and old_package != new_package:
                        out = out.replace('package ' + old_package + ';', 'package ' + new_package + ';')
                if json_category(f) and f.endswith('.json'):
                    out = sorted_json(out)
                if out != text:
                    with open(path, 'w', encoding='utf-8', newline='') as w:
                        w.write(out)
                    print(f'renamed in {os.path.relpath(path, ws)}')

    approved = os.path.join(DEV, 'mixinsites.approved.json')  # The approved calls of a renamed Mixin's handlers stay its own.
    if os.path.exists(approved):
        with open(approved, encoding='utf-8', newline='') as r:
            text = r.read()
        out = text
        for old, new in pairs:
            out = out.replace('"' + old + '#', '"' + new + '#')
        if out != text:
            with open(approved, 'w', encoding='utf-8', newline='') as w:
                w.write(out)
            print('renamed in mixinsites.approved.json')

    save_json_patches(ws, pairs, snapshots)
    save_java_patches(ws, pairs, java_files)
    subprocess.run([sys.executable, '-I', os.path.join(DEV, 'compose.py')], cwd=ws, check=True)
    for version in snapshots:
        subprocess.run([sys.executable, '-I', os.path.join(DEV, 'mixinjson.py'), version, '--check'], cwd=ws)


if __name__ == '__main__':
    main()

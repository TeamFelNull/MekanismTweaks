"""Sets remap on the Mixins of a version's sources, so that nobody has to decide it by hand.

    python -I dev/mixinremap.py <version> [<file>...] [--check] [--save]

A member needs remap when it is one of Minecraft's, which the name table the Mixin annotation processor reads
(mcp-srg.srg: 1.12.2's MCP stable channel, 1.7.10's layered one) lists on the member's class or a class above it. Members
that Forge adds (Item.placeBlockAt), Mekanism's and other mods' do not. Each injector's method, each @At's and @Definition's
target and each @Shadow is looked up on the target classes and their supertypes (the version's mixinCheck classpath), and the
explicit remap is written only where it differs from what the element inherits: an injector and a @Shadow from @Mixin
(true unless remap = false), an @At from its injector. Methods given as patterns (*, /regex/, <init>) keep the injector's remap.

The files are the version's (versions/<MC version>/<line>/), relative to it, or all its Java files with @Mixin. --check only
lists the changes. --save saves the changed files with patchsave.py to the last group that changes each for the version
(else its Minecraft version's group, 1.12.2 or 1.7.10) and composes all the versions again; without it, save them as usual.
"""
import hashlib
import os
import re
import struct
import subprocess
import sys
import zipfile

DEV = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(DEV)
sys.path.insert(0, DEV)  # -I leaves out the script's folder.
import compose  # noqa: E402

MCP = os.path.join(os.path.expanduser('~'), '.gradle', 'caches', 'minecraft', 'de', 'oceanlabs', 'mcp')
INJECTORS = {'Inject', 'Redirect', 'ModifyArg', 'ModifyArgs', 'ModifyVariable', 'ModifyConstant', 'WrapOperation', 'WrapWithCondition',
             'ModifyExpressionValue', 'ModifyReturnValue', 'WrapMethod', 'ModifyReceiver'}
STRING = re.compile(r'"((?:[^"\\]|\\.)*)"')


def srg_table(version):
    """Minecraft's members by (class, MCP name): the descriptors of the methods, and the fields (desc None)."""
    project = compose.version_dir(version)
    if version.startswith('1.7.10'):
        layered = os.path.join(ROOT, 'mappings', '1.7.10')
        digest = hashlib.sha1()
        for name in ('methods.csv', 'fields.csv', 'params.csv'):
            with open(os.path.join(layered, name), 'rb') as f:
                digest.update(f.read())
        path = os.path.join(MCP, 'mcp_layered', digest.hexdigest()[:12], 'rfg_srgs', 'mcp-srg.srg')
    else:
        channel, number = compose_property(project, 'mappings_version').split('_', 1)
        path = os.path.join(MCP, f'mcp_{channel}', number, 'rfg_srgs', 'mcp-srg.srg')
    if not os.path.exists(path):
        sys.exit(f'{path} is missing; build {version} once, so RetroFuturaGradle makes it.')
    members = {}
    with open(path, encoding='utf-8') as f:
        for line in f:
            parts = line.split()
            if parts[0] == 'MD:':
                owner, name = parts[1].rsplit('/', 1)
                members.setdefault((owner, name), set()).add(parts[2])
            elif parts[0] == 'FD:':
                owner, name = parts[1].rsplit('/', 1)
                members.setdefault((owner, name), set()).add(None)
    return members


def compose_property(project, key):
    with open(os.path.join(project, 'gradle.properties'), encoding='utf-8') as f:
        for line in f:
            if line.split('=', 1)[0].strip() == key:
                return line.split('=', 1)[1].strip()
    sys.exit(f'No {key} in {project}/gradle.properties')


class Classes:
    """The supertypes of the classes on the version's classpath, read from their class files."""

    def __init__(self, version):
        project = compose.version_dir(version)
        listing = os.path.join(project, 'build', 'tmp', 'mixinverify', 'classpath.txt')
        if not os.path.exists(listing):
            sys.exit(f'{listing} is missing; build {version} once (its mixinCheck writes it).')
        with open(listing, encoding='utf-8') as f:
            entries = [line.strip() for line in f if line.strip()]
        entries += [os.path.join(project, 'build', 'rfg', f) for f in os.listdir(os.path.join(project, 'build', 'rfg')) if f.startswith('recompiled_minecraft')]
        self.where, self.cache = {}, {}
        for entry in entries:
            if os.path.isdir(entry):
                for top, _, files in os.walk(entry):
                    for name in files:
                        if name.endswith('.class'):
                            self.where.setdefault(os.path.relpath(os.path.join(top, name), entry).replace(os.sep, '/')[:-6], (entry, None))
            elif entry.endswith('.jar') and os.path.exists(entry):
                with zipfile.ZipFile(entry) as z:
                    for name in z.namelist():
                        if name.endswith('.class'):
                            self.where.setdefault(name[:-6], (entry, name))

    def known(self, name):
        return name in self.where

    def supertypes(self, name):
        """The superclass and interfaces, or None when the class is not on the classpath."""
        if name not in self.cache:
            found = self.where.get(name)
            if found is None:
                self.cache[name] = None
            else:
                entry, inner = found
                if inner is None:
                    with open(os.path.join(entry, name + '.class'), 'rb') as f:
                        data = f.read()
                else:
                    with zipfile.ZipFile(entry) as z:
                        data = z.read(inner)
                self.cache[name] = header(data)
        return self.cache[name]

    def hierarchy(self, name):
        """The class and all above it, and whether a superclass that could be Minecraft's is not on the classpath. An optional
        API's interface missing (IC2's, Galacticraft's) hides none of Minecraft's members, which are all on the classpath."""
        seen, queue, missing = [], [(name, True)], False
        while queue:
            current, superclass = queue.pop()
            if current in seen or current is None or current.startswith('java/'):
                continue
            seen.append(current)
            found = self.supertypes(current)
            if found is None:
                missing |= superclass and current != name or current.startswith('net/minecraft')
            else:
                supers = found[0]
                queue += [(supers[0], True)] + [(i, False) for i in supers[1:]]
        return seen, missing


def header(data):
    u2 = lambda at: struct.unpack('>H', data[at:at + 2])[0]
    count, i, k, utf8, classes = u2(8), 10, 1, {}, {}
    while k < count:
        tag = data[i]
        size = {1: 3 + u2(i + 1), 3: 5, 4: 5, 5: 9, 6: 9, 7: 3, 8: 3, 9: 5, 10: 5, 11: 5, 12: 5, 15: 4, 16: 3, 17: 5, 18: 5, 19: 3, 20: 3}[tag]
        if tag == 1:
            utf8[k] = data[i + 3:i + size].decode('utf-8', 'replace')
        if tag == 7:
            classes[k] = u2(i + 1)
        i += size
        k += 2 if tag in (5, 6) else 1
    name = lambda index: utf8[classes[index]] if index else None
    supers = [name(u2(i + 4))] + [name(u2(i + 8 + 2 * n)) for n in range(u2(i + 6))]
    i += 8 + 2 * u2(i + 6)
    methods = []
    for kind in ('field', 'method'):
        count, i = u2(i), i + 2
        for _ in range(count):
            if kind == 'method' and not u2(i) & 0x1040:  # Not a bridge or synthetic: a generic override's bridge takes Minecraft's name, the method itself keeps its own.
                methods.append((utf8[u2(i + 2)], utf8[u2(i + 4)]))
            attributes, i = u2(i + 6), i + 8
            for _ in range(attributes):
                i += 6 + struct.unpack('>I', data[i + 2:i + 6])[0]
    return supers, methods


class Lookup:

    def __init__(self, version):
        self.members = srg_table(version)
        self.classes = Classes(version)

    def declared(self, owners, name):
        """The descriptors of the methods of that name the owners declare, to tell a name alone's overloads apart."""
        descs = set()
        for owner in owners:
            found = self.classes.supertypes(owner)
            if found:
                descs |= {d for n, d in found[1] if n == name}
        return descs

    def remapped(self, owners, name, desc):
        """True if a Minecraft member, False if not, None if some class above an owner is missing."""
        if desc is None and self.declared(owners, name):
            return any(self.remapped(owners, name, d) for d in self.declared(owners, name))
        missing = False
        for owner in owners:
            above, gap = self.classes.hierarchy(owner)
            missing |= gap
            for cls in above:
                descs = self.members.get((cls, name))
                if descs and (desc is None or desc in descs or None in descs):
                    return True
        return None if missing else False


def closing(text, open_at):
    """The index of the parenthesis or brace closing the one at open_at, past strings and comments."""
    pairs = {'(': ')', '{': '}'}
    stack, i = [], open_at
    while i < len(text):
        c = text[i]
        if c == '"' or c == "'":
            i += 1
            while text[i] != c:
                i += 2 if text[i] == '\\' else 1
        elif text.startswith('//', i):
            i = text.index('\n', i)
        elif text.startswith('/*', i):
            i = text.index('*/', i) + 1
        elif c in pairs:
            stack.append(pairs[c])
        elif c in ')}':
            stack.pop()
            if not stack:
                return i
        i += 1
    raise ValueError('unbalanced')


def annotations(text, names):
    """(name, start, open paren or None, end) of each annotation with one of the names."""
    found = []
    for m in re.finditer(r'@(' + '|'.join(sorted(names, key=len, reverse=True)) + r')\b', text):
        after = m.end()
        while after < len(text) and text[after] in ' \t':
            after += 1
        if after < len(text) and text[after] == '(':
            found.append((m.group(1), m.start(), after, closing(text, after) + 1))
        else:
            found.append((m.group(1), m.start(), None, m.end()))
    return found


def top_arguments(text, open_at, end):
    """{name: (start, end) of 'name = value'} of the annotation's top-level arguments, and the unnamed value's span."""
    args, i, start = {}, open_at + 1, open_at + 1
    stop = end - 1
    while i <= stop:
        c = text[i]
        if c in '({':
            i = closing(text, i) + 1
            continue
        if c == '"':
            i += 1
            while text[i] != '"':
                i += 2 if text[i] == '\\' else 1
        if c == ',' or i == stop:
            piece = text[start:i]
            m = re.match(r'\s*(\w+)\s*=', piece)
            lead = len(piece) - len(piece.lstrip())
            args[m.group(1) if m else 'value'] = (start + lead, start + len(piece.rstrip()))
            start = i + 1
        i += 1
    return args


def strings(text):
    return [s.encode('utf-8').decode('unicode_escape') for s in STRING.findall(text)]


def parse_member(reference):
    """(owner, name, desc) of 'Lowner;name(desc)ret' or 'Lowner;name:type', desc None for a field."""
    m = re.match(r'L([^;]+);([\w$<>]+)(\(.*)?(?::.*)?$', reference)
    if not m:
        return None
    return m.group(1), m.group(2), m.group(3)


def mixin_targets(text, open_at, end, imports, package, classes):
    args = top_arguments(text, open_at, end)
    names = []
    for key in ('value',):
        if key in args:
            for ref in re.findall(r'([\w.]+)\.class\b', text[slice(*args[key])]):
                names.append(resolve(ref, imports, package, classes))
    if 'targets' in args:
        names += [s.replace('.', '/') for s in strings(text[slice(*args['targets'])])]
    remap = True
    if 'remap' in args and 'false' in text[slice(*args['remap'])]:
        remap = False
    return names, remap


def resolve(ref, imports, package, classes):
    first, _, rest = ref.partition('.')
    candidates = [imports[first]] if first in imports else []
    candidates += [f'{p}/{first}' for p in [package] + imports.get('*', []) + ['java/lang']]
    for base in candidates:
        if classes.known(base) or base == imports.get(first):
            return base + ''.join('$' + part for part in rest.split('.')) if rest else base
    name = ref.replace('.', '/')  # Fully qualified, maybe of a nested class.
    while not classes.known(name) and '/' in name:
        head, tail = name.rsplit('/', 1)
        if not classes.known(head) and '/' not in head:
            break
        name = head + '$' + tail if classes.known(head + '$' + tail) or classes.known(head) else name
        if not classes.known(name):
            break
    return name


def explicit(text, open_at, end, args):
    """The written remap of the annotation, or None."""
    if open_at is None or 'remap' not in args:
        return None
    return 'true' in text[slice(*args['remap'])]


def edit(text, name, start, open_at, end, want):
    """The edits that make the annotation's explicit remap want (None: none written)."""
    if open_at is None:
        return [] if want is None else [(start, end, f'@{name}(remap = {str(want).lower()})')]
    args = top_arguments(text, open_at, end)
    if 'remap' in args:
        s, e = args['remap']
        if want is not None:
            return [(s, e, f'remap = {str(want).lower()}')]
        before = text.rfind(',', open_at, s)
        if before > open_at and text[before + 1:s].strip() == '':
            return [(before, e, '')]
        after = re.match(r'\s*,\s*', text[e:end - 1])
        return [(s, e + (after.end() if after else 0), '')]
    if want is None:
        return []
    inner = text[open_at + 1:end - 1].strip()
    return [(end - 1, end - 1, f'remap = {str(want).lower()}' if not inner else f', remap = {str(want).lower()}')]


def process(path, lookup):
    with open(path, 'rb') as f:
        raw = f.read()
    text = raw.decode('utf-8')
    if '@Mixin' not in text:
        return [], []
    package = re.search(r'^package\s+([\w.]+);', text, re.M).group(1).replace('.', '/')
    imports = {m.group(1).split('.')[-1]: m.group(1).replace('.', '/') for m in re.finditer(r'^import\s+([\w.]+);', text, re.M)}
    imports['*'] = [m.group(1).replace('.', '/') for m in re.finditer(r'^import\s+([\w.]+)\.\*;', text, re.M)]
    mixins = [(s, *mixin_targets(text, o, e, imports, package, lookup.classes)) for n, s, o, e in annotations(text, {'Mixin'})]
    edits, notes = [], []
    line = lambda at: text.count('\n', 0, at) + 1

    def owning(at):
        owner = [m for m in mixins if m[0] < at]
        return owner[-1] if owner else None

    for name, start, open_at, end in annotations(text, INJECTORS | {'Shadow', 'Definition'}):
        mixin = owning(start)
        if mixin is None:
            continue
        _, targets, class_remap = mixin
        args = top_arguments(text, open_at, end) if open_at is not None else {}
        written = explicit(text, open_at, end, args)

        if name == 'Definition':
            references = [r for key in ('method', 'field') if key in args for r in strings(text[slice(*args[key])])]
            wants = [lookup.remapped([m[0]], m[1], m[2]) for m in map(parse_member, references) if m]
            if not wants or None in wants:
                continue
            want = any(wants)
            edits += edit(text, name, start, open_at, end, None if want == class_remap else want)
            continue

        if name == 'Shadow':
            declaration = re.match(r'(?:\s*@\w+(?:\([^)]*\))?)*\s*([^;{=]*?)\b(\w+)\s*(\(|;|=)', text[end:])
            if not declaration:
                continue
            member = declaration.group(2)
            want = lookup.remapped(targets, member, None)
            if want is None:
                notes.append(f'{line(start)}: @Shadow {member}: a class above {targets} is not on the classpath; left as it is')
                continue
            own = len(targets) > 1 or '@Pseudo' in text[text.rfind('}', 0, mixin[0]) + 1:mixin[0]]  # Mixin asks the @Shadow itself, not its @Mixin, with several targets or @Pseudo.
            edits += edit(text, name, start, open_at, end, None if want == class_remap and not (own and not want) else want)
            continue

        methods = strings(text[slice(*args['method'])]) if 'method' in args else []
        plain = [m for m in methods if re.match(r'^[\w$]+(\(.*)?$', m) and not m.startswith('<')]
        injector_remap = class_remap if written is None else written
        if plain and len(plain) == len(methods):
            wants = [lookup.remapped(targets, re.match(r'[\w$]+', m).group(0), m[m.index('('):] if '(' in m else None) for m in plain]
            if None in wants:
                notes.append(f'{line(start)}: @{name} {methods}: a class above {targets} is not on the classpath; left as it is')
            else:
                injector_remap = any(wants)
                edits += edit(text, name, start, open_at, end, None if injector_remap == class_remap else injector_remap)

        for _, at_start, at_open, at_end in annotations(text[start:end], {'At'}):
            at_start, at_open, at_end = at_start + start, at_open + start if at_open is not None else None, at_end + start
            if at_open is None:
                continue
            at_args = top_arguments(text, at_open, at_end)
            if 'target' not in at_args:
                continue
            kind = ''.join(strings(text[slice(*at_args['value'])])) if 'value' in at_args else ''
            if kind in ('NEW', 'CONSTANT', 'MIXINEXTRAS:EXPRESSION'):
                continue
            member = parse_member(''.join(strings(text[slice(*at_args['target'])])))
            if member is None or member[1].startswith('<'):  # Constructors keep their names: either remap does.
                continue
            want = lookup.remapped([member[0]], member[1], member[2])
            if want is None:
                notes.append(f'{line(at_start)}: @At {member[0]}.{member[1]}: a class above it is not on the classpath; left as it is')
                continue
            edits += edit(text, 'At', at_start, at_open, at_end, None if want == injector_remap else want)

    changes = []
    for s, e, new in sorted(edits, reverse=True):
        if text[s:e] != new:
            changes.append(f'{line(s)}: {text[s:e].strip() or "(none)"} -> {new.strip(", ") or "(none)"}')
            text = text[:s] + new + text[e:]
    if changes:
        changes.reverse()
        path_text = text.encode('utf-8')
        if raw != path_text:
            process.pending[path] = path_text
    return changes, notes


process.pending = {}


def owner(version, rel):
    """The last group that changes the file for the version, or else the group of its Minecraft version: remap follows that
    version's name table, so a file common to both Minecraft versions takes it from neither."""
    owners = [g for g in compose.groups() if version in compose.targets(g) and rel in compose.group_files(g)]
    return owners[-1] if owners else version.split('-')[0]


def main():
    args = [a for a in sys.argv[1:] if not a.startswith('--')]
    if not args:
        sys.exit(__doc__)
    version, files = args[0], args[1:]
    project = compose.version_dir(version)
    if not files:
        source = os.path.join(project, 'src')
        files = [os.path.relpath(os.path.join(top, f), project).replace(os.sep, '/') for top, _, names in os.walk(source) for f in names if f.endswith('.java')]
    lookup = Lookup(version)
    changed = []
    for rel in sorted(files):
        changes, notes = process(os.path.join(project, rel), lookup)
        for message in changes + notes:
            print(f'{rel}:{message}')
        if changes:
            changed.append(rel)
    if '--check' in sys.argv:
        return
    for path, data in process.pending.items():
        with open(path, 'wb') as f:
            f.write(data)
    if '--save' in sys.argv and changed:
        by_group = {}
        for rel in changed:
            by_group.setdefault(owner(version, rel), []).append(rel)
        for group, rels in by_group.items():
            subprocess.run([sys.executable, '-I', os.path.join(DEV, 'patchsave.py'), '.', group, version] + rels, cwd=ROOT, check=True)
        subprocess.run([sys.executable, '-I', os.path.join(DEV, 'compose.py'), version], cwd=ROOT, check=True)
        subprocess.run([sys.executable, '-I', os.path.join(DEV, 'compose.py')], cwd=ROOT, check=True)


if __name__ == '__main__':
    main()

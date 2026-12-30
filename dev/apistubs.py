"""Usage: python -I dev/apistubs.py <out.jar> <mod.jar>...
Writes empty stubs of the classes and interfaces the mods' classes extend or implement but do not contain, from the
optional APIs (IC2, CoFH, ComputerCraft, ...), so that compiling against the mods resolves their supertypes.
"""
import io, os, struct, subprocess, sys, tempfile, zipfile

SKIP = ('java/', 'javax/', 'net/minecraft/', 'net/minecraftforge/', 'cpw/mods/', 'com/google/', 'org/apache/', 'org/objectweb/asm/', 'io/netty/', 'org/lwjgl/', 'scala/', 'codechicken/', 'it/unimi/')

def supertypes(data):
    if data[:4] != b'\xca\xfe\xba\xbe': return None
    count = struct.unpack('>H', data[8:10])[0]; pool = [None] * count; i = 10; k = 1
    while k < count:
        tag = data[i]
        if tag == 1:
            n = struct.unpack('>H', data[i+1:i+3])[0]; pool[k] = ('u', data[i+3:i+3+n].decode('utf-8', 'replace')); i += 3 + n
        elif tag in (7, 8, 16, 19, 20): pool[k] = ('c', struct.unpack('>H', data[i+1:i+3])[0]); i += 3
        elif tag in (3, 4, 9, 10, 11, 12, 17, 18): i += 5
        elif tag in (5, 6): i += 9; k += 1
        elif tag == 15: i += 4
        else: raise ValueError(tag)
        k += 1
    name = lambda idx: pool[pool[idx][1]][1]
    access, this, sup = struct.unpack('>HHH', data[i:i+6]); i += 6
    n = struct.unpack('>H', data[i:i+2])[0]; i += 2
    interfaces = [name(struct.unpack('>H', data[i+2*j:i+2*j+2])[0]) for j in range(n)]
    return name(this), (name(sup) if sup else None), interfaces

out, jars = sys.argv[1], sys.argv[2:]
own, classes, interfaces = set(), set(), set()
for jar in jars:
    with zipfile.ZipFile(jar) as z:
        for entry in z.namelist():
            if not entry.endswith('.class'): continue
            parsed = supertypes(z.read(entry))
            if not parsed: continue
            this, sup, its = parsed
            own.add(this)
            if sup: classes.add(sup)
            interfaces.update(its)
missing = lambda n: n not in own and not n.startswith(SKIP)
stubs = {n: 'interface' for n in interfaces if missing(n)}
stubs.update({n: 'class' for n in classes if missing(n) and n not in stubs})
with tempfile.TemporaryDirectory() as tmp:
    sources, nested = [], {}
    for n, kind in sorted(stubs.items()):
        if '$' in n: nested.setdefault(n.split('$', 1)[0], []).append((n.split('$', 1)[1], kind))
    for n in sorted(set(stubs) | set(nested)):
        if '$' in n: continue
        path = os.path.join(tmp, 'src', n + '.java'); os.makedirs(os.path.dirname(path), exist_ok=True)
        package, simple = n.rsplit('/', 1)
        members = ' '.join(f'public static {kind} {inner} {{}}' for inner, kind in nested.get(n, []))  # Member types, as Outer$Inner.
        open(path, 'w').write(f'package {package.replace("/", ".")}; public {stubs.get(n, "interface")} {simple} {{ {members} }}\n')
        sources.append(path)
        print(stubs.get(n, 'interface'), n, *(f'${inner}' for inner, _ in nested.get(n, [])))
    classes_dir = os.path.join(tmp, 'classes'); os.makedirs(classes_dir)
    if sources: subprocess.check_call(['javac', '-nowarn', '-d', classes_dir] + sources)
    with zipfile.ZipFile(out, 'w') as z:
        for root, _, files in os.walk(classes_dir):
            for f in files: z.write(os.path.join(root, f), os.path.relpath(os.path.join(root, f), classes_dir).replace(os.sep, '/'))

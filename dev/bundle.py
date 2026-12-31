"""Usage: python -I dev/bundle.py <minecraft version> [--jar <variant>=<path>]...
Builds nothing; run gradlew build in each variant's version first. Writes bundle/build/<mod_name>-<mc>[<variants>]-<mod_version>.jar:
the mod of bundle/<mc>/src (compiled against the first variant's recompiled Minecraft and mixinCheck's classpath), and each variant in bundle/<mc>/variants.txt
moved under its own package (dev.felnull.mekanismtweaks.v9), with its mixin configs and refmap renamed (mekanismtweaks.v9.upgrade.mixins.json)
and its @Mod and @Mod.EventBusSubscriber taken off. Each variant's Variant and MixinPlugin decide whether it is the one for the installed Mekanism.
The variants' coremod (FMLCorePlugin, 1.12.2) becomes the bundle's mod, which has to be one and hand it over. Language files are merged by key.
--jar takes a variant's jar from elsewhere, unchecked.
"""
import json, os, re, struct, subprocess, sys, tempfile, zipfile

DEV = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(DEV)  # The workspace, above dev/.
sys.path.insert(0, DEV)  # -I leaves out the script's folder.
import compose  # noqa: E402
DATE = (1980, 2, 1, 0, 0, 0)
MOD_ANNOTATIONS = (b'Lcpw/mods/fml/common/Mod;', b'Lnet/minecraftforge/fml/common/Mod;')
TAKEN_OFF = b'Ldev/felnull/mekanismtweaks/bundle/VariantMod;' # No such annotation: FML finds no @Mod there.
SUBSCRIBERS = b'Lnet/minecraftforge/fml/common/Mod$EventBusSubscriber;'
SUBSCRIBERS_TAKEN_OFF = b'Ldev/felnull/mekanismtweaks/bundle/VariantEventBusSubscriber;' # Forge would register all the variants' for the bundle's mod; the bundle registers its variant's.
LOADING_PLUGIN = 'net/minecraftforge/fml/relauncher/IFMLLoadingPlugin'


def properties(path):
    with open(path, encoding='utf-8') as f:
        return dict(tuple(part.strip() for part in line.split('=', 1)) for line in f if '=' in line and not line.lstrip().startswith(('#', '!')))

def newest(*paths):
    times = [0]
    for path in paths:
        if os.path.isfile(path): times.append(os.path.getmtime(path))
        for top, _, files in os.walk(path):
            times += [os.path.getmtime(os.path.join(top, f)) for f in files]
    return max(times)

def released_jar(version, mod_id, minecraft):
    """The reobfuscated jar the build writes (GTNHGradle's, or RetroFuturaGradle's with Minecraft's version in its name), checked to be newer than what it is composed and built from."""
    project = compose.version_dir(version)
    if os.path.isfile(os.path.join(project, 'build.gradle.kts')):
        with open(os.path.join(project, 'build.gradle.kts'), encoding='utf-8') as f:
            project_version = re.search(r'^version = "([^"]+)"', f.read(), re.M).group(1)
        jar_name = f'{mod_id}-{project_version}.jar'
    else:
        jar_name = f'{mod_id}-{minecraft}-{properties(os.path.join(project, "gradle.properties"))["mod_version"]}.jar'
    jar = os.path.join(project, 'build', 'libs', jar_name)
    if not os.path.isfile(jar): raise SystemExit(f'Missing {jar}; run gradlew build in {project} first.')

    groups = [os.path.join(ROOT, 'patches', g) for g in os.listdir(os.path.join(ROOT, 'patches'))
              if version in open(os.path.join(ROOT, 'patches', g, 'targets.txt'), encoding='utf-8').read().split()]
    build_files = [os.path.join(project, f) for f in os.listdir(project)
                   if f.endswith(('.gradle', '.kts', '.properties')) and os.path.isfile(os.path.join(project, f))]  # Not Gradle's .gradle directory.
    if newest(os.path.join(ROOT, 'common'), *groups, os.path.join(project, 'src'), *build_files) > os.path.getmtime(jar):
        raise SystemExit(f'{jar} is older than its sources; run gradlew build in {project} again.')
    return jar

def merge_lang(merged, data):
    """A language file with the keys of both, or None with a problem where a key has two values."""
    lines = merged.decode('utf-8').replace('\r\n', '\n').rstrip('\n').split('\n')
    values = dict(line.split('=', 1) for line in lines if '=' in line and not line.startswith('#'))
    for line in data.decode('utf-8').replace('\r\n', '\n').rstrip('\n').split('\n'):
        if '=' not in line or line.startswith('#'): continue
        key, value = line.split('=', 1)
        if key not in values: lines.append(line)
        elif values[key] != value: return None
        values[key] = value
    return ('\n'.join(lines) + '\n').encode('utf-8')

def interfaces(data):
    """The names of the interfaces the class implements."""
    u2 = lambda at: struct.unpack('>H', data[at:at + 2])[0]
    count, i, k, utf8, classes = u2(8), 10, 1, {}, {}
    while k < count:
        tag = data[i]
        size = {1: 3 + u2(i + 1), 3: 5, 4: 5, 5: 9, 6: 9, 7: 3, 8: 3, 9: 5, 10: 5, 11: 5, 12: 5, 15: 4, 16: 3, 17: 5, 18: 5, 19: 3, 20: 3}[tag]
        if tag == 1: utf8[k] = data[i + 3:i + size].decode('latin-1')
        if tag == 7: classes[k] = u2(i + 1)
        i += size
        k += 2 if tag in (5, 6) else 1
    return [utf8[classes[u2(i + 8 + 2 * n)]] for n in range(u2(i + 6))]

def rewrite_class(data, change):
    """The class with each Utf8 constant changed by change(bytes, whether a string literal uses it), and the classes it refers to."""
    u2 = lambda at: struct.unpack('>H', data[at:at + 2])[0]
    count, i, k = u2(8), 10, 1
    entries, literals, classes = [], set(), []
    while k < count:
        tag = data[i]
        size = {1: 3 + u2(i + 1), 3: 5, 4: 5, 5: 9, 6: 9, 7: 3, 8: 3, 9: 5, 10: 5, 11: 5, 12: 5, 15: 4, 16: 3, 17: 5, 18: 5, 19: 3, 20: 3}[tag]
        if tag == 8: literals.add(u2(i + 1))
        if tag == 7: classes.append(u2(i + 1))
        entries.append((k, data[i:i + size]))
        i += size
        k += 2 if tag in (5, 6) else 1

    out, utf8 = bytearray(data[:10]), {}
    for index, raw in entries:
        if raw[0] == 1:
            utf8[index] = change(bytes(raw[3:]), index in literals)
            out += b'\x01' + struct.pack('>H', len(utf8[index])) + utf8[index]
        else:
            out += raw
    return bytes(out + data[i:]), [utf8[c].decode('latin-1') for c in classes]

def manifest(text):
    attributes = {}
    for line in re.sub(r'\r?\n ', '', text).splitlines():
        if ': ' in line: attributes.update([line.split(': ', 1)])
    return attributes

def manifest_text(attributes):
    lines = []
    for key, value in attributes.items():
        line = f'{key}: {value}'.encode('utf-8')
        lines.append(line[:72])
        lines += [b' ' + line[at:at + 71] for at in range(72, len(line), 71)]
    return b'\r\n'.join(lines) + b'\r\n\r\n'

def main():
    args = sys.argv[1:]
    if not args or args[0].startswith('-'): raise SystemExit(__doc__)
    minecraft, overrides = args[0], {}
    for i in range(1, len(args), 2):
        if args[i] != '--jar' or i + 1 >= len(args) or '=' not in args[i + 1]: raise SystemExit(__doc__)
        name, path = args[i + 1].split('=', 1)
        overrides[name] = os.path.abspath(path)

    here = os.path.join(ROOT, 'bundle', minecraft)
    mod = properties(os.path.join(ROOT, 'common', 'gradle.properties'))
    group, mod_id = mod['mod_group'], mod['mod_id']
    with open(os.path.join(here, 'variants.txt'), encoding='utf-8') as f:
        variants = [line.rstrip('\n').split('\t') for line in f if line.strip() and not line.startswith('#')]
    fallback = next(v[1] for v in variants if v[0] == 'fallback')
    variants = [v for v in variants if v[0] != 'fallback']
    if fallback not in {name for name, _, _ in variants}: raise SystemExit(f'No such variant to fall back on: {fallback}')
    unknown = set(overrides) - {name for name, _, _ in variants}
    if unknown: raise SystemExit(f'No such variant: {", ".join(sorted(unknown))}')

    files, shared, attributes, configs, problems = {}, {}, None, [], []
    for name, version, pattern in variants:
        jar = overrides.get(name) or released_jar(version, mod_id, minecraft)
        package = name.lower()
        rename = lambda resource: resource.replace(f'{mod_id}.', f'{mod_id}.{package}.', 1)
        move = lambda text: text.replace(group.replace('.', '/') + '/', f'{group.replace(".", "/")}/{package}/').replace(group + '.', f'{group}.{package}.')
        move_bytes = lambda raw: move(raw.decode('latin-1')).encode('latin-1') # Utf8 constants are modified UTF-8; the names are ASCII.
        with zipfile.ZipFile(jar) as z:
            own = manifest(z.read('META-INF/MANIFEST.MF').decode('utf-8'))
            own_configs = own.pop('MixinConfigs', '').split(',')
            if own_configs == ['']:
                # MixinBooterLegacy discovers these through ILateMixinLoader, not the manifest.
                own_configs = sorted(entry for entry in z.namelist()
                                     if '/' not in entry and entry.startswith(f'{mod_id}.') and entry.endswith('.mixins.json'))
            if attributes is None: attributes = own
            elif own != attributes: problems.append(f'{name}: its manifest differs from the others: {own}')
            renamed = {c.encode('utf-8'): rename(c).encode('utf-8') for c in own_configs}
            renamed.update({r.encode('utf-8'): rename(r).encode('utf-8') for r in z.namelist() if r.endswith('refmap.json') and '/' not in r})
            configs += [rename(c) for c in own_configs]

            taken_off, refmap_named = 0, 0
            def change(raw, literal):
                nonlocal taken_off, refmap_named
                if raw in MOD_ANNOTATIONS and not literal:
                    taken_off += 1
                    return TAKEN_OFF
                if raw == SUBSCRIBERS and not literal: return SUBSCRIBERS_TAKEN_OFF
                if raw.endswith(b'refmap.json') and raw in renamed: refmap_named += 1
                return renamed.get(raw) or move_bytes(raw)

            for entry in z.namelist():
                data = z.read(entry)
                if entry.endswith('/') or entry == 'META-INF/MANIFEST.MF': continue
                if entry.endswith('.class') and entry.startswith(group.replace('.', '/') + '/'):
                    data, refers = rewrite_class(data, change)
                    files[move(entry)] = (data, refers)
                elif entry.encode('utf-8') in renamed:
                    if entry in own_configs:
                        config = json.loads(data)
                        for key in ('package', 'plugin'):
                            if key in config: config[key] = move(config[key])
                        if 'refmap' in config: config['refmap'] = rename(config['refmap'])
                        data = json.dumps(config, indent=2).encode('utf-8')
                    else:
                        data = move(data.decode('utf-8')).encode('utf-8')
                    files[rename(entry)] = (data, [])
                elif entry == 'cleanmix_version_compatibility.json':
                    compatibility = json.loads(shared.get(entry, b'{}').decode('utf-8'))
                    for target, minimum in json.loads(data).items():
                        target = move(target)
                        if target in compatibility and compatibility[target] != minimum:
                            problems.append(f'{name}: {entry} gives {target} both {compatibility[target]} and {minimum}.')
                        compatibility[target] = minimum
                    shared[entry] = json.dumps(compatibility, indent=2).encode('utf-8')
                elif shared.setdefault(entry, data).replace(b'\r\n', b'\n') == data.replace(b'\r\n', b'\n'): # The CE worktrees have LF.
                    pass
                elif entry.endswith('.lang') and (lang := merge_lang(shared[entry], data)):
                    shared[entry] = lang # Keys for what only some variants have.
                else:
                    problems.append(f'{name}: {entry} differs from the other variants\'.')
            if taken_off != 1: problems.append(f'{name}: @Mod was taken off {taken_off} times, not once.')
            if refmap_named != 1: problems.append(f'{name}: the refmap\'s name was renamed in {refmap_named} classes, not in MixinPlugin alone.')
        print(f'  {name}: {jar}  ({pattern})')

    element = lambda c: c.lstrip('[')[1:-1] if c.startswith('[') and c.lstrip('[').startswith('L') else c
    missing = sorted({element(c) for _, refers in files.values() for c in refers
                      if element(c).startswith(group.replace('.', '/') + '/') and element(c) + '.class' not in files})
    if missing: problems.append(f'Classes referred to but not in the variants: {", ".join(missing)}')
    version = re.search(r'"version"\s*:\s*"([^"]*)"', shared.get('mcmod.info', b'').decode('utf-8'))
    if not version or version.group(1) != mod['mod_version']:
        problems.append(f'mcmod.info says version {version and version.group(1)}, not {mod["mod_version"]}.')
    if problems: raise SystemExit('\n'.join(problems))

    out_dir = os.path.join(ROOT, 'bundle', 'build')
    os.makedirs(out_dir, exist_ok=True)
    out = os.path.join(out_dir, f'{mod["mod_name"]}-{minecraft}[{"+".join(v[0] for v in variants)}]-{mod["mod_version"]}.jar')
    with tempfile.TemporaryDirectory() as classes:
        project = compose.version_dir(variants[0][1])
        with open(os.path.join(project, 'build', 'tmp', 'mixinverify', 'classpath.txt'), encoding='utf-8') as f: # Written by the build's mixinCheck: Forge's libraries too.
            classpath = [line.strip() for line in f if line.strip()]
        classpath.insert(0, os.path.join(project, 'build', 'rfg', f'recompiled_minecraft-{minecraft}.jar'))
        sources = [os.path.join(d, f) for d, _, fs in os.walk(os.path.join(here, 'src')) for f in fs if f.endswith('.java')]
        subprocess.check_call(['javac', '-nowarn', '-source', '8', '-target', '8', '-cp', os.pathsep.join(classpath), '-d', classes] + sources)
        for d, _, fs in os.walk(classes):
            for f in fs:
                with open(os.path.join(d, f), 'rb') as c: files[os.path.relpath(os.path.join(d, f), classes).replace(os.sep, '/')] = (c.read(), [])

    if 'FMLCorePlugin' in attributes:
        bundle = group.replace('.', '/') + '/bundle/Bundle.class'
        if LOADING_PLUGIN not in interfaces(files[bundle][0]): raise SystemExit(f'The variants have FMLCorePlugin {attributes["FMLCorePlugin"]}, which {bundle} does not hand over.')
        attributes['FMLCorePlugin'] = group + '.bundle.Bundle'
    files.update({entry: (data, []) for entry, data in shared.items()})
    listed = [(name.lower(), pattern) for name, _, pattern in variants] + [(fallback.lower(), '')] # An empty pattern matches any Mekanism.
    files['META-INF/mekanismtweaks/variants.txt'] = (''.join(f'{package}\t{pattern}\n' for package, pattern in listed).encode('utf-8'), [])
    if minecraft == '1.7.10':
        attributes.pop('MixinConfigs', None)
    else:
        attributes['MixinConfigs'] = ','.join(configs)
    with zipfile.ZipFile(out, 'w', zipfile.ZIP_DEFLATED) as z:
        z.writestr(zipfile.ZipInfo('META-INF/MANIFEST.MF', DATE), manifest_text(attributes), zipfile.ZIP_DEFLATED)
        for entry in sorted(files): z.writestr(zipfile.ZipInfo(entry, DATE), files[entry][0], zipfile.ZIP_DEFLATED)
    print(os.path.relpath(out, ROOT))

main()

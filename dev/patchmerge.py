"""Merge Java classes of one package into one file, in the common files and every patch group at once, then compose the versions.

usage: python -I dev/patchmerge.py <workspace> <file> <class>... [--group <single-version group>] [--check]

A class is its name under the mod's package, as upgrade.mixin.MufflerParticles, and <file> the merged file's, as
upgrade.mixin.Muffler. Each version's merged file is its classes' files as composed now, in the order given: the package,
their imports together (sorted as IntelliJ does), then each class as its file had it, without public (Mixins of one role
for different targets, as bugfix.mixin.CorrectEnergyDisplay). A version without any of the classes has no merged file.
The common file is made from common/, and each group's patch from its first version no later group changes the classes'
files in, as patchrename.py does; the groups' patches of the classes' files go. The names of the classes stay, and so do
the Mixin JSONs and mixinsites.approved.json, which name the classes. With --check, it shows each version's merged file's
size and the groups it writes, and changes nothing.
With --group, only that version's patch group receives the merge.
"""
import os
import re
import subprocess
import sys
from pathlib import Path

DEV = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, DEV)  # -I leaves out the script's folder.
import compose  # noqa: E402
from patchrename import path_of, sorted_imports  # noqa: E402

DECLARATION = re.compile(r'^public ((?:abstract |final )*(?:class|interface|@interface) )')


def merged(texts):
    """The merged file of the classes' files (lines, or None where a version has not got one), or None when it has none."""
    texts = [t for t in texts if t is not None]
    if not texts:
        return None
    package, imports, bodies = None, [], []
    for lines in texts:
        at = [i for i, line in enumerate(lines) if line.startswith('import ')]
        package = package or next(line for line in lines if line.startswith('package '))
        imports += [line for line in (lines[at[0]:at[-1] + 1] if at else []) if line.strip() and line not in imports]
        body = lines[(at[-1] if at else next(i for i, line in enumerate(lines) if line.startswith('package '))) + 1:]
        while body and not body[0].strip():
            body = body[1:]
        while body and not body[-1].strip():
            body = body[:-1]
        bodies.append([DECLARATION.sub(r'\1', line) for line in body])
    out = [package, '']
    if imports:
        out += sorted_imports('\n'.join(imports)).split('\n') + ['']
    for body in bodies:
        out += body + ['']
    return out[:-1]


def merge_group(ws, group, target, sources, check):
    groups = compose.groups()
    if group not in groups or len(compose.targets(group)) != 1:
        raise SystemExit(f'{group}: choose a patch group with exactly one target')
    version = next(iter(compose.targets(group)))
    files = compose.compose(version)
    if target in files and target not in sources:
        raise SystemExit(f'{version}: destination already exists: {target}')
    sources = [file for file in sources if file in files]
    if len(sources) < 2:
        raise SystemExit(f'{version}: fewer than two source files to merge')

    later = [g for g in groups[groups.index(group) + 1:] if version in compose.targets(g)]
    for file in [target, *sources]:
        for g in later:
            if file in compose.group_files(g) or compose.excluded(compose.excludes(g), file):
                raise SystemExit(f'{g} also changes {file} in {version}')
        path = Path(compose.version_dir(version), file)
        if (compose.lines(path) if path.is_file() else None) != files.get(file):
            raise SystemExit(f'{version}: save or compose {file} before merging')

    result = merged([files[file] for file in sources])
    print(f'{group}: {len(sources)} files into {target} ({len(result)} lines) in {version}')
    if check:
        return

    path = Path(compose.version_dir(version), target)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(compose.encode(result, path.read_bytes() if path.exists() else None))
    save = [sys.executable, '-I', os.path.join(DEV, 'patchsave.py'), ws, group, version, '--no-json']
    subprocess.run([*save, target], cwd=ws, check=True)
    subprocess.run([*save, '--delete', *(file for file in sources if file != target)], cwd=ws, check=True)
    subprocess.run([sys.executable, '-I', os.path.join(DEV, 'compose.py'), version], cwd=ws, check=True)
    subprocess.run([sys.executable, '-I', os.path.join(DEV, 'mixinjson.py'), version, '--check'], cwd=ws, check=True)


def main():
    args = [a for a in sys.argv[1:] if a != '--check']
    check = '--check' in sys.argv
    group = None
    if '--group' in args:
        index = args.index('--group')
        if index + 1 == len(args):
            raise SystemExit(__doc__)
        group = args[index + 1]
        del args[index:index + 2]
    if len(args) < 3:
        raise SystemExit(__doc__)
    ws, new, olds = os.path.abspath(args[0]), args[1], args[2:]
    if any(old.rsplit('.', 1)[0] != new.rsplit('.', 1)[0] for old in olds):
        raise SystemExit('the classes and the file must be of one package')
    target, sources = path_of(new), [path_of(old) for old in olds]
    if target in sources:
        sources.remove(target)
        sources.insert(olds.index(new), target)  # A class named as the file stays in its place among the others.
    if group is not None:
        merge_group(ws, group, target, sources, check)
        return

    versions = [v for v in compose.versions() if os.path.isdir(compose.version_dir(v))]
    want = {v: merged([compose.compose(v).get(s) for s in sources]) for v in versions}
    groups = compose.groups()
    touching = [g for g in groups if any(s in compose.group_files(g) for s in sources)]
    plan = []  # (group, the version its patch is made from)
    for group in touching:
        later = touching[touching.index(group) + 1:]
        version = next((v for v in compose.targets(group) if v in want and not any(v in compose.targets(g) for g in later)), None)
        if version is None:
            raise SystemExit(f'{group}: every version of it is changed by a later group too')
        plan.append((group, version))
    for v in versions:
        print(f'{v}: {"no file" if want[v] is None else f"{len(want[v])} lines"}')
    for group, version in plan:
        print(f'{group}: from {version}')
    if check:
        return

    common = compose.common_files()
    for s in sources:
        if s in common:
            os.remove(os.path.join(compose.COMMON, s))
    common_merged = merged([common.get(s) for s in sources])
    if common_merged is not None:
        with open(os.path.join(compose.COMMON, target), 'w', encoding='utf-8', newline='\n') as w:
            w.write('\n'.join(common_merged) + '\n')
        print(f'common: {target}')
    for group, version in plan:
        files = compose.group_files(group)
        for s in sources:
            if s in files and s != target:
                os.remove(files[s])
        before = compose.compose(version, until=group).get(target)
        own = os.path.join(compose.PATCHES, group, target + '.patch')
        diff = compose.unified(before, want[version], target) if before is not None or want[version] is not None else []
        if os.path.exists(own):
            os.remove(own)
        if diff:
            os.makedirs(os.path.dirname(own), exist_ok=True)
            with open(own, 'w', encoding='utf-8', newline='\n') as w:
                w.write('\n'.join(diff) + '\n')
        print(f'{group}: {"patch" if diff else "no change"} from {version}')

    wrong = [v for v in versions if compose.compose(v).get(target) != want[v] or any(s in compose.compose(v) for s in sources if s != target)]
    if wrong:
        raise SystemExit(f'not as merged in {" ".join(wrong)}')
    subprocess.run([sys.executable, '-I', os.path.join(DEV, 'compose.py')], cwd=ws, check=True)
    for version in versions:
        subprocess.run([sys.executable, '-I', os.path.join(DEV, 'mixinjson.py'), version, '--check'], cwd=ws)


if __name__ == '__main__':
    main()

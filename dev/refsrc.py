"""Find classes and lines in a version's reference sources (Mekanism, Minecraft/Forge, other mods).

python -I dev/refsrc.py <version[,version...]|all> <class> [regex] [-A N] [-B N] [-C N]

<class> is a simple name (ItemFreeRunners), the end of a qualified one (item.ItemFreeRunners, mekanism.common.item.ItemFreeRunners),
a glob on the simple name (*FreeRunners*), or * for every file. Without a regex the matching files are listed; with one, the matching
lines of those files are shown with line numbers, and -A/-B/-C lines after, before or around them.
"""

import argparse, fnmatch, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent  # The workspace, above dev/.
sys.path.insert(0, str(ROOT / 'dev'))  # -I leaves out the script's folder.
import compose  # noqa: E402
SOURCES = ('mekanism-src', 'minecraft-src', 'mod-reference-src')  # Under the version's build/rfg/<source>/java.


def versions(arg):
    known = [line.strip() for line in (ROOT / 'contexts.txt').read_text(encoding='utf-8').splitlines() if line.strip()]
    if arg == 'all': return known
    chosen = arg.split(',')
    unknown = [v for v in chosen if v not in known]
    if unknown: sys.exit(f'Unknown versions: {", ".join(unknown)} (contexts.txt has {", ".join(known)})')
    return chosen


def matches(java, base, pattern):
    if pattern == '*': return True
    dotted = '.'.join(java.relative_to(base).with_suffix('').parts)
    if any(c in pattern for c in '*?['): return fnmatch.fnmatchcase(dotted.rsplit('.', 1)[-1], pattern)
    return dotted == pattern or dotted.endswith('.' + pattern)


def files(version, pattern):
    missing = []
    for source in SOURCES:
        base = Path(compose.version_dir(version)) / 'build' / 'rfg' / source / 'java'
        if not base.is_dir():
            missing.append(source)
            continue
        for java in sorted(base.rglob('*.java')):
            if matches(java, base, pattern): yield java
    if len(missing) == len(SOURCES): print(f'{version}: no reference sources under build/rfg (sync the Gradle project first)', file=sys.stderr)


def show(java, regex, before, after):
    lines = java.read_text(encoding='utf-8', errors='replace').splitlines()
    hits = [i for i, line in enumerate(lines) if regex.search(line)]
    if not hits: return False
    shown = -1
    for i in hits:
        start = max(i - before, shown + 1)
        if shown >= 0 and start > shown + 1: print('--')
        for j in range(start, min(i + after, len(lines) - 1) + 1):
            print(f'{java.relative_to(ROOT).as_posix()}:{j + 1}{":" if j == i or regex.search(lines[j]) else "-"} {lines[j]}')
            shown = j
    return True


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    parser = argparse.ArgumentParser(description=__doc__.split('\n\n')[0])
    parser.add_argument('versions')
    parser.add_argument('cls')
    parser.add_argument('regex', nargs='?')
    parser.add_argument('-A', type=int, default=0)
    parser.add_argument('-B', type=int, default=0)
    parser.add_argument('-C', type=int, default=0)
    args = parser.parse_args()
    regex = re.compile(args.regex) if args.regex else None
    found = False
    for version in versions(args.versions):
        for java in files(version, args.cls):
            if regex is None:
                print(java.relative_to(ROOT).as_posix())
                found = True
            elif show(java, regex, max(args.B, args.C), max(args.A, args.C)):
                found = True
    if not found: sys.exit('No match.')


main()

"""List the handlers that go in at different code in different versions, or not as approved: python -I dev/mixinsites.py [<version>[,<version>...]|all] [--all] [--approve [<handler>...]].

Reads each version's build/mixinverify/report.json (mixinCheck writes it), where each call of a handler comes with the target's
own code (before Mixin) of the line it went in and of the lines just before and after. A handler in two or more of the versions
whose calls are not the same code in all of them is listed, with the versions grouped by their calls, as one of: a different
count, different statements, or the same statements between different neighbors (an ordinal that picks another of the same
statement, which counting does not show). Code is compared as instructions (owners by simple name, locals by name, goto left out),
so formatting does not count. A handler at HEAD, RETURN or TAIL, or a @WrapMethod, is compared by its methods and counts only, as
its statements are whatever the method starts or ends with. A line is shown from the version's reference source (Mekanism's own
source and Minecraft's) when it has the names the instructions use, else as the instructions (v8's jar is not built from its
source revision). --all lists every handler.

mixinsites.approved.json keeps the calls of handlers read and found right, by version. A handler whose calls are as approved in
every version it is in is not listed, and one whose calls changed from them is, though they are the same in all versions.
--approve records the calls of the handlers it lists (or of those named, as enchant.mixin.cofh.holding.GasItem#holdingCapacity)
in the versions read; a handler approved and gone from them is listed, and approving it drops its record there. A handler
of a bugfix package is listed in a version where it is not approved, though its calls are as in the others: whether that
Mekanism still has the bug (or has it fixed elsewhere than the code the fix goes in) is read there before approving it.
"""

import argparse, json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent  # The workspace, above dev/.
sys.path.insert(0, str(ROOT / 'dev'))  # -I leaves out the script's folder.
import compose  # noqa: E402
APPROVED = Path(__file__).resolve().parent / 'mixinsites.approved.json'
ENDS = {'HEAD', 'RETURN', 'TAIL'}  # Points whose statement is the method's own start or end.
SOURCES = ('mekanism-src', 'minecraft-src')  # Under the version's build/rfg/<source>/java, compiled to the classes' lines.
PREFIX = 'dev.felnull.mekanismtweaks.'


def versions(arg):
    known = [line.strip() for line in (ROOT / 'contexts.txt').read_text(encoding='utf-8').splitlines() if line.strip()]
    if arg == 'all': return known
    chosen = arg.split(',')
    unknown = [v for v in chosen if v not in known]
    if unknown: sys.exit(f'Unknown versions: {", ".join(unknown)} (contexts.txt has {", ".join(known)})')
    return chosen


def method_name(target):
    """mekanism.common.tile.TileEntityFactory.onUpdate()V -> TileEntityFactory.onUpdate (a body @WrapMethod moved as its method)."""
    owner, name = target[:target.index('(')].rsplit('.', 1)
    return owner.rsplit('.', 1)[-1] + '.' + re.sub(r'\$mixinextras\$wrapped\$\d+$', '', name)


def code(statement):
    return None if statement is None else ', '.join(t for t in statement['code'].split(', ') if t != 'goto')


def calls(handler):
    """Each call as (method, before, at, after), sorted (the method alone at the method's ends), and the same with the report's target and site for showing."""
    ends = set(handler.get('at', ['?'])) <= ENDS
    shown = []
    for target, sites in handler['targets'].items():
        for line, site in zip(sites, handler.get('sites', {}).get(target, [None] * len(sites))):
            site = site or {'before': None, 'at': None, 'after': None}
            key = (method_name(target), None, None, None) if ends else (method_name(target), code(site['before']), code(site['at']), code(site['after']))
            shown.append((key, target, line, site))
    shown.sort(key=lambda c: (c[0][0], c[2]))
    return tuple(c[0] for c in shown), shown


def approved_calls():
    return json.loads(APPROVED.read_text(encoding='utf-8')) if APPROVED.is_file() else {}


def changed(version, handlers):
    """The handlers approved in [version] whose calls in its report's [handlers] are not as approved (mixinCheck tells them)."""
    return [h for h, record in approved_calls().items() if version in record
            and record[version] != ([list(c) for c in calls(handlers[PREFIX + h])[0]] if PREFIX + h in handlers else [])]


def source_lines(version, target, cache):
    owner = target[:target.index('(')].rsplit('.', 1)[0].split('$')[0]
    for source in SOURCES:
        path = Path(compose.version_dir(version)) / 'build' / 'rfg' / source / 'java' / (owner.replace('.', '/') + '.java')
        if path.is_file():
            if path not in cache: cache[path] = path.read_text(encoding='utf-8', errors='replace').splitlines()
            return cache[path]
    return None


def show(version, shown, cache):
    method = None
    for key, target, line, site in shown:
        if key[0] != method:
            method = key[0]
            print(f'    {method}')
        else:
            print('      --')
        text = source_lines(version, target, cache)
        if site['at'] is None: print(f'      > {line}  (code not found)')
        for mark, statement in (' ', site['before']), ('>', site['at']), (' ', site['after']):
            if statement is None: continue
            n = statement['line']
            shown_line = text[n - 1].strip() if text and 0 < n <= len(text) else ''
            names = re.findall(r'\.(\w+)', statement['code'])
            if not shown_line or names and not any(name in shown_line for name in names): shown_line = statement['code']  # Not the source the class came from.
            print(f'      {mark} {n if n >= 0 else "-"}  {shown_line}')


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    parser = argparse.ArgumentParser(description=__doc__.split('\n')[0])
    parser.add_argument('versions', nargs='?', default='all')
    parser.add_argument('--all', action='store_true', help='also list the handlers that go in at the same code everywhere')
    parser.add_argument('--approve', nargs='*', metavar='handler', help='record the calls of the handlers listed, or of those named')
    args = parser.parse_args()
    approved = approved_calls()

    reports = {}
    for version in versions(args.versions):
        path = Path(compose.version_dir(version)) / 'build' / 'mixinverify' / 'report.json'
        if not path.is_file():
            print(f'{version}: no report (run compileJava)', file=sys.stderr)
            continue
        report = json.loads(path.read_text(encoding='utf-8'))
        if not any('sites' in h for h in report['handlers'].values()):
            print(f'{version}: the report has no code (made before MixinVerify wrote it; run compileJava)', file=sys.stderr)
            continue
        reports[version] = report['handlers']

    handlers = sorted({h for r in reports.values() for h in r} | {PREFIX + h for h, r in approved.items() if any(v in r for v in reports)})  # Also those approved and gone.
    listed, changed_count = [], 0
    cache = {}
    for handler in handlers:
        present = [v for v in reports if handler in reports[v]]
        record = approved.get(handler.removeprefix(PREFIX), {})
        changed = [v for v in reports if v in record and record[v] != ([list(c) for c in calls(reports[v][handler])[0]] if v in present else [])]
        unrecorded = not record or any(v not in record for v in present)
        groups = {}
        for version in present:
            keys, shown = calls(reports[version][handler])
            groups.setdefault(keys, []).append((version, shown))
        kinds = []
        if changed:
            changed_count += 1
            kinds.append(f'changed since approved in {", ".join(changed)}')
        unread = [v for v in present if '.bugfix.' in handler and v not in record]  # Whether Mekanism has the bug is read in each version.
        if unread: kinds.append(f'bug fix not approved in {", ".join(unread)}')
        if len(groups) > 1 and unrecorded:
            keys = list(groups)
            if len({len(k) for k in keys}) > 1: kinds.append('different counts')
            elif len({tuple(c[0] for c in k) for k in keys}) > 1: kinds.append('different methods')
            elif len({tuple((c[0], c[2]) for c in k) for k in keys}) == 1: kinds.append('same statements, different neighbors')
            else: kinds.append('different statements')
        if not kinds and not args.all: continue
        listed.append(handler)
        injector = reports[present[0]][handler]['injector'].rsplit('.', 1)[-1] if present else '-'
        print(f'{handler.removeprefix(PREFIX)} ({injector}): {"; ".join(kinds) or ("approved" if record else "same")}')
        for group in groups.values():
            print(f'  {", ".join(v for v, _ in group)}')
            show(group[0][0], group[0][1], cache)
        for version in changed:
            print(f'  approved in {version}')
            for method, before, at, after in record.get(version, []):
                print(f'    {method}' + (f'\n      > {at}' if at is not None else ''))
        print()
    print(f'{len(listed)} of {len(handlers)} handlers in {", ".join(reports)} listed ({changed_count} changed since approved)')

    if args.approve is not None:
        names = [PREFIX + n.removeprefix(PREFIX) for n in args.approve] or listed
        unknown = [n for n in names if n not in handlers]
        if unknown: sys.exit(f'Not in the reports: {", ".join(unknown)}')
        for handler in names:
            record = approved.setdefault(handler.removeprefix(PREFIX), {})
            for version in reports:
                if handler in reports[version]: record[version] = [list(c) for c in calls(reports[version][handler])[0]]
                else: record.pop(version, None)
            if not record: del approved[handler.removeprefix(PREFIX)]  # Gone from every version.
        text = ',\n'.join(f'  {json.dumps(h)}: {{\n' + ',\n'.join(f'    {json.dumps(v)}: [' + ', '.join(json.dumps(c, ensure_ascii=False) for c in cs) + ']' for v, cs in sorted(r.items())) + '\n  }'
                          for h, r in sorted(approved.items()))  # A version's calls on one line.
        APPROVED.write_text('{\n' + text + '\n}\n', encoding='utf-8', newline='\n')
        print(f'approved {len(names)} handlers in {", ".join(reports)}')


if __name__ == '__main__':
    main()

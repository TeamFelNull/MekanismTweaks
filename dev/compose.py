"""Compose a version's project from the common files and the patch groups: python -I dev/compose.py <version>... [--check] [--force] [--refresh].

The workspace: common/ holds the files every version starts from, laid out as a version's project (src/main/java/...,
gradle/wrapper/...); patches/<group>/ what a group does, in the order of the groups' names, to the versions its
targets.txt lists (one a line), first leaving out what its excludes.txt names (excludes): <file>.patch changes a file (git's unified diff: with /dev/null it adds or deletes it,
with `rename from` it moves it), and any other file is put as it is (a build script, a jar). A version, <Minecraft>-<line> (1.12.2-v9),
is the project versions/<Minecraft>/<line>/, which gets the result; contexts.txt lists the versions.

A patch's changes are found by their removed lines and the unchanged lines around them, not by line numbers (apply), so
a change to the common files next to a patch's change does not stop it; it says so, and --refresh rewrites such patches
to have the unchanged lines as they are now.

Writes only the files that change and deletes the ones a version no longer has. It stops, writing nothing, when a file
was edited since it was composed (its text is neither the last composed one, kept in the version's .composed.json,
nor the new one), so an edit not saved to a patch group (patchsave.py) is not lost; --force writes over it. --check only
says what it would do. Gradle runs it before building (compose.gradle).
"""
import difflib
import hashlib
import itertools
import json
import os
import re
import sys

ws = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))  # The workspace, above dev/.
COMMON = os.path.join(ws, 'common')
PATCHES = os.path.join(ws, 'patches')
VERSIONS = os.path.join(ws, 'versions')
STAMP = '.composed.json'
TARGETS = 'targets.txt'
EXCLUDES = 'excludes.txt'


def version_dir(version):
    minecraft, line = version.split('-', 1)
    return os.path.join(VERSIONS, minecraft, line)


def is_text(data):
    if b'\0' in data:
        return False
    try:
        data.decode('utf-8')
        return True
    except UnicodeDecodeError:
        return False


def split(text):
    out = text.replace('\r\n', '\n').split('\n')
    return out[:-1] if out and out[-1] == '' else out


def lines(path):
    with open(path, 'rb') as f:
        return split(f.read().decode('utf-8'))


def groups():
    return sorted(d for d in os.listdir(PATCHES) if os.path.isdir(os.path.join(PATCHES, d))) if os.path.isdir(PATCHES) else []


def targets(group):
    p = os.path.join(PATCHES, group, TARGETS)
    return [l.strip() for l in lines(p) if l.strip()] if os.path.exists(p) else []


def excludes(group):
    """The group's excludes.txt as (keep, regex) by line: a path, a folder ending in / for everything under it, * within a name, ** across folders, ! to keep."""
    p = os.path.join(PATCHES, group, EXCLUDES)
    out = []
    for line in lines(p) if os.path.exists(p) else []:
        line = line.strip()
        if not line:
            continue
        keep = line.startswith('!')
        pattern = line[1:] if keep else line
        if pattern.endswith('/'):
            pattern += '**'
        regex = re.escape(pattern).replace(r'\*\*/', '(?:.*/)?').replace(r'\*\*', '.*').replace(r'\*', '[^/]*')
        out.append((keep, re.compile(regex + '$')))
    return out


def excluded(rules, file):
    """Whether the rules leave the file out: the last line that matches it decides."""
    out = False
    for keep, regex in rules:
        if regex.match(file):
            out = not keep
    return out


def versions():
    listed = [l.strip() for l in lines(os.path.join(ws, 'contexts.txt')) if l.strip()] if os.path.exists(os.path.join(ws, 'contexts.txt')) else []
    return sorted(set(listed) | {v for g in groups() for v in targets(g)})


def header(patch):
    h = {}
    for l in patch:
        if l.startswith('@@'):
            break
        if l.startswith('--- '):
            h['old'] = l[4:].split('\t')[0].strip()
        elif l.startswith('+++ '):
            h['new'] = l[4:].split('\t')[0].strip()
        elif l.startswith('rename from '):
            h['from'] = l[12:].strip()
    return h


def hunks(patch_lines):
    """The hunks: the line of the old text the header names (0-based; None for a bare `@@`) and the lines as (kind, text)."""
    out = []
    for l in patch_lines:
        if l.startswith('@@'):
            m = re.match(r'^@@ -(\d+)(?:,(\d+))?', l)
            out.append((int(m.group(1)) - (0 if m.group(2) == '0' else 1) if m else None, []))
        elif out and not l.startswith('\\'):
            out[-1][1].append((' ', '') if l == '' else (l[0], l[1:]))  # An editor may strip the space of an empty context line.
    return out


def changes(hunk):
    """The hunk's runs of removed and added lines: (where the run starts among the hunk's old lines, the unchanged lines up to it, removed, added, the unchanged lines after it)."""
    out = []
    old = i = 0
    while i < len(hunk):
        if hunk[i][0] == ' ':
            old += 1
            i += 1
            continue
        start = i
        while start > 0 and hunk[start - 1][0] == ' ':
            start -= 1
        end = i
        while end < len(hunk) and hunk[end][0] != ' ':
            end += 1
        stop = end
        while stop < len(hunk) and hunk[stop][0] == ' ':
            stop += 1
        removed = [t for k, t in hunk[i:end] if k == '-']
        out.append((old, [t for _, t in hunk[start:i]], removed, [t for k, t in hunk[i:end] if k == '+'], [t for _, t in hunk[end:stop]]))
        old += len(removed)
        i = end
    return out


def place(lines, before, removed, after, lo, hint):
    """Where a run goes in [lines] from [lo] (see apply), and how many of the unchanged lines around it match there."""
    if not before and not removed and not after:
        return min(max(lo, lo if hint is None else hint), len(lines)), 0  # Only adds lines, as into a new file.
    n = len(removed)
    scored = []
    for at in range(lo, len(lines) - n + 1):
        if lines[at:at + n] == removed:
            scored.append((sum(at - d >= 0 and lines[at - d] == t for d, t in enumerate(reversed(before), 1))
                           + sum(at + n + d < len(lines) and lines[at + n + d] == t for d, t in enumerate(after)), at))
    best = max((s for s, _ in scored), default=None)
    spots = [at for s, at in scored if s == best]
    if not spots or best == 0 and len(spots) > 1:
        raise ValueError(f'a change near line {"?" if hint is None else hint + 1} does not apply: it expects '
                         + next((l.strip() for l in removed + before + after if l.strip()), 'an empty line'))
    if hint is None and len(spots) > 1:
        raise ValueError(f'a change fits {len(spots)} places: give it more unchanged lines or the header\'s line numbers')
    return min(spots, key=lambda at: abs(at - hint) if hint is not None else 0), best


def apply(old, patch_lines):
    """
    The lines with the patch applied, and how many runs of changes found their place with some unchanged lines around them differing.

    Each run of removed and added lines goes after the previous run, where its removed lines are, with the most of the
    unchanged lines around it as the patch has them (when none of them match, only where the removed lines are just once),
    the nearest to the line the header names after the earlier runs' moves. The header's numbers are only that hint, and
    the line counts are not read: a hunk written by hand may change its lines freely or be a bare `@@`.
    """
    result = list(old)
    lo = shift = fuzzy = 0
    for start, hunk in hunks(patch_lines):
        for offset, before, removed, added, after in changes(hunk):
            at, matched = place(result, before, removed, after, lo, None if start is None else start + offset + shift)
            fuzzy += matched < len(before) + len(after)
            result[at:at + len(removed)] = added
            lo = at + len(added)
            if start is not None:
                shift = at + len(added) - (start + offset + len(removed))
    return result, fuzzy


def group_files(group):
    """The group's patches and the files it puts, by the file they are for."""
    root = os.path.join(PATCHES, group)
    out = {}
    for d, _, fs in os.walk(root):
        for f in fs:
            path = os.path.join(d, f)
            rel = os.path.relpath(path, root).replace(os.sep, '/')
            if rel in (TARGETS, EXCLUDES):
                continue
            out[rel[:-len('.patch')] if rel.endswith('.patch') else rel] = path
    return out


def common_files():
    files = {}
    for d, _, fs in os.walk(COMMON):
        for f in fs:
            path = os.path.join(d, f)
            with open(path, 'rb') as r:
                data = r.read()
            files[os.path.relpath(path, COMMON).replace(os.sep, '/')] = split(data.decode('utf-8')) if is_text(data) else data
    return files


def compose(version, until=None, applied=None):
    """
    Every file of a version: path -> lines (a text) or bytes (anything else), applying the groups before [until] only when given.
    Into [applied] go the patches that change a file there: (group, file, the patch's path, the text before, after it, how many
    runs found their place with unchanged lines around them differing).
    """
    files = common_files()
    for group in groups():
        if group == until:
            break
        if version not in targets(group):
            continue
        rules = excludes(group)
        if rules:
            files = {f: v for f, v in files.items() if not excluded(rules, f)}
        for file, path in sorted(group_files(group).items()):
            with open(path, 'rb') as r:
                data = r.read()
            if not path.endswith('.patch'):
                files[file] = split(data.decode('utf-8')) if is_text(data) else data
                continue
            patch = split(data.decode('utf-8'))
            h = header(patch)
            try:
                if h.get('new') == '/dev/null':
                    files.pop(file, None)
                    continue
                if 'from' in h:
                    old = files.pop(h['from'])
                elif h.get('old') == '/dev/null':
                    old = []
                else:
                    old = files[file]
                files[file], fuzzy = apply(old, patch)
                if applied is not None and h.get('old') != '/dev/null':
                    applied.append((group, file, path, old, files[file], fuzzy))
            except (ValueError, KeyError) as e:
                raise SystemExit(f'{version}: {group} on {file}: {e}')
    return files


def digest(data):
    if isinstance(data, list):
        data = '\n'.join(data).encode('utf-8')
    elif is_text(data):
        data = '\n'.join(split(data.decode('utf-8'))).encode('utf-8')
    return hashlib.sha1(data).hexdigest()


def encode(content, existing):
    """The bytes to write: a text with the line ends the file on disk has (CRLF only where it had them), anything else as it is."""
    if isinstance(content, bytes):
        return content
    crlf = existing is not None and b'\r\n' in existing
    return (('\r\n' if crlf else '\n').join(content) + ('\r\n' if crlf else '\n') if content else '').encode('utf-8')


def run(version, check=False, force=False, files=None):
    root = version_dir(version)
    stamp_path = os.path.join(root, STAMP)
    stamp = json.load(open(stamp_path, encoding='utf-8')) if os.path.exists(stamp_path) else {}
    if files is None:
        applied = []
        files = compose(version, applied=applied)
        for group, file, *_, fuzzy in applied:
            if fuzzy:
                print(f'{version}: {group} on {file}: applied with changed lines around a change (--refresh rewrites the patch)')
    new ={f: digest(c) for f, c in files.items()}
    writes, deletes, edited = {}, [], []
    for file in sorted(set(files) | set(stamp)):
        path = os.path.join(root, file)
        existing = open(path, 'rb').read() if os.path.isfile(path) else None
        now = digest(existing) if existing is not None else None
        if now is not None and now != stamp.get(file) and now != new.get(file):
            edited.append(file)  # Changed since it was composed, to neither the composed nor the new text.
        if file not in files:
            if existing is not None:
                deletes.append(file)
        elif now != new[file]:
            writes[file] = encode(files[file], existing)
    if edited and not force:
        raise SystemExit(f'{version}: edited since composed, not saved to a patch group: ' + ', '.join(edited) + ' (patchsave.py, or --force to write over them)')
    for file in writes:
        print(f'{version}: {"would write" if check else "write"} {file}')
    for file in deletes:
        print(f'{version}: {"would delete" if check else "delete"} {file}')
    if check:
        return
    for file, data in writes.items():
        path = os.path.join(root, file)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, 'wb') as w:
            w.write(data)
        if file in ('gradlew',) or file.endswith('.sh'):
            os.chmod(path, 0o755)
    for file in deletes:
        os.remove(os.path.join(root, file))
        folder = os.path.dirname(os.path.join(root, file))
        while folder != root and os.path.isdir(folder) and not os.listdir(folder):  # Folders the deleted files leave empty, as a moved package.
            os.rmdir(folder)
            folder = os.path.dirname(folder)
    os.makedirs(root, exist_ok=True)
    with open(stamp_path, 'w', encoding='utf-8', newline='\n') as w:
        json.dump(new, w, indent=0, sort_keys=True)
        w.write('\n')


def unified(before, after, file):
    """A patch from [before] (None: not there) to [after] (None: deleted), as patchsave.py writes them (hunks)."""
    if after is None:
        return ['--- a/' + file, '+++ /dev/null'] + ([f'@@ -1,{len(before)} +0,0 @@'] + ['-' + l for l in before] if before else [])
    if before is None:
        return ['--- /dev/null', '+++ b/' + file] + hunks_for([], after)
    body = hunks_for(before, after)
    return ['--- a/' + file, '+++ b/' + file] + body if body else []


def hunks_for(before, after):
    """
    The hunks from [before] to [after]: each run of changes with as few unchanged lines on each side as apply needs to find it
    alone (none when its removed lines are there just once), as a mixin's injection point names no more than it must. Runs
    whose unchanged lines meet go in one hunk.
    """
    runs = []
    for tag, i1, i2, j1, j2 in difflib.SequenceMatcher(None, before, after, autojunk=False).get_opcodes():
        if tag == 'equal':
            continue
        if runs and runs[-1][1] == i1 and runs[-1][3] == j1:
            runs[-1] = (runs[-1][0], i2, runs[-1][2], j2)  # No unchanged line between: one run.
        else:
            runs.append((i1, i2, j1, j2))
    result, lo, shift, windows = list(before), 0, 0, []
    for n, (i1, i2, j1, j2) in enumerate(runs):
        first, last = runs[n - 1][1] if n else 0, runs[n + 1][0] if n + 1 < len(runs) else len(before)  # The unchanged lines it may take.
        removed, added, at = before[i1:i2], after[j1:j2], i1 + shift
        count = 0 if removed or not before else 1  # Added lines alone need a line to go next to.
        while True:
            start, end = max(first, i1 - count), min(last, i2 + count)
            try:
                found = place(result, before[start:i1], removed, before[i2:end], lo, None)[0]
            except ValueError:
                found = None
            if found == at or start == first and end == last:
                break
            count += 1
        windows.append([start, end, i1, i2, j1, j2])
        result[at:at + len(removed)] = added
        lo, shift = at + len(added), shift + len(added) - len(removed)
    hunks = []
    for w in windows:
        if hunks and w[0] < hunks[-1][-1][1]:
            hunks[-1].append(w)
        else:
            hunks.append([w])
    out, shift = [], 0
    for hunk in hunks:
        start, end = hunk[0][0], hunk[-1][1]
        lines, k = [], start
        for _, _, i1, i2, j1, j2 in hunk:
            lines += [' ' + l for l in before[k:i1]] + ['-' + l for l in before[i1:i2]] + ['+' + l for l in after[j1:j2]]
            k = i2
        lines += [' ' + l for l in before[k:end]]
        old, new = end - start, sum(1 for l in lines if l[0] != '-')
        out.append(f'@@ -{span(start, old)} +{span(start + shift, new)} @@')
        out += lines
        shift += new - old
    return out


def span(start, count):
    """A side of a hunk's header as git writes it: 1-based, the line before an empty side, the count left out when 1."""
    return f'{start + 1}' if count == 1 else f'{start + (1 if count else 0)},{count}'


def refresh():
    """Rewrites the patches into the form patchsave.py writes, with the unchanged lines as they are now, when every version then composes the same."""
    composed, rewritten = {}, {}
    for version in versions():
        applied = []
        composed[version] = compose(version, applied=applied)
        for group, file, path, before, after, _ in applied:
            if path in rewritten:
                continue
            with open(path, encoding='utf-8') as r:
                text = r.read()
            head = list(itertools.takewhile(lambda l: not l.startswith('@@'), split(text)))
            new = '\n'.join(head + list(itertools.dropwhile(lambda l: not l.startswith('@@'), unified(before, after, file)))) + '\n'
            if new != text.replace('\r\n', '\n'):
                rewritten[path] = text
                with open(path, 'w', encoding='utf-8', newline='\n') as w:
                    w.write(new)
    for version in versions():
        applied = []
        if compose(version, applied=applied) != composed[version] or any(fuzzy for *_, fuzzy in applied):
            for path, text in rewritten.items():
                with open(path, 'w', encoding='utf-8', newline='\n') as w:
                    w.write(text)
            raise SystemExit(f'{version}: the rewritten patches do not compose the same; left as they were')
    for path in rewritten:
        print(f'rewrote {os.path.relpath(path, ws)}')


if __name__ == '__main__':
    args = sys.argv[1:]
    if '--refresh' in args:
        refresh()
    names = [a for a in args if not a.startswith('--')] or versions()
    for name in names:
        run(name, '--check' in args, '--force' in args)

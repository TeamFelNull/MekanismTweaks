"""Move public static methods between existing Java classes and rebase the version patches."""

import argparse
import contextlib
import importlib.util
import io
from pathlib import Path
import re
import shutil
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parent))
import compose
from patchrename import ROOT


JAVA = 'src/main/java/'
IDENTIFIER = r'[A-Za-z_$][\w$]*'
PACKAGE = re.compile(r'^package ([\w.]+);', re.M)
IMPORT = re.compile(r'^import (static )?([\w.$*]+);[ \t]*\n', re.M)
OPAQUE = re.compile(r'//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'', re.S)
METHOD = re.compile(r'(' + IDENTIFIER + r')\s*\((?:[^()]|\([^()]*\))*\)\s*(?:throws\s+[\w.,$\s]+)?$')


def masked(text):
    """Blank comments and literals, keeping source offsets and line breaks."""
    return OPAQUE.sub(lambda m: re.sub(r'[^\n]', ' ', m[0]), text)


def identifiers(text):
    return set(re.findall(IDENTIFIER, masked(text)))


def imports(text):
    return list(IMPORT.finditer(masked(text)))


def drop_import(text, imp):
    start, end = imp.span()
    if text[start - 2:start] == '\n\n' and text[end:end + 1] == '\n':
        end += 1
    return text[:start] + text[end:]


def import_order(static, name):
    return (2 if static else int(name.startswith(('java.', 'javax.'))), name)


def add_import(text, static, name):
    existing = imports(text)
    for imp in existing:
        if bool(imp[1]) != static:
            continue
        if imp[2] == name or imp[2] == name.rsplit('.', 1)[0] + '.*':
            return text
        if not static and imp[2].rsplit('.', 1)[-1] == name.rsplit('.', 1)[-1]:
            raise ValueError(f'conflicting imports: {imp[2]} and {name}')
    line = ('import static ' if static else 'import ') + name + ';\n'
    order = import_order(static, name)
    group = [imp for imp in existing if import_order(bool(imp[1]), imp[2])[0] == order[0]]
    if group:
        later = next((imp for imp in group if imp[2] > name), None)
        at = later.start() if later else group[-1].end()
    elif existing:
        later = next((imp for imp in existing if import_order(bool(imp[1]), imp[2]) > order), None)
        at = later.start() if later else existing[-1].end()
        line = line + '\n' if later else '\n' + line
    else:
        at = PACKAGE.search(masked(text)).end()
        line = '\n\n' + line.rstrip('\n')
    return text[:at] + line + text[at:]


def member_methods(text, owner):
    """Find the method bodies directly inside the named top-level class."""
    code = masked(text)
    outer = re.search(r'\bclass\s+' + re.escape(owner) + r'\b[^{};]*\{', code)
    if not outer:
        raise ValueError(f'class {owner} not found')
    depth, parens = 1, 0
    start = outer.end()
    methods = []
    for token in re.finditer(r'[{}();]', code[start:]):
        at = outer.end() + token.start()
        if token[0] == '{' and not parens:
            if depth == 1:
                header = code[start:at].strip()
                method = METHOD.search(header)
            depth += 1
        elif token[0] == '}' and not parens:
            depth -= 1
            if depth == 0:
                return methods, at
            if depth == 1:
                prefix = header[:method.start()] if method else ''
                if method and '=' not in re.sub(r'\([^()]*\)', '', prefix):
                    first = start + len(text[start:at]) - len(text[start:at].lstrip())
                    first = text.rfind('\n', start, first) + 1 if '\n' in text[start:first] else first
                    end = code.find('\n', at)
                    end = end if end != -1 and not code[at + 1:end].strip() else at + 1
                    methods.append((method[1], prefix, first, end))
                start = at + 1
        elif token[0] == '(':
            parens += 1
        elif token[0] == ')':
            parens -= 1
        elif depth == 1 and not parens and token[0] == ';':
            start = at + 1
    raise ValueError(f'unclosed class {owner}')


class MethodMove:
    def __init__(self, source, target, names, after, extra_imports):
        self.source, self.target = (name if name.startswith(ROOT + '.') else ROOT + '.' + name for name in (source, target))
        self.source_name = self.source.rsplit('.', 1)[-1]
        self.target_name = self.target.rsplit('.', 1)[-1]
        self.source_path, self.target_path = (JAVA + name.replace('.', '/') + '.java' for name in (self.source, self.target))
        self.names = set(names)
        self.after = after
        self.extra_imports = extra_imports
        names_pattern = '|'.join(re.escape(name) for name in sorted(self.names))
        self.references = re.compile(
            r'(?<![\w$.])(' + re.escape(self.source) + '|' + re.escape(self.source_name) + r')'
            r'\s*(?:\.\s*(?:<[^;{}]+>\s*)?(' + names_pattern + r')\s*\(|::\s*(?:<[^;{}]+>\s*)?(' + names_pattern + r')(?![\w$]))'
        )
        self.unqualified = re.compile(r'(?<![\w$])(?<!\.)(' + names_pattern + r')\s*\(')

    def update_references(self, text):
        code = masked(text)
        package = PACKAGE.search(code)[1]
        existing = imports(text)
        normal = {imp[2] for imp in existing if not imp[1]}
        source_package = self.source.rsplit('.', 1)[0]
        target_package = self.target.rsplit('.', 1)[0]
        visible = package == source_package or self.source in normal or source_package + '.*' in normal
        conflict = any(name != self.target and name.rsplit('.', 1)[-1] == self.target_name for name in normal)
        edits = []
        add_target = False
        for match in self.references.finditer(code):
            if match[1] == self.source_name and not visible:
                continue
            qualified = match[1] == self.source or conflict
            edits.append((*match.span(1), self.target if qualified else self.target_name))
            add_target |= not qualified and package != target_package
        static_imports = {}
        for imp in existing:
            owner, _, name = imp[2].rpartition('.')
            if not imp[1] or owner != self.source:
                continue
            if name == '*':
                raise ValueError(f'use explicit static imports from {self.source} before moving the methods')
            if name in self.names:
                static_imports[imp[2]] = self.target + '.' + name
        if not edits and not static_imports:
            return text
        for start, end, value in sorted(edits, reverse=True):
            text = text[:start] + value + text[end:]
        if add_target:
            text = add_import(text, False, self.target)
        for name in static_imports.values():
            text = add_import(text, True, name)
        remaining = identifiers(IMPORT.sub('', masked(text)))
        for imp in reversed(imports(text)):
            if imp[2] in static_imports or (not imp[1] and imp[2] == self.source and self.source_name not in remaining):
                text = drop_import(text, imp)
        return text

    def __call__(self, files):
        if self.source_path not in files or self.target_path not in files:
            raise ValueError('both classes must exist in the common sources and in each version')
        source = '\n'.join(files[self.source_path]) + '\n'
        target = '\n'.join(files[self.target_path]) + '\n'
        methods, _ = member_methods(source, self.source_name)
        selected = [method for method in methods if method[0] in self.names]
        missing = self.names - {method[0] for method in selected}
        if missing:
            raise ValueError(f'{self.source_name}: missing methods: {", ".join(sorted(missing))}')
        if any(not {'public', 'static'} <= identifiers(prefix) for _, prefix, _, _ in selected):
            raise ValueError('only public static methods can be moved')
        anchors, closing = member_methods(target, self.target_name)
        if self.names & {method[0] for method in anchors}:
            raise ValueError(f'{self.target_name} already declares one of the selected names')
        if self.after:
            positions = [end for name, _, _, end in anchors if name == self.after]
            if len(positions) != 1:
                raise ValueError(f'{self.target_name}: expected one insertion point after {self.after}')
            at = positions[0]
        else:
            at = len(target[:closing].rstrip())
        blocks = [source[start:end] for _, _, start, end in selected]
        removed = source
        for _, _, start, end in reversed(selected):
            next_code = end
            while removed[next_code:next_code + 1] in (' ', '\t', '\n'):
                next_code += 1
            first_line = removed.rfind('\n', end, next_code)
            removed = removed[:start] + removed[first_line + 1 if first_line != -1 else end:]
        unqualified_calls = set(self.unqualified.findall(re.sub(r'\.\s*', '.', masked(removed))))
        target = target[:at] + '\n\n' + '\n\n'.join(blocks) + target[at:]
        used = identifiers('\n'.join(blocks))
        remaining = identifiers(IMPORT.sub('', masked(removed)))
        for imp in reversed(imports(source)):
            name = imp[2].rsplit('.', 1)[-1]
            if name in used:
                target = add_import(target, bool(imp[1]), imp[2])
                if name not in remaining:
                    removed = drop_import(removed, imp)
        for name in sorted(unqualified_calls):
            removed = add_import(removed, True, self.target + '.' + name)
        for name in self.extra_imports:
            if name.rsplit('.', 1)[-1] in used:
                target = add_import(target, False, name)
        output = dict(files)
        output[self.source_path] = compose.split(removed)
        output[self.target_path] = compose.split(target)
        for file, lines in output.items():
            if file.startswith(JAVA) and file.endswith('.java') and self.source_name in '\n'.join(lines):
                output[file] = compose.split(self.update_references('\n'.join(lines) + '\n'))
        return output


def plan(workspace, stage, transform):
    """Rebase each group on the moved sources and verify its result for every target."""
    for folder in ('common', 'patches'):
        if (workspace / folder).exists():
            shutil.copytree(workspace / folder, stage / folder)
    for file in ('dev/compose.py', 'contexts.txt'):  # compose.py finds its workspace above dev/.
        if (workspace / file).exists():
            (stage / file).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(workspace / file, stage / file)
    spec = importlib.util.spec_from_file_location('staged_compose', stage / 'dev' / 'compose.py')
    staged = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(staged)
    changes = {}

    def record(path, lines):
        relative = path.relative_to(stage)
        before = path.read_bytes() if path.exists() else None
        after = compose.encode(lines, before) if lines is not None else None
        if before == after:
            return
        if after is None:
            path.unlink()
        else:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(after)
        changes[relative] = before, after

    common = compose.common_files()
    for file, lines in transform(common).items():
        if lines != common[file]:
            record(stage / 'common' / file, lines)

    groups = compose.groups()
    for index, group in enumerate(groups):
        targets = compose.targets(group)
        if not targets:
            continue
        version = targets[0]
        next_group = groups[index + 1] if index + 1 < len(groups) else None
        original_before = compose.compose(version, until=group)
        original_after = compose.compose(version, until=next_group)
        before = staged.compose(version, until=group)
        after = transform(original_after)
        entries = staged.group_files(group)
        rename_sources = {}
        for file, path in entries.items():
            if file.startswith(JAVA) and file.endswith('.java') and path.endswith('.patch'):
                old = compose.header(compose.lines(path)).get('from')
                if old:
                    rename_sources[file] = old
        for file in sorted(set(before) | set(after)):
            if not file.startswith(JAVA) or not file.endswith('.java') or file in rename_sources.values():
                continue
            old = rename_sources.get(file, file)
            if before.get(old) == original_before.get(old) and after.get(file) == original_after.get(file):
                continue
            path = Path(entries.get(file, str(stage / 'patches' / group / (file + '.patch'))))
            if not path.name.endswith('.patch'):
                record(path, after[file])
                continue
            left, right = before.get(old), after.get(file)
            if left is None and right is None:
                continue
            diff = compose.unified(left, right, file)
            if old != file:
                if diff:
                    diff[0] = '--- a/' + old
                diff = ['rename from ' + old, 'rename to ' + file] + diff
            record(path, diff or None)
        for version in targets:
            expected = after if version == targets[0] else transform(compose.compose(version, until=next_group))
            actual = staged.compose(version, until=next_group)
            if actual != expected:
                differing = sorted(file for file in set(actual) | set(expected) if actual.get(file) != expected.get(file))
                raise ValueError(f'{group} cannot apply this move to {version}: {", ".join(differing)}')
    return changes, {version: staged.compose(version) for version in compose.versions()}


def write_file(path, data):
    if data is None:
        path.unlink(missing_ok=True)
    else:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(data)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', help='source class, relative to the mod package')
    parser.add_argument('target', help='destination class, relative to the mod package')
    parser.add_argument('methods', nargs='+', help='method names, including all overloads with each name')
    placement = parser.add_mutually_exclusive_group(required=True)
    placement.add_argument('--after', metavar='METHOD', help='insert after the named destination method')
    placement.add_argument('--at-end', action='store_true', help='insert at the end of the destination class')
    parser.add_argument('--import', dest='extra_imports', action='append', default=[], metavar='CLASS',
                        help='explicit dependency previously supplied by a wildcard import')
    parser.add_argument('--check', action='store_true', help='show what would change without writing')
    args = parser.parse_args()
    move = MethodMove(args.source, args.target, args.methods, args.after, args.extra_imports)
    if move.source == move.target:
        parser.error('source and destination must be different classes')
    workspace = Path(compose.ws)
    try:
        with tempfile.TemporaryDirectory(prefix='patchmove-') as temporary:
            changes, versions = plan(workspace, Path(temporary), move)
        with contextlib.redirect_stdout(io.StringIO()):
            for version, files in versions.items():
                compose.run(version, check=True, files=files)
        for relative, (before, _) in changes.items():
            path = workspace / relative
            if (path.read_bytes() if path.exists() else None) != before:
                raise ValueError(f'{relative} changed while planning the move')
        applied = []
        try:
            for relative, (before, after) in changes.items():
                print(f'{"would " if args.check else ""}{"write" if after is not None else "delete"} {relative.as_posix()}')
                if not args.check:
                    path = workspace / relative
                    applied.append((path, before))
                    write_file(path, after)
        except OSError:
            for path, before in reversed(applied):
                if (path.read_bytes() if path.exists() else None) != before:
                    write_file(path, before)
            raise
        for version, files in versions.items():
            compose.run(version, check=args.check, files=files)
    except (OSError, ValueError) as error:
        raise SystemExit(str(error)) from None


if __name__ == '__main__':
    main()

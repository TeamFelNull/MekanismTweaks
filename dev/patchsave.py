"""Save the edits of composed files as a patch group (git's unified diff, as IdeaPatchGroups reads it).

usage: python -I dev/patchsave.py <workspace> <group> <version> [--delete] <file>...

A file is its path in a version's project, as src/main/java/dev/.../X.java or build.gradle.kts. Each file of
the version's project (compose.version_dir) is taken as the group's result: the patch is the diff from the file composed with the groups
before <group> (compose.py), or from /dev/null when the common files and no earlier group make it. A file the group puts
as it is (not a patch) is written over instead; a file the group's excludes.txt leaves out gets a ! line there to keep it. With --delete, the group deletes the files. When groups after <group>
change the file in <version> too, the edits since the last composition go to <group> if they come through those groups as they are. Renames are written by hand. With the group common, the files are written to (or, with
--delete, deleted from) common/, when no group changes them in <version>.

After Java files, it keeps the version's Mixin JSON listing its Mixin classes and saves the JSON too (mixinjson.py).
"""
import os
import sys

ws, group, version = sys.argv[1], sys.argv[2], sys.argv[3]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))  # -I leaves out the script's folder.
import compose  # noqa: E402

args = sys.argv[4:]
delete = '--delete' in args
no_json = '--no-json' in args  # From mixinjson.py, which calls back to save the JSON itself.
files = [a for a in args if a not in ('--delete', '--no-json')]

groups = compose.groups()
if group == 'common':  # The version's file is the common one when no group changes it there.
    for f in files:
        for g in groups:
            if version in compose.targets(g) and f in compose.group_files(g):
                raise SystemExit(f'{g} changes {f} in {version}; save to a group, or edit a version {g} does not change')
        path = os.path.join(compose.COMMON, f)
        if delete:
            os.remove(path)
        else:
            os.makedirs(os.path.dirname(path), exist_ok=True)
            with open(os.path.join(compose.version_dir(version), f), 'rb') as r, open(path, 'wb') as w:
                w.write(r.read())
        print(f'{f}: {"deleted from" if delete else "saved to"} common')
elif group not in groups:
    raise SystemExit(f'no group {group} (make patches/{group}/targets.txt first)')
elif version not in compose.targets(group):
    raise SystemExit(f'{version} is not a target of {group}')
def group_result(f, later):
    """
    What the group must make of f for the later groups to make the version's file: the edits since the last composition, put on the group's
    result. Only edits on lines the later groups leave alone come through them as they are.
    """
    made = compose.compose(version, until=groups[groups.index(group) + 1])[f]
    edits = compose.unified(compose.compose(version)[f], compose.lines(os.path.join(compose.version_dir(version), f)), f)
    result = compose.apply(made, edits)[0] if edits else made
    check = result
    for g in later:
        with open(compose.group_files(g)[f], encoding='utf-8') as r:
            check = compose.apply(check, compose.split(r.read()))[0]
    if check != compose.lines(os.path.join(compose.version_dir(version), f)):
        raise SystemExit(f'{f}: {", ".join(later)} also change it in {version}, on the edited lines; save there')
    return result


for f in files if group != 'common' else []:
    later = [g for g in groups[groups.index(group) + 1:] if version in compose.targets(g) and f in compose.group_files(g)]
    if later and delete:
        raise SystemExit(f'{later[0]} also changes {f} in {version}')
    before = compose.compose(version, until=group).get(f)
    result = group_result(f, later) if later else None  # The group's result, when later groups change the file too.
    if not delete and compose.excluded(compose.excludes(group), f):  # Saving a file the group leaves out keeps it.
        with open(os.path.join(compose.PATCHES, group, compose.EXCLUDES), 'a', encoding='utf-8', newline='\n') as w:
            w.write('!' + f + '\n')
        print(f'{f}: kept in {compose.EXCLUDES}')
    own = os.path.join(compose.PATCHES, group, f)  # A file the group puts as it is.
    out = own + '.patch'
    edited_path = os.path.join(compose.version_dir(version), f)
    if os.path.exists(own) and not delete:
        if result is not None:
            with open(own, 'w', encoding='utf-8', newline='\n') as w:
                w.write('\n'.join(result) + '\n')
        else:
            with open(edited_path, 'rb') as r, open(own, 'wb') as w:
                w.write(r.read())
        print(f'{f}: put')
        continue
    if isinstance(before, bytes):
        raise SystemExit(f'{f} is not a text; put it in patches/{group}/{f} as it is')
    if delete:
        if os.path.exists(own):
            os.remove(own)
            print(f'{f}: no longer put')
            continue
        if before is None:
            if not os.path.exists(out):
                raise SystemExit(f'{f} is not there to delete')
            os.remove(out)  # Only this group added it: it adds it no more.
            print(f'{f}: no longer added')
            continue
        diff = compose.unified(before, None, f)
    else:
        diff = compose.unified(before, result if result is not None else compose.lines(edited_path), f)
    if not diff:
        if os.path.exists(out):
            os.remove(out)
        print(f'{f}: no change')
        continue
    os.makedirs(os.path.dirname(out), exist_ok=True)
    with open(out, 'w', encoding='utf-8', newline='\n') as w:
        w.write('\n'.join(diff) + '\n')
    print(f'{f}: {"deleted" if delete else "added" if before is None else "changed"}')

if not no_json and any(f.startswith('src/main/java/') for f in files):  # An added or deleted Mixin changes the JSON's list.
    import mixinjson
    mixinjson.sync(version, group)

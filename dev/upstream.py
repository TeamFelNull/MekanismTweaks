"""Check Mekanism CE and Mekanism CE Unofficial for new releases, and move the pinned versions to them.

python -I dev/upstream.py [--write]

Mekanism CE (both Minecraft versions) comes from the GitHub releases of Thorfusion/Mekanism-Community-Edition, named <Minecraft>-<version>;
its tag is the commit of the reference source. Mekanism CE Unofficial comes from CurseForge (project 840735, through cfwidget), one jar
of all modules; its reference source is the newest commit of sddsd2332/Mekanism-CE-Unofficial-1.12.2 up to the upload whose
gradle.properties has that mod_version. Without --write it shows the pinned and the latest versions and the upstream commits between
them; with --write it rewrites the pins in the patch groups (compose and a Gradle sync then bring them to the versions).
GITHUB_TOKEN, if set, is sent to GitHub's API.
"""

import argparse, base64, json, os, re, sys, urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent  # The workspace, above dev/.
CE_REPOSITORY = 'Thorfusion/Mekanism-Community-Edition'
CEU_REPOSITORY = 'sddsd2332/Mekanism-CE-Unofficial-1.12.2'
CEU_PROJECT = 840735
CEU_JAR = re.compile(r'Mekanism-CE-Unofficial-All-([\d.]+)\.jar')

# Each pin: the files holding it, a pattern whose group 1 is the version, and one whose group 1 is the source revision (with the version in a comment).
CE_PINS = {
    '1.12.2': (('patches/1.12.2-CE/build.gradle.patch',), r"mekanism\.ce:\w+:([\d.]+)", r"mekanismSourceRevision = '(\w+)' // [\d.]+"),
    '1.7.10': (('patches/1.7.10-CE/dependencies.gradle.patch', 'patches/1.7.10-CE/build.gradle.kts.patch'), r'mekanism\.ce:\w+:([\d.]+)',
               r'mekanismSourceRevision"\] = "(\w+)" // [\d.]+'),
}
CEU_FILE = 'patches/1.12.2-CEu/build.gradle.patch'
CEU_DEPENDENCY = re.compile(r"curse\.maven:mekanism-ce-unofficial-840735:(\d+)'\)\) // ([\d.]+)")
CEU_REVISION = re.compile(r"mekanismSourceRevision = '(\w+)' // ([\d.]+)")


def fetch(url):
    request = urllib.request.Request(url, headers={'User-Agent': 'upstream-check', 'Accept': 'application/vnd.github+json'})
    token = os.environ.get('GITHUB_TOKEN')
    if token and url.startswith('https://api.github.com/'): request.add_header('Authorization', 'Bearer ' + token)
    with urllib.request.urlopen(request, timeout=30) as response:
        return json.load(response)


def github(repository, path):
    return fetch(f'https://api.github.com/repos/{repository}/{path}')


def tag_commit(repository, tag):
    target = github(repository, f'git/ref/tags/{tag}')['object']
    while target['type'] == 'tag':  # An annotated tag points at its tag object first.
        target = github(repository, f'git/tags/{target["sha"]}')['object']
    return target['sha']


def between(repository, old, new):
    """The first line of each commit after old up to new, oldest first."""
    if old == new: return []
    commits = github(repository, f'compare/{old}...{new}')['commits']
    return [f'{c["sha"][:8]} {c["commit"]["author"]["date"][:10]} {c["commit"]["message"].splitlines()[0]}' for c in commits]


def latest_ce():
    latest = {}
    for release in github(CE_REPOSITORY, 'releases?per_page=30'):
        if release['draft'] or release['prerelease']: continue
        minecraft, _, version = release['name'].partition('-')
        if minecraft in CE_PINS and minecraft not in latest: latest[minecraft] = (version, release['tag_name'])
    return {minecraft: (version, tag_commit(CE_REPOSITORY, tag)) for minecraft, (version, tag) in latest.items()}


def latest_ceu():
    for file in fetch(f'https://api.cfwidget.com/{CEU_PROJECT}')['files']:  # Newest first.
        match = CEU_JAR.fullmatch(file['display'])
        if not match: continue
        version = match.group(1)
        for commit in github(CEU_REPOSITORY, f'commits?path=gradle.properties&until={file["uploaded_at"]}&per_page=30'):
            content = base64.b64decode(github(CEU_REPOSITORY, f'contents/gradle.properties?ref={commit["sha"]}')['content']).decode('utf-8')
            if re.search(r'^mod_version\s*=\s*' + re.escape(version) + r'\s*$', content, re.M): return version, file['id'], commit['sha']
        sys.exit(f'No commit of {CEU_REPOSITORY} up to {file["uploaded_at"]} has mod_version {version}')
    sys.exit(f'No jar named like {CEU_JAR.pattern} on CurseForge project {CEU_PROJECT}')


def read(path):
    return (ROOT / path).read_text(encoding='utf-8')


def write(path, text):
    with open(ROOT / path, 'w', encoding='utf-8', newline='\n') as w:
        w.write(text)


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument('--write', action='store_true', help='rewrite the pins to the latest releases')
    args = parser.parse_args()
    changed = []

    for minecraft, (version, revision) in sorted(latest_ce().items()):
        files, version_pattern, revision_pattern = CE_PINS[minecraft]
        texts = {path: read(path) for path in files}
        pinned = {m for text in texts.values() for m in re.findall(version_pattern, text)}
        old_revision = next(m.group(1) for text in texts.values() for m in [re.search(revision_pattern, text)] if m)
        if len(pinned) != 1: sys.exit(f'Mekanism CE {minecraft}: the pins disagree: {", ".join(sorted(pinned))}')
        old = pinned.pop()
        print(f'Mekanism CE {minecraft}: pinned {old} ({old_revision[:8]}), latest {version} ({revision[:8]})')
        if old == version and old_revision == revision: continue
        for line in between(CE_REPOSITORY, old_revision, revision): print('  ' + line)
        changed.append(f'Mekanism CE {minecraft}')
        if args.write:
            for path, text in texts.items():
                text = re.sub(version_pattern, lambda m: m.group(0).replace(m.group(1), version), text)
                text = re.sub(revision_pattern, lambda m: m.group(0).replace(m.group(1), revision).replace('// ' + old, '// ' + version), text)
                write(path, text)

    version, file_id, revision = latest_ceu()
    text = read(CEU_FILE)
    dependency, source = CEU_DEPENDENCY.search(text), CEU_REVISION.search(text)
    print(f'Mekanism CE Unofficial: pinned {dependency.group(2)} (file {dependency.group(1)}, {source.group(1)[:8]}), latest {version} (file {file_id}, {revision[:8]})')
    if dependency.group(1) != str(file_id) or source.group(1) != revision:
        for line in between(CEU_REPOSITORY, source.group(1), revision): print('  ' + line)
        changed.append('Mekanism CE Unofficial')
        if args.write:
            text = text.replace(dependency.group(0), f"curse.maven:mekanism-ce-unofficial-840735:{file_id}')) // {version}")
            text = text.replace(source.group(0), f"mekanismSourceRevision = '{revision}' // {version}")
            write(CEU_FILE, text)

    if not changed: print('Everything is on the latest release.')
    elif args.write: print(f'Rewrote {", ".join(changed)}; run dev/compose.py, then sync Gradle and build the CE and CEu versions.')
    else: print(f'Newer: {", ".join(changed)} (--write moves the pins)')


if __name__ == '__main__':
    main()

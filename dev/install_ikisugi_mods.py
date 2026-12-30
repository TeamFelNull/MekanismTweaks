"""Extract local Ikisugi mods into one or all 1.12.2 development run folders."""
import argparse
import getpass
import hashlib
import shutil
import subprocess
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ARCHIVE = ROOT / 'libs' / 'ikisugi_mods.7z'
VARIANTS = ('v9', 'CE', 'CEu')
SEVEN_ZIP = Path(r'C:\Program Files\7-Zip\7z.exe')


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--variant', choices=(*VARIANTS, 'all'), default='all')
    return parser.parse_args()


def sha256(path):
    digest = hashlib.sha256()
    with open(path, 'rb') as source:
        for block in iter(lambda: source.read(1024 * 1024), b''):
            digest.update(block)
    return digest.digest()


def seven_zip():
    executable = shutil.which('7z') or shutil.which('7zz')
    if executable:
        return executable
    if SEVEN_ZIP.is_file():
        return str(SEVEN_ZIP)
    raise SystemExit('7-Zip was not found.')


def extract(executable, password, destination):
    result = subprocess.run(
        [executable, 'x', '-y', f'-o{destination}', str(ARCHIVE)],
        input=password + '\n',
        text=True,
        encoding='utf-8',
        errors='replace',
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        timeout=120,
    )
    if result.returncode:
        raise SystemExit('Could not extract the archive. Check the password and try again.')
    jars = sorted(path for path in destination.rglob('*') if path.is_file() and path.suffix.lower() == '.jar')
    if not jars:
        raise SystemExit('The archive contains no jar files.')
    if len({jar.name for jar in jars}) != len(jars):
        raise SystemExit('The archive contains different jars with the same filename.')
    return jars


def install(jars, variants):
    targets = {variant: ROOT / 'versions' / '1.12.2' / variant / 'run' / 'mods' for variant in variants}
    conflicts = []
    for variant, target in targets.items():
        for jar in jars:
            existing = target / jar.name
            if existing.is_file() and sha256(existing) != sha256(jar):
                conflicts.append(f'{variant}: {existing}')
    if conflicts:
        raise SystemExit('Different jars with the same names already exist:\n  ' + '\n  '.join(conflicts))

    for variant, target in targets.items():
        target.mkdir(parents=True, exist_ok=True)
        for jar in jars:
            existing = target / jar.name
            if not existing.is_file():
                shutil.copy2(jar, existing)
        print(f'{variant}: {target}')
    print(f'Installed {len(jars)} jar(s). Temporary extracted files were removed.')


def main():
    args = parse_args()
    if not ARCHIVE.is_file():
        raise SystemExit(f'Missing archive: {ARCHIVE}')
    variants = VARIANTS if args.variant == 'all' else (args.variant,)
    password = getpass.getpass('Ikisugi mods archive password: ')
    with tempfile.TemporaryDirectory(prefix='mekanismtweaks-ikisugi-') as temporary:
        jars = extract(seven_zip(), password, Path(temporary))
        install(jars, variants)


if __name__ == '__main__':
    main()

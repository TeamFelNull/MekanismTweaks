"""Run a version's out-of-game tests: python -I dev/devtest.py <version> [<test>...] [--classpath <path>]...

The tests are Java classes with a main in dev/test/<line>/ (1.12.2 or 1.7.10, as the version's name begins) and in the
version's own folder (as 1.12.2-CE), or in that alone for 1.12.2-CEu, whose machines are others; each a file, run
without the game and its Mixins against the version's compiled classes and runtime classpath as mixinCheck last wrote them
(build/tmp/mixinverify: compile the version first). A test with the line "// devtest: with Mixins" runs instead through
MixinVerify (built by mixinCheck), whose class loader applies the version's Mixins to every class as the game does, so the
machines behave as in the game with the mod. A test prints a line a check, "ok   ..." or "FAIL ...", and exits 1 when
one fails. A class without main helps the tests and is compiled with them. A test marked "// devtest: benchmark" runs only
when named, and one marked "// devtest: not 1.7.10-v7" is left out of that version.
One marked "// devtest: without enchant | misc | enchant misc" runs again without the Mixins of those categories. Exits 1 when a test fails or does not compile.
"""
import argparse
import glob
import os
import re
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor

DEV = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(DEV)
sys.path.insert(0, DEV)  # -I leaves out the script's folder.
import compose  # noqa: E402
PARALLEL = 3  # Tests run at once, each a game's worth of memory.
WITHOUT = '// devtest: without '  # And again without those of each of the categories between the bars.
MIXINS = '// devtest: with Mixins'  # A test with this line runs with the version's Mixins applied.


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('version')
    parser.add_argument('names', nargs='*')
    parser.add_argument('--classpath', action='append', default=[])
    args = parser.parse_args()
    version, names = args.version, args.names
    folders = [version] if version == '1.12.2-CEu' else ['1.12.2' if version.startswith('1.12.2') else '1.7.10', version]
    build = os.path.join(compose.version_dir(version), 'build')
    written = os.path.join(build, 'tmp', 'mixinverify')
    if not os.path.isfile(os.path.join(written, 'java.txt')):
        sys.exit(f'{version}: no classpath from mixinCheck; compile the version first')
    with open(os.path.join(written, 'classpath.txt'), encoding='utf-8') as f:
        classpath = [entry for entry in f.read().splitlines() if entry]
    classpath.extend(os.path.abspath(path) for path in args.classpath)
    with open(os.path.join(written, 'java.txt'), encoding='utf-8') as f:
        java = f.read().strip()
    stubs = os.path.join(compose.version_dir(version), 'libs', 'compile-api-stubs.jar')
    if os.path.isfile(stubs):  # The optional mods' interfaces Mekanism implements, which FML strips in the game when they are not there.
        classpath.append(stubs)

    sources = sorted(source for folder in folders for source in glob.glob(os.path.join(DEV, 'test', folder, '*.java')))
    sources = [source for source in sources if f'// devtest: not {version}\n' not in open(source, encoding='utf-8').read()]
    helpers = [source for source in sources if 'static void main(' not in open(source, encoding='utf-8').read()]  # Compiled with the tests, run by none.
    if names:
        sources = [source for source in sources if os.path.splitext(os.path.basename(source))[0] in names]
    else:
        sources = [source for source in sources if '// devtest: benchmark' not in open(source, encoding='utf-8').read()]
    sources = [source for source in sources if source not in helpers]
    if not sources:
        sys.exit(f'{version}: no tests in dev/test/{" or ".join(folders)}' + (f' named {" ".join(names)}' if names else ''))
    classes = os.path.join(build, 'devtest')
    os.makedirs(classes, exist_ok=True)
    compiled = subprocess.run([os.path.join(java, 'bin', 'javac'), '-nowarn', '-XDignore.symbol.file', '-encoding', 'UTF-8',
                               '-cp', os.pathsep.join(classpath), '-d', classes] + sources + helpers,
                              stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors='replace')  # javac writes in the system's encoding.
    if compiled.returncode != 0:
        print(compiled.stdout)
        sys.exit(f'{version}: the tests do not compile')

    verifier = os.path.join(build, 'mixinverify', 'classes')
    configs = sorted(c for c in glob.glob(os.path.join(build, 'resources', 'main', '*.json')) if 'mixins' in os.path.basename(c) and not c.endswith('refmap.json'))

    runs = []  # Each test, and again without the categories it says.
    for source in sources:
        with open(source, encoding='utf-8') as f:
            text = f.read()
        without = re.findall(re.escape(WITHOUT) + '(.*)', text)
        runs += [(source, MIXINS in text, categories.split()) for categories in ['', *(without[0].split('|') if without else [])]]

    def run_test(run):
        source, mixins, without = run
        name = os.path.splitext(os.path.basename(source))[0]
        if mixins:  # Through MixinVerify, which applies the version's Mixins as the game does while the test runs.
            command = ['-noverify', '-cp', os.pathsep.join([verifier, classes] + classpath), 'mixinverify.MixinVerify', '--run', name] + [
                c for c in configs if not any(f'.{category}.mixins.' in os.path.basename(c) for category in without)]  # Unverified, as the empty interfaces standing for optional mods' APIs do not pass where code that does not run uses them.
        else:
            command = ['-cp', os.pathsep.join([classes] + classpath), name]
        name += ''.join(f'-{category}' for category in without)
        folder = os.path.join(build, 'logs', 'devtest', name)  # Minecraft's log4j writes to logs in the working folder.
        os.makedirs(folder, exist_ok=True)
        return name, subprocess.run([os.path.join(java, 'bin', 'java')] + command,
                                    cwd=folder, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors='replace')

    failed = []
    for name, run in ThreadPoolExecutor(PARALLEL).map(run_test, runs):
        results = [out for out in run.stdout.splitlines() if out.startswith(('ok   ', 'FAIL '))]
        for result in results:
            print(f'{version} {name}: {result}', flush=True)
        if run.returncode != 0:
            failed.append(name)
            if not results or all(result.startswith('ok') for result in results):
                print('\n'.join(run.stdout.splitlines()[-30:]))  # Ended before its checks: show why.
    print(f'{version}: {len(runs) - len(failed)} of {len(runs)} tests passed' + (f'; failed: {" ".join(failed)}' if failed else ''))
    sys.exit(1 if failed else 0)


if __name__ == '__main__':
    main()

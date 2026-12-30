"""Apply a version's Mixins with its own Mixin library and check every handler went in: python -I dev/mixinverify.py <version> <classpath-file> <java-home>.

Run by the Gradle task mixinCheck after compiling (compose.gradle), with the version's runtime classpath (one entry a line in
<classpath-file>) and the Java its mod is built with. Compiles MixinVerify.java against that classpath (with the ASM package
Mixin there uses) and runs it, which applies every mixin of the configs (one a category), plugin left out, to its target classes as Mixin does at
run time, and writes build/mixinverify/report.json: for each handler, the target methods it went into and the line of each
call. Each class Mixin wrote is then checked as the JVM's verifier would (MixinVerify). Fails if Mixin fails on a class, a
handler goes in nowhere, or a class would not pass the JVM's verifier. Targets not on the classpath (optional mods only some
versions add), and methods whose check needs a class not on it, are listed without failing.
"""
import glob
import json
import os
import subprocess
import sys
import zipfile

DEV = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(DEV)  # The workspace, above dev/.
sys.path.insert(0, DEV)  # -I leaves out the script's folder.
import compose  # noqa: E402


def mixin_jar(classpath):
    for entry in classpath:
        if entry.endswith('.jar') and os.path.isfile(entry):
            try:
                with zipfile.ZipFile(entry) as z:
                    if 'org/spongepowered/asm/service/IMixinService.class' in z.NameToInfo:
                        return entry
            except (zipfile.BadZipFile, OSError):
                pass
    sys.exit('Mixin is not on the runtime classpath')


def adapt(text, jar):
    """The source as the version's Mixin takes it: its ASM package, and the service methods only some Mixins have (a line
    commented out with //<Type> is kept when org.spongepowered.asm.service.<Type> is there)."""
    with zipfile.ZipFile(jar) as z:
        names = z.NameToInfo
        moved = b'org/spongepowered/asm/lib/tree/ClassNode' in z.read('org/spongepowered/asm/service/IClassBytecodeProvider.class')
    text = text.replace('org.objectweb.asm', 'org.spongepowered.asm.lib') if moved else text
    lines = []
    for line in text.split('\n'):
        stripped = line.lstrip()
        if stripped.startswith('//I') and ' ' in stripped:
            kind, rest = stripped[2:].split(' ', 1)
            if f'org/spongepowered/asm/service/{kind}.class' in names:
                line = line[:len(line) - len(stripped)] + rest
        lines.append(line)
    return '\n'.join(lines)


def main():
    version, classpath_file, java_home = sys.argv[1], sys.argv[2], sys.argv[3]
    project = compose.version_dir(version)
    with open(classpath_file, encoding='utf-8') as f:
        classpath = [line.strip() for line in f if line.strip()]
    out = os.path.join(project, 'build', 'mixinverify')
    src, classes = os.path.join(out, 'src', 'mixinverify'), os.path.join(out, 'classes')
    os.makedirs(src, exist_ok=True)
    os.makedirs(classes, exist_ok=True)
    with open(os.path.join(DEV, 'MixinVerify.java'), encoding='utf-8') as f:
        text = adapt(f.read(), mixin_jar(classpath))
    with open(os.path.join(src, 'MixinVerify.java'), 'w', encoding='utf-8') as f:
        f.write(text)

    exe = '.exe' if os.name == 'nt' else ''
    cp = os.pathsep.join(classpath)
    javac = subprocess.run([os.path.join(java_home, 'bin', 'javac' + exe), '-J-Duser.language=en', '-nowarn', '-encoding', 'UTF-8',
                            '-d', classes, '-cp', cp, os.path.join(src, 'MixinVerify.java')], capture_output=True, text=True, errors='replace')
    if javac.returncode:
        print(javac.stdout + javac.stderr)
        sys.exit(f'{version}: MixinVerify.java did not compile')

    configs = [c for c in glob.glob(os.path.join(project, 'build', 'resources', 'main', '*.json')) if 'mixins' in os.path.basename(c)
               and not c.endswith('refmap.json')]
    if not configs:
        sys.exit(f'{version}: no Mixin config in build/resources/main')
    report = os.path.join(out, 'report.json')
    run = subprocess.run([os.path.join(java_home, 'bin', 'java' + exe), '-cp', classes + os.pathsep + cp, 'mixinverify.MixinVerify',
                          os.path.join(project, 'build', 'classes', 'java', 'main'), report, *sorted(configs)],
                         capture_output=True, text=True, errors='replace')
    if not os.path.isfile(report):
        print(run.stdout[-4000:], run.stderr[-4000:], sep='\n')
        sys.exit(f'{version}: MixinVerify wrote no report (exit {run.returncode})')
    with open(report, encoding='utf-8') as f:
        result = json.load(f)

    failed = False
    for target, error in result['errors'].items():
        print(f'{version}: Mixin failed on {target}: {error}')
        failed = True
    for target, methods in result['invalid'].items():
        for method in methods:
            print(f'{version}: the JVM would reject {target}.{method}')
        failed = True
    for handler, info in result['handlers'].items():
        if not info['targets']:
            print(f'{version}: {handler} ({info["injector"].rsplit(".", 1)[-1]}) went in nowhere')
            failed = True
    for target, mixins in result['missingTargets'].items():
        print(f'{version}: not on the classpath, unchecked: {target} ({mixins})')
    unverified = sum(len(methods) for methods in result['unverified'].values())
    if unverified:
        print(f'{version}: {unverified} methods need a class not on the classpath to verify, unverified (report.json)')
    if failed:
        sys.exit(1)
    count = sum(len(lines) for info in result['handlers'].values() for lines in info['targets'].values())
    print(f'{version}: {len(result["handlers"])} handlers went in at {count} places ({os.path.relpath(report, ROOT)})')
    import mixinsites
    changed = mixinsites.changed(version, result['handlers'])
    if changed:
        print(f'{version}: {len(changed)} handlers go in otherwise than approved (python -I dev/mixinsites.py {version}): {", ".join(changed)}')


if __name__ == '__main__':
    main()

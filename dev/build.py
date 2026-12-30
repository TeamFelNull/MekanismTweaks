"""Runs Gradle tasks on versions and prints only what needs reading: compiler errors and warnings, the Mixin check's summary and the result.

    python -I dev/build.py <version>[,<version>...|all] [task...]

The tasks default to classes. Each version runs in turn with the Gradle JVM and --offline; its whole output goes to
versions/<MC version>/<line>/build/logs/build.log, which the printed lines point into when more is needed.
"""
import os
import re
import subprocess
import sys

DEV = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, DEV)  # -I leaves out the script's folder.
import compose  # noqa: E402

JAVA_HOME = r'C:\Users\sho\.jdks\temurin-25.0.5.1'
GRADLE_USER_HOME = r'C:\Users\sho\.gradle'

ERROR = re.compile(r'\.java:\d+: (エラー|error):')
WARNING = re.compile(r'\.java:\d+: (警告|warning): ')  # Mixin's annotation processor's, as a missing mapping; javac sums up its own in notes.
REMAP = 'Unable to locate'  # dev/mixinremap.py sets remap where it is needed.
COUNT = re.compile(r'^(エラー\d+個|\d+ errors?)$')  # javac's last line; RFG's compiler leaves the messages without their place.
NOTE = re.compile(r'^(注意:|Note:|Writing |一部の入力ファイル|詳細は、|Some input files|Recompile with)')
MIXIN = re.compile(r'handlers went in|go in otherwise|went nowhere|invalid|Mixin .*(fail|error)', re.IGNORECASE)
WRONG = re.compile(r'^\* What went wrong:')


def summary(lines):
    """The compiler's errors with their source line and caret, the Mixin check's lines, and Gradle's failure."""
    out = []
    i = 0
    while i < len(lines):
        line = lines[i]
        if ERROR.search(line):
            out.extend(lines[i:i + 3])
            i += 3
            while i < len(lines) and lines[i].startswith(' ') and not ERROR.search(lines[i]):  # The expected and found types.
                out.append(lines[i])
                i += 1
            continue
        if WARNING.search(line):
            out.append(line)
        elif COUNT.match(line) and not any(ERROR.search(l) for l in out):
            start = i
            while start > 0 and not NOTE.match(lines[start - 1]):
                start -= 1
            out.extend(l for l in lines[start:i] if not NOTE.match(l))
            out.append(line)
        elif MIXIN.search(line):
            out.append(line.split(': ')[0] + ': ' + line.split(': ')[1] if 'go in otherwise' in line else line)  # The names are in the log and mixinsites.py.
        elif WRONG.search(line):
            out.extend(l for l in lines[i + 1:i + 4] if l.strip())
        i += 1
    return out


def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    versions = compose.versions() if sys.argv[1] == 'all' else sys.argv[1].split(',')
    tasks = sys.argv[2:] or ['classes']
    env = dict(os.environ, JAVA_HOME=JAVA_HOME, GRADLE_USER_HOME=GRADLE_USER_HOME)
    failed = False
    for version in versions:
        project = compose.version_dir(version)
        log = os.path.join(project, 'build', 'logs', 'build.log')
        os.makedirs(os.path.dirname(log), exist_ok=True)
        wrapper = os.path.join(project, 'gradlew.bat' if os.name == 'nt' else 'gradlew')
        for offline in (['--offline'], []):
            with open(log, 'wb') as file:
                result = subprocess.run([wrapper, *tasks, *offline], cwd=project, env=env, stdout=file, stderr=subprocess.STDOUT)
            with open(log, 'rb') as file:
                data = file.read()
            if result.returncode == 0 or b'No cached version' not in data:  # Gradle clears the jars it has not read for 30 days; it gets them again.
                break
        try:
            lines = data.decode('utf-8').splitlines()
        except UnicodeDecodeError:  # javac in the system's code page.
            lines = data.decode('cp932', errors='replace').splitlines()
        failed |= result.returncode != 0
        print(f'{version}: {"ok" if result.returncode == 0 else "FAILED"} ({os.path.relpath(log)})')
        out = summary(lines)
        for line in out:
            print('  ' + line)
        if any(REMAP in line for line in out):
            print(f'  python -I dev/mixinremap.py {version} --save')
    sys.exit(1 if failed else 0)


if __name__ == '__main__':
    main()

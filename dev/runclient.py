"""Start a version's development client or server from IDEA and wait for it to load: python -I dev/runclient.py <version> [--server] [--restart | --stop] [--timeout SECONDS].

Runs IDEA's "Run Client [<version>]" (or "Run Server [<version>]") through IDEA's MCP server (runClient composes and compiles
first), then follows the Gradle output and the game's log (the client: 1.12.2 run/logs/latest.log, 1.7.10
run/client/logs/fml-client-latest.log; the server: run/server/logs/latest.log, and 1.7.10's fml-server-latest.log too),
prints the first line that settles it and exits: 0 on "successfully loaded" (the server: "Done"), 1 on a failed build, a Mixin failure, a crash or a failed launch, 2 on
timeout, 3 when the version is already running without --restart (which stops it first, once an open world has been saved; --stop only stops it). The client's log counts only once it
is written after the launch, so the last run's is not read. It does not wait for the client to close, so whatever runs it (a
Monitor) is not told when the client closes. Run it on the Windows host.
"""
import argparse
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time
import urllib.request

ROOT = Path(__file__).resolve().parent.parent  # The workspace, above dev/.
sys.path.insert(0, str(ROOT / 'dev'))  # -I leaves out the script's folder.
import compose  # noqa: E402
IDEA_MCP = 'http://127.0.0.1:64342/stream'
SUCCESS = re.compile(r'successfully loaded \d+ mods')
SERVER_SUCCESS = re.compile(r'Done \(\d')
FAILURE = re.compile(r'\[FATAL\]|FATAL\] \[mixin|MissingModsException|InvalidInjectionException|InjectionError|MixinApplyError|MixinTransformerError'
                     r'|#@!@# Game crashed|Encountered an unexpected exception|Exception in thread "Client thread"|FAILED TO BIND TO PORT'
                     r'|mekanismtweaks\S* went in nowhere|Mixin apply for mod \S+ failed mekanismtweaks')  # The last two only miss a feature in the game.
GRADLE_FAILURE = re.compile(r'BUILD FAILED|FAILURE: Build failed')


def powershell(script, env=None):
    result = subprocess.run(
        ['powershell.exe', '-NoProfile', '-NonInteractive', '-Command', script],
        env=env, capture_output=True, text=True, errors='replace', timeout=30,
        creationflags=subprocess.CREATE_NO_WINDOW,
    )
    if result.returncode:
        raise RuntimeError(result.stderr.strip() or f'PowerShell exited with {result.returncode}')
    return result.stdout


def running_clients(project, server=False):
    env = dict(os.environ, MEKANISM_TWEAKS_CLIENT_PROJECT=project.as_posix() + '/', MEKANISM_TWEAKS_CLIENT_MAIN='GradleStartServer' if server else 'GradleStart')
    out = powershell(r'''
$ErrorActionPreference = 'Stop'
$project = $env:MEKANISM_TWEAKS_CLIENT_PROJECT
Get-CimInstance Win32_Process -Filter "Name = 'java.exe' OR Name = 'javaw.exe'" |
    Where-Object {
        $_.CommandLine -match ('\b' + $env:MEKANISM_TWEAKS_CLIENT_MAIN + '\b') -and
        $_.CommandLine.Replace('\', '/').IndexOf($project, [StringComparison]::OrdinalIgnoreCase) -ge 0
    } | ForEach-Object { $_.ProcessId }
''', env)
    return [int(line) for line in out.splitlines() if line.strip()]


def wait_for_save(log, timeout=600, paused_after=60):
    """Waits until the open world has just been saved, as killing the game loses what came after.

    The game saves every 900 ticks (45 s, or minutes when the server lags), which only the files tell, and when it is paused. Leaving the pause is not logged, so a paused game is one that has not saved again for longer than that.
    """
    follower, playing, paused = Follower(log), False, False
    start, before = time.time(), last_save(log)
    while True:
        for line in follower.lines():
            if 'joined the game' in line:
                playing = True
            elif 'left the game' in line or 'Stopping server' in line:
                playing = False
            elif 'Saving chunks for level' not in line and '[Server thread' in line:
                paused = 'Saving and pausing game' in line
        if not playing:
            return
        waited = time.time() - start
        if last_save(log) != before or paused and waited > paused_after:
            time.sleep(3)  # The chunks are written on another thread.
            return
        if waited > timeout:
            raise SystemExit(f'the open world has not been saved within {timeout}s: left running (pausing the game saves it)')
        time.sleep(1)


def last_save(log):
    return max((level.stat().st_mtime for level in (log.parent.parent / 'saves').glob('*/level.dat')), default=0)


def stop(project, pids, server):
    if not server:
        wait_for_save(client_log(project))
    powershell('Stop-Process -Force -Id ' + ','.join(map(str, pids)))
    for _ in range(60):
        if not running_clients(project, server):
            return
        time.sleep(0.5)
    raise SystemExit(f'could not stop PID {", ".join(map(str, pids))}')


def client_log(project):
    return project / ('run/logs/latest.log' if '1.12.2' in project.parts else 'run/client/logs/fml-client-latest.log')


class IdeaMcp:
    """IDEA's MCP server over streamable HTTP, as Claude Code reaches it."""

    def __init__(self):
        self.session = None
        self.call('initialize', {'protocolVersion': '2025-03-26', 'capabilities': {}, 'clientInfo': {'name': 'runclient', 'version': '1'}})
        self.call('notifications/initialized')

    def call(self, method, params=None):
        body = {'jsonrpc': '2.0', 'method': method}
        if not method.startswith('notifications/'):
            body['id'] = 1
        if params is not None:
            body['params'] = params
        headers = {'Content-Type': 'application/json', 'Accept': 'application/json, text/event-stream'}
        if self.session:
            headers['Mcp-Session-Id'] = self.session
        request = urllib.request.Request(IDEA_MCP, json.dumps(body).encode('utf-8'), headers)
        with urllib.request.urlopen(request, timeout=120) as response:
            self.session = response.headers.get('Mcp-Session-Id') or self.session
            text = response.read().decode('utf-8')
        if 'id' not in body:
            return None
        if text.startswith('event:') or text.startswith('data:'):  # A server may answer as an event stream.
            text = next(line[5:] for line in text.splitlines() if line.startswith('data:'))
        reply = json.loads(text)
        if 'error' in reply:
            raise RuntimeError(reply['error'].get('message', reply['error']))
        return reply['result']

    def tool(self, name, **arguments):
        result = self.call('tools/call', {'name': name, 'arguments': dict(arguments, projectPath=ROOT.as_posix())})
        text = ''.join(part.get('text', '') for part in result.get('content', []))
        if result.get('isError'):
            raise RuntimeError(text)
        return result.get('structuredContent') or json.loads(text)


class Follower:
    """Reads the lines added to a file, from its start once it is written at or after `since`."""

    def __init__(self, path, since=0.0):
        self.path, self.since, self.position = path, since, 0

    def lines(self):
        try:
            if self.path.stat().st_mtime < self.since:
                return
            with self.path.open(encoding='utf-8', errors='replace') as f:
                f.seek(0, os.SEEK_END)
                if f.tell() < self.position:  # Started over.
                    self.position = 0
                f.seek(self.position)
                while True:
                    line = f.readline()
                    if not line.endswith('\n'):
                        return
                    self.position = f.tell()
                    yield line.rstrip()
        except FileNotFoundError:
            return


def main():
    parser = argparse.ArgumentParser(description=__doc__.split('\n\n')[0])
    parser.add_argument('version', choices=(ROOT / 'contexts.txt').read_text(encoding='utf-8').split())
    parser.add_argument('--server', action='store_true', help='the development server, not the client')
    parser.add_argument('--restart', action='store_true', help='stop the running one of this version first')
    parser.add_argument('--stop', action='store_true', help='stop the running one of this version, and start none')
    parser.add_argument('--timeout', type=float, default=900)
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding='utf-8', line_buffering=True)
    project = Path(compose.version_dir(args.version))

    pids = running_clients(project, args.server)
    if pids and not (args.restart or args.stop):
        print(f'{args.version}: already running (PID {", ".join(map(str, pids))})')
        return 3
    if pids:
        stop(project, pids, args.server)
        print(f'{args.version}: stopped PID {", ".join(map(str, pids))}')

    if args.stop:
        return 0

    launched = time.time()
    try:
        started = IdeaMcp().tool('execute_run_configuration', configurationName=f'Run {"Server" if args.server else "Client"} [{args.version}]', waitForExit=False)
    except (OSError, RuntimeError, ValueError) as error:
        print(f'FAILED (IDEA): {error}')
        return 1
    gradle = Follower(Path(started['fullOutputPath'])) if started.get('fullOutputPath') else None
    if args.server:  # 1.7.10's server writes Minecraft's lines (Done, the port) to latest.log, the mods' to fml-server-latest.log.
        logs = ['run/server/logs/latest.log'] if args.version.startswith('1.12.2') else ['run/server/logs/latest.log', 'run/server/logs/fml-server-latest.log']
    else:
        logs = [client_log(project)]
    games = [Follower(project / log, launched) for log in logs]
    success = SERVER_SUCCESS if args.server else SUCCESS

    end = launched + args.timeout
    while time.time() < end:
        for line in gradle.lines() if gradle else ():
            if GRADLE_FAILURE.search(line):
                print('FAILED (Gradle): ' + line)
                return 1
        for line in (line for game in games for line in game.lines()):
            if success.search(line):
                print('LOADED: ' + line)
                return 0
            if FAILURE.search(line):
                print('FAILED: ' + line[:400])
                return 1
        time.sleep(1)
    print(f'TIMEOUT after {args.timeout:.0f}s; ' + ', '.join(f'{game.path} {"exists" if game.path.exists() else "does not exist"}' for game in games))
    return 2


if __name__ == '__main__':
    raise SystemExit(main())

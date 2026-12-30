"""Launch a bundled reobfuscated jar in a local Forge profile and audit its Mixins."""
import argparse
import glob
import json
import os
import re
import shutil
import subprocess
import sys
import time
import zipfile

DEV = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(DEV)
MC = os.path.join(os.environ['APPDATA'], '.minecraft')
GRADLE = os.path.join(os.path.expanduser('~'), '.gradle', 'caches', 'modules-2', 'files-2.1')
JAVA = glob.glob(os.path.expanduser(r'~\.gradle\jdks\azul_systems__inc_-8-amd64-windows*\bin\java.exe'))

sys.path.insert(0, DEV)
import compose  # noqa: E402


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--mc-version', choices=('1.7.10', '1.12.2'), default='1.12.2')
    parser.add_argument('--variant', choices=('v7', 'v8', 'v9', 'CE', 'CEu'))
    parser.add_argument('--bundle', action='store_true', help='audit the combined release jar')
    parser.add_argument('--mekanism-ce', action='store_true')
    parser.add_argument('--mekanism-ceu', action='store_true')
    parser.add_argument('--cofh', action='store_true')
    parser.add_argument('--generators', action='store_true')
    parser.add_argument('--cyclic', action='store_true')
    parser.add_argument('--mod', action='append', default=[], metavar='PATH')
    parser.add_argument('--audit', action='store_true')
    args, jvm_args = parser.parse_known_args()
    args.jvm_args = [arg for arg in jvm_args if arg.startswith('-D')]
    unknown = [arg for arg in jvm_args if not arg.startswith('-D')]
    if unknown:
        parser.error('unrecognized arguments: ' + ' '.join(unknown))
    if args.mekanism_ce and args.mekanism_ceu:
        parser.error('choose only one of --mekanism-ce and --mekanism-ceu')
    if args.mc_version == '1.7.10' and args.mekanism_ceu:
        parser.error('--mekanism-ceu is only available for 1.12.2')
    requested_variant = 'CEu' if args.mekanism_ceu else 'CE' if args.mekanism_ce else None
    if requested_variant and args.variant and args.variant != requested_variant:
        parser.error(f'--variant {args.variant} conflicts with the selected Mekanism flag')
    if args.variant is None:
        args.variant = requested_variant or 'v9'
    if args.mc_version == '1.7.10' and args.variant == 'CEu':
        parser.error('CEu is only available for 1.12.2')
    if args.mc_version == '1.7.10' and args.variant not in ('v7', 'v8', 'v9', 'CE'):
        parser.error(f'{args.variant} is not available for 1.7.10')
    if args.mc_version == '1.12.2' and args.variant in ('v7', 'v8'):
        parser.error(f'{args.variant} is not available for 1.12.2')
    return args


def one(pattern, label):
    matches = glob.glob(pattern)
    if not matches:
        raise SystemExit(f'Missing {label}: {pattern}')
    return matches[0]


def cached(group, artifact, version, filename=None):
    filename = filename or f'{artifact}-{version}.jar'
    return one(os.path.join(GRADLE, group, artifact, version, '*', filename), filename)


def property_file(project):
    with open(os.path.join(project, 'gradle.properties'), encoding='utf-8') as f:
        return dict(
            tuple(part.strip() for part in line.split('=', 1))
            for line in f if '=' in line and not line.lstrip().startswith(('#', '!'))
        )


def mekanism_mods(mc, variant):
    if mc == '1.12.2':
        if variant == 'CE':
            return [cached('mekanism.ce', name, '9.12.18')
                    for name in ('Core', 'Generators', 'Tools', 'Ultimate', 'MekaSuit', 'Nuclear')]
        if variant == 'CEu':
            return [cached('curse.maven', 'mekanism-ce-unofficial-840735', '9339590',
                           'mekanism-ce-unofficial-840735-9339590.jar')]
        return [cached('curse.maven', 'Mekanism-268560', '2835175', 'Mekanism-268560-2835175.jar')]

    if variant == 'CE':
        return [cached('mekanism.ce', name, '9.10.53')
                for name in ('Core', 'Generators', 'Tools', 'Ultimate', 'MekaSuit', 'Nuclear', 'DefenseTech')]
    if variant == 'v7':
        return [cached('mekanism.github', 'Mekanism', '7.1.2')]
    if variant == 'v8':
        project = compose.version_dir('1.7.10-v8')
        libs = os.path.join(project, 'libs')
        return [os.path.join(libs, name) for name in (
            'Mekanism-1.7.10-8.1.7.252.jar',
            'MekanismGenerators-1.7.10-8.1.7.252.jar',
            'MekanismTools-1.7.10-8.1.7.252.jar')]
    return [cached('curse.maven', 'Mekanism-268560', '2475797', 'mekanism-268560-2475797.jar')]


def load(mc, version):
    path = os.path.join(MC, 'versions', version, version + '.json')
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def library_path(name):
    group, artifact, version = name.split(':')[:3]
    return os.path.join(MC, 'libraries', *group.split('.'), artifact, version, f'{artifact}-{version}.jar')


def allowed(library):
    rules = library.get('rules')
    if not rules:
        return True
    result = False
    for rule in rules:
        if 'os' not in rule or rule['os'].get('name') == 'windows':
            result = rule['action'] == 'allow'
    return result


def extract_natives(forge, vanilla, destination):
    shutil.rmtree(destination, ignore_errors=True)
    os.makedirs(destination)
    classpath, missing = [], []
    for library in forge.get('libraries', []) + vanilla.get('libraries', []):
        if not allowed(library):
            continue
        if 'natives' in library:
            classifier = library['natives'].get('windows', '').replace('${arch}', '64')
            artifact = library.get('downloads', {}).get('classifiers', {}).get(classifier)
            if artifact:
                path = os.path.join(MC, 'libraries', artifact['path'])
                with zipfile.ZipFile(path) as archive:
                    for name in archive.namelist():
                        if not name.startswith('META-INF') and not name.endswith('/'):
                            archive.extract(name, destination)
            continue
        path = library_path(library['name'])
        if path not in classpath:
            (classpath if os.path.exists(path) else missing).append(path)
    if missing:
        raise SystemExit('Missing libraries:\n  ' + '\n  '.join(missing))
    vanilla_jar = os.path.join(MC, 'versions', vanilla['id'], vanilla['id'] + '.jar')
    classpath.append(vanilla_jar)
    return classpath


def main():
    args = parse_args()
    mc, variant = args.mc_version, args.variant
    project = compose.version_dir(f'{mc}-{variant}')
    props = property_file(project)
    if mc == '1.7.10':
        with open(os.path.join(project, 'build.gradle.kts'), encoding='utf-8') as f:
            project_version = re.search(r'^version = "([^"]+)"', f.read(), re.M).group(1)
        mod_jar = os.path.join(project, 'build', 'libs', f"{props['mod_id']}-{project_version}.jar")
    else:
        mod_jar = os.path.join(project, 'build', 'libs',
                               f"{props['mod_id']}-{props['minecraft_version']}-{props['mod_version']}.jar")
    if args.bundle:
        bundle = os.path.join(ROOT, 'bundle', 'build',
                              f"{props['mod_id']}-{mc}[v7+v8+v9+CE]-{props['mod_version']}.jar"
                              if mc == '1.7.10' else
                              f"{props['mod_id']}-{mc}[v9+CE+CEu]-{props['mod_version']}.jar")
        mod_jar = bundle
    if not os.path.isfile(mod_jar):
        raise SystemExit(f'Missing {mod_jar}; run gradlew build and bundle.py first.')
    if not JAVA:
        raise SystemExit('Java 8 was not found in the Gradle JDK cache.')
    java = JAVA[0]

    if mc == '1.7.10':
        forge_version = '1.7.10-Forge10.13.4.1614-1.7.10'
    else:
        forge_version = '1.12.2-forge-14.23.5.2854'
    version = load(mc, forge_version)
    vanilla = load(mc, mc)
    here = os.path.join(project, 'run', 'prod')
    game, natives = os.path.join(here, 'game'), os.path.join(here, 'natives')
    os.makedirs(game, exist_ok=True)
    classpath = extract_natives(version, vanilla, natives)

    if mc == '1.7.10':
        mixin_jar = cached('io.github.legacymoddingmc', 'unimixins', '0.3.1', 'unimixins-0.3.1-dev.jar')
    else:
        mixin_jar = cached('zone.rong', 'mixinbooter', '11.17')
        classpath.append(mixin_jar)
    mods = [mod_jar, mixin_jar]
    mods.extend(mekanism_mods(mc, variant))
    if args.generators and variant not in ('CE', 'CEu'):
        if mc == '1.7.10' and variant == 'v7':
            mods.append(cached('mekanism.github', 'MekanismGenerators', '7.1.2'))
        elif mc == '1.7.10' and variant == 'v8':
            mods.append(os.path.join(compose.version_dir('1.7.10-v8'), 'libs',
                                     'MekanismGenerators-1.7.10-8.1.7.252.jar'))
        elif mc == '1.7.10':
            mods.append(cached('curse.maven', 'mekanism-generators-268566', '2475792',
                               'mekanism-generators-268566-2475792.jar'))
        else:
            mods.append(cached('curse.maven', 'mekanism-generators-268566', '2835177',
                               'mekanism-generators-268566-2835177.jar'))
    if args.cyclic:
        if mc == '1.12.2':
            mods.append(cached('curse.maven', 'cyclic-239286', '3722420', 'cyclic-239286-3722420.jar'))
        else:
            raise SystemExit('Use --mod=PATH to add a 1.7.10 Cyclic jar.')
    if args.cofh:
        rf_version = '2388753' if mc == '1.7.10' else '2920436'
        mods.extend((cached('curse.maven', 'cofh-core-69162', '2388750'),
                     cached('curse.maven', 'redstone-flux-270789', rf_version)))
    provided_mods = [os.path.abspath(path) for path in args.mod]
    mods.extend(provided_mods)
    for path in mods:
        if not os.path.isfile(path):
            raise SystemExit(f'Missing mod jar: {path}')

    mods_dir = os.path.join(game, 'mods')
    shutil.rmtree(mods_dir, ignore_errors=True)
    os.makedirs(mods_dir)
    for path in mods:
        destination = os.path.join(mods_dir, mc) if mc == '1.7.10' and path in provided_mods else mods_dir
        os.makedirs(destination, exist_ok=True)
        shutil.copy(path, destination)
    stdout = os.path.join(here, 'stdout.log')
    if args.audit:
        audit_dir = os.path.join(here, 'audit')
        shutil.rmtree(audit_dir, ignore_errors=True)
        os.makedirs(audit_dir)
        forge_jar = library_path(version['libraries'][0]['name'])
        javac = os.path.join(os.path.dirname(java), 'javac.exe')
        audit_source = 'MixinAudit17.java' if mc == '1.7.10' else 'MixinAudit.java'
        subprocess.check_call([javac, '-nowarn', '-d', audit_dir, '-cp', os.pathsep.join(classpath + [forge_jar] + mods),
                               os.path.join(DEV, audit_source)])
        with zipfile.ZipFile(os.path.join(mods_dir, 'mixinaudit.jar'), 'w') as archive:
            for root, _, files in os.walk(audit_dir):
                for name in files:
                    path = os.path.join(root, name)
                    archive.write(path, os.path.relpath(path, audit_dir))
        shutil.rmtree(os.path.join(game, '.mixin.out'), ignore_errors=True)
        args.jvm_args.append('-Dmixin.debug.export=true')

    print(f'profile: {mc}-{variant}; mods: ' + ', '.join(os.path.basename(path) for path in mods), flush=True)
    forge_tweaker = 'cpw.mods.fml.common.launcher.FMLTweaker' if mc == '1.7.10' else 'net.minecraftforge.fml.common.launcher.FMLTweaker'
    launch = [java, '-Xmx3G', *args.jvm_args, f'-Djava.library.path={natives}', '-cp', os.pathsep.join(classpath),
              version['mainClass'], '--username', 'Dev', '--version', forge_version, '--gameDir', game,
              '--assetsDir', os.path.join(MC, 'assets'), '--assetIndex', vanilla['assetIndex']['id'],
              '--uuid', '0', '--accessToken', '0', '--userType', 'legacy',
              '--tweakClass', forge_tweaker, '--versionType', 'Forge']
    if mc == '1.7.10':
        launch.extend(('--userProperties', '{}'))
    started_at = time.time()
    with open(stdout, 'w', encoding='utf-8') as log:
        process = subprocess.Popen(launch, cwd=game, stdout=log, stderr=subprocess.STDOUT)
    if not args.audit:
        print(f'launched; log: {stdout}')
        return
    try:
        code = process.wait(timeout=600)
    except subprocess.TimeoutExpired:
        process.terminate()
        process.wait()
        raise SystemExit(f'Mixin audit timed out; see {stdout}')
    logs = [stdout, *(
        path for path in glob.glob(os.path.join(game, 'logs', '*.log'))
        if os.path.getmtime(path) >= started_at
    )]
    output = []
    for path in logs:
        if not os.path.isfile(path):
            continue
        with open(path, encoding='utf-8', errors='replace') as log:
            output.append(log.read())
    output = '\n'.join(output)
    if code or 'Mixin audit finished' not in output or 'Mixin audit failed' in output:
        raise SystemExit(f'Mixin audit failed; see {stdout}')
    print('Mixin audit finished')


if __name__ == '__main__':
    main()

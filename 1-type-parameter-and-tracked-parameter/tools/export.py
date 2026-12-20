"""Export Mill's binary products and human-readable IR. Run from the lab root on macOS."""
import gzip
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile


def run(*cmd):
    return subprocess.check_output(cmd, text=True, stderr=subprocess.STDOUT)


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def copy(src, dest):
    dest.parent.mkdir(parents=True, exist_ok=True)
    shutil.copy(src, dest)


def compiler_args(module):
    # Mill 1.4.1 serializes portable paths in cached task results.
    cache = os.getenv('COURSIER_CACHE', str(Path.home() / 'Library/Caches/Coursier/v1'))
    refs = json.loads((module / 'scalaCompilerClasspath.json').read_text())['value']
    jars = [ref.split(':', 4)[-1].replace('$COURSIER', cache) for ref in refs]
    assert all(Path(jar).is_file() for jar in jars), jars
    return ['java', '-cp', os.pathsep.join(jars)]


def export_module(v, part, tmp):
    module = Path('out', v, part)
    dest = Path('jvm', v, part)
    compiler = compiler_args(module / 'jvm')
    flags = json.loads((module / 'jvm/scalacOptions.json').read_text())['value']
    cp = compiler[-1] + os.pathsep + str(Path('out', v, 'raw/jvm/compile.dest/classes'))
    for backend, platform, ext in [('jvm', 'tasty', 'tasty'), ('jvm', 'jvm', 'class'),
                                   ('js', 'js', 'sjsir'), ('native', 'native', 'nir')]:
        classes = module / backend / 'compile.dest/classes'
        target = Path(platform, v, part, 'lab1')
        if target.exists():
            shutil.rmtree(target)
        files = sorted((classes / 'lab1').rglob('*.' + ext))
        assert files, (v, part, ext)
        for file in files:
            copy(file, target / file.relative_to(classes / 'lab1'))
        if ext == 'class':
            write(dest / 'instructions.txt', run('javap', '-p', '-s', '-c', *files))
        elif ext == 'tasty':
            text = run(*compiler, 'dotty.tools.dotc.Main', *flags, '-color:never',
                       '-classpath', cp + os.pathsep + str(classes), '-from-tasty',
                       '-Vprint:readTasty', '-Ystop-after:readTasty', *files)
            assert all(file.name in text for file in files)
            write(target.parent / 'trees.txt', text)

    # Recompile for diagnostic printing only. Never feed these classes into the benchmark.
    roots = [Path('src', v)] if part == 'raw' else [Path('app/src'), Path('app', v)]
    dump = tmp / v / part
    dump.mkdir(parents=True)
    trees = run(*compiler, 'dotty.tools.dotc.Main', *flags, '-color:never', '-classpath',
                cp if part == 'app' else compiler[-1], '-d', dump, '-Vprint:erasure,genBCode',
                *sorted(f for r in roots for f in r.rglob('*.scala')))
    assert 'erasure' in trees and 'genBCode' in trees
    write(dest / 'backend.txt', trees)
    if part == 'app':
        client = [*compiler, 'dotty.tools.dotc.Main', *flags, '-color:never', '-classpath',
                  cp + os.pathsep + str(module / 'jvm/compile.dest/classes'), '-d', dump]
        control = Path('test/controls', v, 'Tracking.scala')
        write(dest.parent / 'tracking.txt', run(*client, '-Vprint:typer', control))
        negative = Path('test/negative')
        for source in sorted([*negative.glob('*.scala'), *(negative / v).glob('*.scala')]):
            expected = source.read_text().splitlines()[0].removeprefix('// expect: ')
            result = subprocess.run([*client, source],
                                    text=True, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
            assert result.returncode == 1 and expected in result.stdout, (source, result.stdout)
            write(dest.parent / 'negative' / (source.stem + '.txt'), result.stdout)


def export_link(v):
    module = Path('out', v, 'app')
    js = Path('js', v, 'app')
    for name in ['main.js', 'main.js.map']:
        copy(module / 'js/fullLinkJS.dest' / name, js / name)
    dest = Path('native', v, 'app')
    native = module / 'native/nativeWorkdir.dest/native'
    exe = dest / 'checkout'
    copy(module / 'native/nativeLink.dest/out', exe)
    asm = run('otool', '-tvV', exe)
    write(dest / 'sections.txt', run('size', '-m', exe))
    llvm = sorted((native / 'generated').glob('*.ll'))
    assert llvm
    for stale in dest.glob('*.ll.gz'):
        stale.unlink()
    for file in [*llvm, *native.glob('*.hnir')]:
        (dest / (file.name + '.gz')).write_bytes(gzip.compress(file.read_bytes(), mtime=0))
    # Attribute surviving functions by owner, not by names in arguments or call sites.
    for part, pattern in [('app', 'app'), ('raw', rf'{v}\.(?:data|typeclass)')]:
        target = Path('native', v, part)
        owner = rf'\d+lab1\.{pattern}\.'
        functions = [s for f in llvm for s in re.findall(
            rf'^define [^\n]*?@"_SM{owner}.*?^\}}', f.read_text(), re.M | re.S)]
        write(target / 'functions.ll', '\n\n'.join(sorted(functions)) + '\n')
        blocks = re.findall(rf'^__SM{owner}[^\n]+:\n(?:^[0-9a-f]{{16}}\s[^\n]*\n)+', asm, re.M)
        assert functions and blocks
        write(target / 'instructions.s', '\n'.join(blocks))


def main():
    mill = os.getenv('MILL', 'mill')
    subprocess.run([mill, '_.test', '+', '_.app.jvm.compile', '+', '_.app.js.fullLinkJS',
                    '+', '_.app.native.nativeLink'], check=True)
    with tempfile.TemporaryDirectory() as tmp:
        for v in ['typeparam', 'trackedparam']:
            for part in ['raw', 'app']:
                export_module(v, part, Path(tmp))
            export_link(v)
            copy(Path('out', v, 'test/testForked.dest/test-report.xml'), Path('jvm', v, 'test-report.xml'))
            for platform, cmd in [('js', ['node', f'js/{v}/app/main.js']),
                                  ('native', [f'native/{v}/app/checkout']),
                                  ('jvm', [mill, f'{v}.app.jvm.run'])]:
                lines = [s for s in run(*cmd).splitlines() if s.startswith('(')]
                assert lines == [
                    '(Ok(Some(Total(9,1125))),Total(5,300),Ok(Total(2,250)),'
                    'Err(Vector(units, price, stock)),Err(Vector(units, units)))',
                    '(7,first,Vector(65, 122),Vector(3, 5),Right(7),List(Right(7), Right(true)),'
                    'List(Left(invalid count), Left(3)))',
                    '(Some(((tea,2),true)),None,Some(Product(milk,200)),Some(250),None)'], lines
                write(Path(platform, v, 'app/output.txt'), '\n'.join(lines) + '\n')
        subprocess.run(['scala-cli', 'run', '--server=false', '--workspace', tmp,
                        'tools/Dump.scala', '--', 'js', 'native'], check=True)


if __name__ == '__main__':
    try:
        main()
    except subprocess.CalledProcessError as err:
        if err.output:
            print(err.output[-2000:])
        raise

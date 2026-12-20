"""Summarize exported products and JMH measurements; no Mill cache required."""
import gzip
import json
from pathlib import Path
import re
from statistics import mean, median


def sizes(v):
    data = {}
    for part in ('raw', 'app'):
        for platform, ext in [('tasty', 'tasty'), ('jvm', 'class'), ('js', 'sjsir'), ('native', 'nir')]:
            files = list(Path(platform, v, part).rglob('*.' + ext))
            assert files
            data[f'{part} .{ext} files'] = len(files)
            data[f'{part} .{ext} bytes'] = sum(f.stat().st_size for f in files)
        code = Path('jvm', v, part, 'instructions.txt').read_text()
        ops = re.findall(r'^\s+\d+: ([a-z][a-z0-9_]*)', code, re.M)
        data[f'{part} JVM instructions'] = len(ops)
        for op in ('invokeinterface', 'invokevirtual', 'checkcast', 'new'):
            data[f'{part} JVM {op}'] = ops.count(op)
        llvm = Path('native', v, part, 'functions.ll').read_text()
        asm = Path('native', v, part, 'instructions.s').read_text()
        data[f'{part} LLVM definitions'] = len(re.findall('^define ', llvm, re.M))
        data[f'{part} ARM64 instructions'] = len(re.findall(r'^[0-9a-f]{16}\s', asm, re.M))
    bundle = Path('js', v, 'app/main.js').read_bytes()
    data['fullLinkJS bytes'] = len(bundle)
    data['gzip JS bytes'] = len(gzip.compress(bundle, mtime=0))
    app = Path('native', v, 'app')
    data['Mach-O bytes'] = (app / 'checkout').stat().st_size
    data['Mach-O __text bytes'] = int(re.search(r'Section __text: (\d+)', (app / 'sections.txt').read_text())[1])
    return data


def ir(v, part, names, platform, suffix):
    files = {}
    for path in Path(platform, v, part).rglob('*.' + suffix + '.txt'):
        if re.match(f'(?:{names})[.$]', path.name):
            # NIR symbols prefix qualified names with their length.
            text = path.read_text()
            assert text.strip(), path
            files[path.name] = re.sub(rf'\d*lab1\.{v}\.', 'lab1.variant.', text)
    assert files, names
    return files


def owners(v):
    for part in ('raw', 'app'):
        code = Path('jvm', v, part, 'instructions.txt').read_text()
        asm = Path('native', v, part, 'instructions.s').read_text()
        llvm = Path('native', v, part, 'functions.ll').read_text()
        for name in sorted(set(re.findall(r'^Compiled from "(\w+)\.scala"', code, re.M))):
            blocks = re.findall(rf'^Compiled from "{name}\.scala"(.*?)(?=^Compiled from |\Z)', code, re.M | re.S)
            assert blocks, name
            ops = re.findall(r'^\s+\d+: ([a-z][a-z0-9_]*)', ''.join(blocks), re.M)
            names = {'Semigroup': 'Semigroup|LowPrioritySemigroupInstances',
                     'Result': 'Result|FromResult|ToResult', 'Checkout': 'Checkout|Total'}.get(name, name)
            owner = rf'\d+lab1\.(?:app|{v}\.(?:typeclass|data))\.(?:{names})'
            functions = re.findall(rf'^define [^\n]*?@"_SM{owner}.*?^\}}', llvm, re.M | re.S)
            native = re.findall(rf'^__SM{owner}[^\n]+:\n((?:^[0-9a-f]{{16}}\s[^\n]*\n)+)', asm, re.M)
            yield name, (ops, len(functions), sum(s.count('\n') for s in native),
                         ir(v, part, names, 'js', 'sjsir'), ir(v, part, names, 'native', 'nir'))


def scores(v):
    scores = {}
    for n in (1, 2):
        rows = json.loads(Path('jvm', v, f'app/jmh/{n}.json').read_text())
        for row in rows:
            assert row['primaryMetric']['scoreUnit'] == 'ns/op'
            times, alloc = scores.setdefault(row['benchmark'].split('.')[-1], ([], []))
            times.extend(row['primaryMetric']['rawData'])
            alloc.append(row['secondaryMetrics']['gc.alloc.rate.norm']['score'])
    assert scores and all(len(t) == 4 and all(len(f) == 5 for f in t) for t, _ in scores.values())
    return scores


variants = ('typeparam', 'trackedparam')
a, b = map(sizes, variants)
print('| Static metric | Type parameter | Self | Δ |\n|---|---:|---:|---:|')
for key in a:
    print(f'| {key} | {a[key]} | {b[key]} | {b[key] - a[key]:+} |')
print('\n| Source (type / Self) | JVM instructions | Same JVM opcodes | Same SJS IR | Same NIR | LLVM definitions | ARM64 instructions |\n|---|---:|---|---|---|---:|---:|')
left, right = [dict(owners(v)) for v in variants]
for name, (ops, llvm, arm, js, nir) in left.items():
    other, llvm2, arm2, js2, nir2 = right[name]
    print(f'| {name} | {len(ops)} / {len(other)} | {ops == other} | {js == js2} | {nir == nir2} | {llvm} / {llvm2} | {arm} / {arm2} |')
print('\n| Workload | Type ns/op [fork range] | Self ns/op [fork range] | Δ | Type B/op | Self B/op |\n|---|---:|---:|---:|---:|---:|')
a, b = map(scores, variants)
assert a.keys() == b.keys()
for key, (raw_a, aa) in a.items():
    raw_b, ab = b[key]
    ta, tb = [list(map(mean, raw)) for raw in (raw_a, raw_b)]
    times = ' | '.join(f'{mean(t):.2f} [{min(t):.2f}, {max(t):.2f}]' for t in (ta, tb))
    print(f'| {key} | {times} | {mean(tb)/mean(ta)-1:+.1%} | {mean(aa):.2f} | {mean(ab):.2f} |')

print('\n| Iteration median (ns/op) | Type parameter | Self | Δ |\n|---|---:|---:|---:|')
for key in a:
    x, y = [median(t for fork in scores[key][0] for t in fork) for scores in (a, b)]
    print(f'| {key} | {x:.3f} | {y:.3f} | {y/x-1:+.1%} |')

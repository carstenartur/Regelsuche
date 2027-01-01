"""Compare complete production snapshots, including all added and removed classes."""
from argparse import ArgumentParser
from collections import defaultdict
from hashlib import sha256
from pathlib import Path
import json
import re
import subprocess
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[2]
PACKAGE = Path('regelsuche-math-algorithms/src/main/java/de/regelsuche/math/algorithms/scientific')
# Leave quoted text intact. Empty lines and comment-only lines do not count.
JAVA = re.compile(r'''(?s)""".*?"""|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|//[^\n]*|/\*.*?\*/''')
WINDOW = 6


def git(*args):
    return subprocess.check_output(['git', *args], cwd=REPO)


def sources(ref):
    if ref == 'WORKTREE':
        source = REPO / PACKAGE
        return {str(p.relative_to(source)): p.read_bytes() for p in source.rglob('*.java')}
    tree = git('rev-parse', '--verify', '--end-of-options', ref + '^{tree}').decode().strip()
    paths = git('ls-tree', '-r', '--name-only', '-z', tree, '--', str(PACKAGE)).decode().split('\0')
    files = [p for p in paths if p.endswith('.java')]
    request = ''.join(f'{tree}:{p}\n' for p in files).encode()
    blobs = subprocess.check_output(['git', 'cat-file', '--batch'], input=request, cwd=REPO)
    result = {}
    offset = 0
    for p in files:
        end = blobs.index(b'\n', offset)
        _, kind, length = blobs[offset:end].split()
        if kind != b'blob':
            raise ValueError(p)
        offset = end + 1
        result[str(Path(p).relative_to(PACKAGE))] = blobs[offset:offset+int(length)]
        offset += int(length) + 1
    return result


def code_lines(data):
    def strip(match):
        s = match.group()
        return (' ' + '\n' * s.count('\n')) if s.startswith('/') else s
    lines = JAVA.sub(strip, data.decode()).splitlines()
    return [s.strip() for s in lines if s.strip()]


def summarize(files, details, scope):
    names = sorted(set(files) & scope)
    positions = defaultdict(list)
    sloc = 0
    for name in names:
        lines = code_lines(files[name])
        sloc += len(lines)
        sequence = [s for s in lines if s not in ('{', '}', '};') and not s.startswith(('package ', 'import '))]
        for i in range(len(sequence) - WINDOW + 1):
            positions[tuple(sequence[i:i+WINDOW])].append((name, i))
    repeated = {(name, j) for starts in positions.values() if len(starts) > 1
                for name, i in starts for j in range(i, i + WINDOW)}
    methods = [(score, f'{name}:{line} {method}') for name in names
               for method, line, score in details[name] if line]
    other = sum(score for name in names for _, line, score in details[name] if not line)
    peak, where = max(methods, default=(0, None))
    total = sum(score for score, _ in methods)
    return dict(files=len(names), sloc=sloc, methods=len(methods), decisions=total-len(methods)+other,
                sum_method_cc=total, peak_method_cc=peak, peak_method=where,
                methods_cc_over_15=sum(score > 15 for score, _ in methods), repeated_lines=len(repeated))


def compare(left, right):
    delta = {key: right[key] - value for key, value in left.items() if isinstance(value, int)}
    return dict(before=left, after=right, delta=delta)


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument('before', nargs='?', default='52ed095fdffba08ec3ef3031e8200c528177847d')
    parser.add_argument('after', nargs='?', default='WORKTREE')
    args = parser.parse_args()
    pair = [sources(ref) for ref in (args.before, args.after)]
    if not all(pair):
        raise SystemExit('Missing production package')
    details = [defaultdict(list), defaultdict(list)]
    digests = []
    with TemporaryDirectory() as work:
        for i, files in enumerate(pair):
            digest = sha256()
            for name, data in sorted(files.items()):
                digest.update(name.encode() + b'\0' + sha256(data).digest())
                dest = Path(work) / str(i) / name
                dest.parent.mkdir(exist_ok=True, parents=True)
                dest.write_bytes(data)
            digests.append(digest.hexdigest())
        tsv = subprocess.check_output(['java', '-XX:ActiveProcessorCount=2', '-Xmx512m',
                                       str(HERE / 'Complexity.java'), work], text=True)
        for row in tsv.splitlines():
            path, method, line, score = row.split('\t')
            side, name = Path(path).as_posix().split('/', 1)
            details[int(side)][name].append((method, int(line), int(score)))
    names = pair[0].keys() | pair[1].keys()
    changed = {n for n in names if pair[0].get(n) != pair[1].get(n)}

    def profile(scope):
        return compare(*(summarize(files, d, scope) for files, d in zip(pair, details)))

    result = dict(package=PACKAGE.as_posix(), baseline=args.before, target=args.after,
                  snapshot_sha256=digests, whole_package=profile(names), changed_union=profile(changed),
                  changed_files={n: profile({n}) for n in sorted(changed)})
    print(json.dumps(result, indent=2, ensure_ascii=False))


if __name__ == '__main__':
    main()

"""Local verification of a complete Git tree using the pinned native extractor."""
import datetime
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import time

repo = Path(sys.argv[1]).resolve()
revision = sys.argv[2]
out = Path(sys.argv[3]).resolve()
out.mkdir(parents=True, exist_ok=False)
pin = Path('/workspace/scratch/d2add24f6e2d-recovery/artifact-qualification')
retained = Path('/workspace/scratch/6ae3b35d1a88/native-checks')
java = Path('/workspace/scratch/90458e956b79/runtime/jdk25/bin/java')
javac = java.with_name('javac')
sha = lambda p: hashlib.sha256(p.read_bytes()).hexdigest()
git = lambda *a: subprocess.check_output(['git', *a], cwd=repo)
write = lambda name, value: (out / name).write_text(json.dumps(value, indent=2) + '\n')
tree = git('rev-parse', revision + '^{tree}').decode().strip()
source_receipt = json.loads((pin / 'extractor-source-verification.json').read_text())
sources = source_receipt['sources']
dependencies = json.loads((pin / 'extractor-dependency-verification.json').read_text())
assert len(sources) == 37 and len(dependencies) == 19
for item in sources:
    assert sha(pin / 'extractor' / item['path']) == item['sha256'], item['path']
for item in dependencies:
    assert sha(pin / 'extractor-dependencies' / item['name']) == item['sha256'], item['name']
write('extractor-source-verification.json', source_receipt)
write('extractor-dependency-verification.json', dependencies)
history = json.loads(git('show', 'a8e5c76dda156efc530580a981d3a97019b64188:ai-knowledge/baseline-history/2026-12-11-main-7587702a/provenance.json'))
policies = history['unchanged_policy_sha256']
assert len(policies) == 7
adapter = 'gradle/ai-knowledge-verification.gradle'
accepted_adapter = hashlib.sha256(git('show', 'a8e5c76dda156efc530580a981d3a97019b64188:' + adapter)).hexdigest()
adapter_change = {'path': adapter, 'previous_sha256': policies[adapter],
                  'accepted_main_sha256': accepted_adapter,
                  'reason': 'Accepted main moves artifact validation from Python to Java; extraction thresholds and selectors are unchanged.'}
policies[adapter] = accepted_adapter
source = out / 'source'
source.mkdir()
archive = subprocess.Popen(['git', 'archive', tree], cwd=repo, stdout=subprocess.PIPE)
unpack = subprocess.run(['tar', '-x', '-C', str(source)], stdin=archive.stdout)
archive.stdout.close()
assert archive.wait() == 0 and unpack.returncode == 0
for path, expected in policies.items():
    assert sha(source / path) == expected, path
manifest = []
transformed = []
for entry in git('ls-tree', '-rz', tree).split(b'\0'):
    if not entry:
        continue
    metadata, raw_path = entry.split(b'\t', 1)
    mode, kind, expected = metadata.decode().split()
    path = raw_path.decode()
    assert kind == 'blob', (path, kind)
    data = (source / path).read_bytes()
    actual = hashlib.sha1(b'blob ' + str(len(data)).encode() + b'\0' + data).hexdigest()
    if actual != expected:
        original = git('cat-file', 'blob', expected)
        assert path in ('gradlew.bat', 'app/src/main/scripts/regelsuche.bat')
        assert original.replace(b'\r\n', b'\n').replace(b'\n', b'\r\n') == data
        transformed.append({'path': path, 'git_blob': expected, 'archive_blob': actual,
                            'conversion': 'complete verified CRLF checkout transform'})
    manifest.append({'path': path, 'mode': mode, 'git_blob': expected, 'archive_blob': actual,
                     'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest()})
write('source-manifest.json', {'revision': revision, 'tree': tree, 'files': manifest,
                               'declared_checkout_transforms': transformed})
shutil.copyfile(retained / 'NativeKnowledgeMain.java', out / 'NativeKnowledgeMain.java')
native_cp = ':'.join(str(pin / 'extractor-dependencies' / i['name']) for i in dependencies)
reporter_cp = (retained / 'reporter-classpath.txt').read_text().strip()
for p in reporter_cp.split(':'):
    assert Path(p).is_file()
native_classes = out / 'extractor-classes'
gate_classes = out / 'gate-classes'
native_classes.mkdir()
gate_classes.mkdir()
env = dict(os.environ)
env['JAVA_HOME'] = str(java.parent.parent)
env['PATH'] = str(java.parent) + ':' + env['PATH']
checks = []
def run(name, args):
    started = datetime.datetime.now(datetime.timezone.utc).isoformat()
    begin = time.monotonic()
    log = out / (name + '.log')
    command = [str(x) for x in args]
    with log.open('wb') as stream:
        result = subprocess.run(command, cwd=source, env=env, stdout=stream, stderr=subprocess.STDOUT)
    checks.append({'name': name, 'exit': result.returncode, 'started': started,
                   'seconds': round(time.monotonic() - begin, 3), 'command': command,
                   'log_sha256': sha(log)})
    write('commands.json', checks)
    print(name, result.returncode, flush=True)
    if result.returncode:
        print(log.read_text()[-3000:], flush=True)
    return result.returncode

assert run('compile-native', [javac, '--release', '17', '-cp', native_cp, '-d', native_classes,
    *[pin / 'extractor' / i['path'] for i in sources], out / 'NativeKnowledgeMain.java']) == 0
reporter_sources = [source / 'regelsuche-quality/src/main/java/de/regelsuche/quality/complexity/ComplexityHotspotReportMain.java']
reporter_sources.extend(sorted((source / 'regelsuche-quality/src/main/java/de/regelsuche/quality/knowledge').glob('*.java')))
assert run('compile-reporters', [javac, '--release', '25', '-cp', reporter_cp, '-d', gate_classes, *reporter_sources]) == 0
report = out / 'report'
hotspots = out / 'hotspot'
run('native', [java, '-Xmx1536m', '-cp', str(native_classes) + ':' + native_cp,
              'org.aiknowledge.core.NativeKnowledgeMain', source, report])
if (report / 'complexity.json').exists():
    run('hotspot', [java, '-Xmx512m', '-cp', str(gate_classes) + ':' + reporter_cp,
        'de.regelsuche.quality.complexity.ComplexityHotspotReportMain', report / 'complexity.json',
        source / 'config/quality/complexity-hotspots.json', hotspots])
    run('historical-artifacts', [sys.executable, '-B', source / 'scripts/verify-ai-knowledge-artifacts.py', '--root', report])
    run('historical-negative-controls', [sys.executable, '-B', '-m', 'unittest', 'discover',
                                        '-s', 'scripts', '-p', 'test_ai_knowledge_coverage.py'])
    run('java-artifacts', [java, '-Xmx512m', '-cp', str(gate_classes) + ':' + reporter_cp,
        'de.regelsuche.quality.knowledge.AiKnowledgeArtifactsMain', '--root', report,
        '--coverage-contract', source / 'config/ai-knowledge-capability-coverage.json'])
result = {'revision': revision, 'tree': tree, 'complete_unfiltered_git_archive': True,
          'source_blob_count': len(manifest), 'declared_checkout_transforms': transformed,
          'unexplained_source_mismatches': 0, 'extractor_identity': source_receipt['ref'],
          'verified_extractor_sources': len(sources), 'verified_dependencies': len(dependencies),
          'accepted_main_policy_sha256': policies, 'accepted_adapter_change': adapter_change,
          'source_manifest_sha256': sha(out / 'source-manifest.json'),
          'baseline_sha256': sha(source / 'ai-knowledge/complexity-baseline.json'), 'checks': checks}
for name in ['metrics-snapshot.json', 'trend.json', 'check.json']:
    if (report / name).exists():
        result[name] = json.loads((report / name).read_text())
write('qualification.json', result)
write('compiled-class-manifest.json', [{'path': str(p.relative_to(out)), 'sha256': sha(p)}
        for folder in (native_classes, gate_classes) for p in sorted(folder.rglob('*.class'))])
print(json.dumps({'tree': tree, 'checks': [{'name': c['name'], 'exit': c['exit']} for c in checks],
                  'context': result.get('metrics-snapshot.json', {}).get('estimatedContextTokens'),
                  'delta': result.get('trend.json', {}).get('deltas', {}).get('estimatedContextTokens')}), flush=True)
sys.exit(any(c['exit'] for c in checks))

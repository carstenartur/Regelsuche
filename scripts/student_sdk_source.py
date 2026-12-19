"""Verify the retained, independently maintained Primachsenraum consumer snapshot."""
import hashlib
import json
from pathlib import Path
import re

PRIMACHSENRAUM_COMMIT = '9917424453fd4382e8ce088c969902cbced64302'


def verify_pinned_consumer(project: Path):
    manifest = json.loads((project / 'SOURCE.json').read_text())
    if manifest['commit'] != PRIMACHSENRAUM_COMMIT or manifest['repository'] != 'https://github.com/carstenartur/primachsenraum':
        raise ValueError('unexpected Primachsenraum source revision')
    actual_files = set()
    for file in project.rglob('*'):
        relative = file.relative_to(project)
        if any(part in ('build', 'target', '.gradle') for part in relative.parts):
            continue
        if file.is_symlink():
            raise ValueError('consumer source must not contain symlinks')
        if file.is_file():
            actual_files.add(relative.as_posix())
    if actual_files != set(manifest['files']) | {'SOURCE.json'}:
        raise ValueError('independent consumer source set differs from the pinned snapshot')
    for relative, expected in manifest['files'].items():
        path = Path(relative)
        if path.is_absolute() or '..' in path.parts:
            raise ValueError('invalid consumer source path')
        file = project / path
        if file.is_symlink():
            raise ValueError('consumer source must not be a symlink')
        content = file.read_bytes()
        actual = hashlib.sha1(b'blob ' + str(len(content)).encode() + b'\0' + content).hexdigest()
        if actual != expected:
            raise ValueError(f'independent consumer source differs from pinned Git blob: {relative}')
    return manifest


_UPSTREAM_DISCOVERY_RUNTIME = b"""def expectedRegelsucheRuntimeModules = [
    'regelsuche-core',
    'regelsuche-egraph',
    'regelsuche-search',
    'regelsuche-validation',
    'regelsuche-discovery',
    'regelsuche-discovery-sdk'
] as Set"""


def adapt_discovery_runtime_inventory(build: bytes) -> bytes:
    """Apply only the declared six-to-ten-module contract change; reject drift."""
    if (build.count(_UPSTREAM_DISCOVERY_RUNTIME) != 1
            or build.count(b'def expectedRegelsucheRuntimeModules') != 1):
        raise ValueError('upstream Discovery runtime inventory differs from exact pinned contract')
    replacement = _UPSTREAM_DISCOVERY_RUNTIME.replace(
        b"    'regelsuche-discovery-sdk'\n] as Set",
        b"    'regelsuche-discovery-sdk',\n    'regelsuche-extension-api',\n"
        b"    'regelsuche-math-algorithms',\n    'regelsuche-measurement-core',\n    'regelsuche-solver-ir'\n] as Set")
    return build.replace(_UPSTREAM_DISCOVERY_RUNTIME, replacement, 1)


def current_sdk_consumer_files(project: Path, version: str) -> dict[str, bytes]:
    """Verified derived distribution; SOURCE.json describes the retained upstream baseline."""
    if not re.fullmatch(r'[0-9]+\.[0-9]+\.[0-9]+(?:-SNAPSHOT)?', version):
        raise ValueError('SDK version must be a product version')
    manifest = verify_pinned_consumer(project)
    files = {name: (project / name).read_bytes() for name in manifest['files']}
    files['SOURCE.json'] = (project / 'SOURCE.json').read_bytes()
    original = files['build.gradle']
    adapted = adapt_discovery_runtime_inventory(original)
    adapted = adapted.replace(b"'de.regelsuche'", b"'io.github.carstenartur'")
    adapted = adapted.replace(b'de.regelsuche:regelsuche-', b'io.github.carstenartur:regelsuche-')
    files['build.gradle'] = adapted
    files['upstream-build.gradle'] = original
    resources = Path(__file__).resolve().parents[1] / 'maven-build-contract/src/test/resources'
    pom = (resources / 'student-sdk-number-theory-pom.xml').read_bytes()
    if pom.count(b'@SDK_VERSION@') != 1 or pom.count(b'@SDK_SNAPSHOTS@') != 1:
        raise ValueError('pinned consumer Maven template has an invalid version contract')
    files['pom.xml'] = pom.replace(b'@SDK_VERSION@', version.encode()).replace(
        b'@SDK_SNAPSHOTS@', str(version.endswith('-SNAPSHOT')).lower().encode())
    files['MAVEN.md'] = (resources / 'student-sdk-number-theory-maven.md').read_bytes()
    receipt = {
        'schema': 'regelsuche.external-consumer-sdk-adaptation/v1',
        'adaptationId': 'discovery-maven-consumer/v6',
        'buildTool': 'MAVEN',
        'sdkVersion': version,
        'generatedFilesSha256': {name: hashlib.sha256(files[name]).hexdigest()
                                 for name in ('pom.xml', 'MAVEN.md')},
        'upstreamRepository': manifest['repository'],
        'upstreamCommit': manifest['commit'],
        'upstreamBuildGitBlob': manifest['files']['build.gradle'],
        'upstreamBuildSha256': hashlib.sha256(original).hexdigest(),
        'adaptedBuildSha256': hashlib.sha256(adapted).hexdigest(),
        'addedRuntimeModules': ['regelsuche-extension-api', 'regelsuche-math-algorithms', 'regelsuche-measurement-core', 'regelsuche-solver-ir'],
        'sdkGroupId': 'io.github.carstenartur',
        'sourceManifestMeaning': 'SOURCE.json identifies the upstream baseline, not the adapted build.gradle or generated Maven files; original build retained as upstream-build.gradle',
        'unchangedFiles': sorted(name for name in manifest['files'] if name != 'build.gradle'),
    }
    files['SDK-ADAPTATION.json'] = (json.dumps(receipt, indent=2, sort_keys=True) + '\n').encode()
    return files

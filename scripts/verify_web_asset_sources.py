"""Reproduce the Workbench's public SHA-256 manifest from immutable offline inputs."""

import argparse
import hashlib
import tarfile
import zipfile
from pathlib import Path


SOURCES = {
    'katex-0.18.11.jar': '1e75c3298531e09896fa81098ad1262c740a178ecee04f681f31a018d9d2e214',
    'katex-0.18.11.tgz': 'a11d6ab44180c6e25a09108c6c391866d0600b49a61ef725368d567f4918ffc3',
    'cytoscape-3.35.0.jar': 'af33fb6b42d33e9106811ba81d9e9ce743e95c1240bb95299b5732db8c499867',
    'cytoscape-3.35.0.tgz': '058a81a7534777ea68dc737e9b77bd5b701e00acd9bee246245a576eeeac32e6',
    'swagger-ui-5.32.8.jar': '58b7eb1eeb9611c41dc20a251522c34fb018fd81b9a094ae639869d643fa80c5',
    'swagger-ui-dist-5.32.8.tgz': '064988afedf5a645906aed016079895ebe07e86cce5ba6d8942e231dd088b8cb',
    'normalize.css-7.0.0.tgz': '9b48e8393565d435f57b4108cd3f659d062f6d1b007950dcb6aa846597c1435e',
    'OFL-1.1.txt': '8eea8287e5876b539670cadb82e99f9a7afddec6f6730811be1daf25d2e9bcfd',
}
PUBLIC_MANIFEST = Path(__file__).resolve().parents[1] / 'app/src/main/resources/web/vendor-sha256.txt'


def digest(data):
    return hashlib.sha256(data).hexdigest()


def upstream_files(directory, name, version, prefix, files, npm_only=()):
    npm_name = 'swagger-ui-dist' if name == 'swagger-ui' else name
    with (zipfile.ZipFile(directory / f'{name}-{version}.jar') as jar,
          tarfile.open(directory / f'{npm_name}-{version}.tgz') as package):
        if name == 'katex':
            files = [*files, *(m.name.removeprefix('package/') for m in package.getmembers()
                               if m.isfile() and m.name.startswith('package/dist/fonts/'))]
        for path in [*files, *npm_only]:
            content = package.extractfile('package/' + path).read()
            if path not in npm_only and jar.read(f'META-INF/resources/webjars/{name}/{version}/{path}') != content:
                raise ValueError(f'{name}/{path} differs between WebJar and npm distribution')
            yield prefix + path.removeprefix('dist/'), digest(content)


def reproduce(directory):
    for name, expected in SOURCES.items():
        if digest((directory / name).read_bytes()) != expected:
            raise ValueError(f'Source SHA-256 differs: {name}')
    assets = dict(upstream_files(directory, 'katex', '0.18.11', 'vendor/katex/', [
        'LICENSE', 'README.md', 'dist/katex.min.css', 'dist/katex.min.js', 'dist/contrib/auto-render.min.js']))
    assets.update(upstream_files(directory, 'cytoscape', '3.35.0', 'vendor/cytoscape/', [
        'LICENSE', 'README.md', 'dist/cytoscape.min.js']))
    assets.update(upstream_files(directory, 'swagger-ui', '5.32.8', 'openapi/vendor/', [
        'swagger-ui.css', 'swagger-ui-bundle.js', 'swagger-ui-standalone-preset.js'], [
        'LICENSE', 'NOTICE', 'swagger-ui-bundle.js.LICENSE.txt', 'swagger-ui-standalone-preset.js.LICENSE.txt']))
    with tarfile.open(directory / 'normalize.css-7.0.0.tgz') as package:
        assets['openapi/vendor/normalize.css.LICENSE.txt'] = digest(package.extractfile('package/LICENSE.md').read())
    assets['vendor/licenses/KaTeX-fonts-OFL-1.1.txt'] = SOURCES['OFL-1.1.txt']
    return ''.join(f'{assets[path]}  {path}\n' for path in sorted(assets))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source_directory', type=Path)
    args = parser.parse_args()
    if reproduce(args.source_directory) != PUBLIC_MANIFEST.read_text(encoding='ascii'):
        raise SystemExit('Upstream WebJar/npm/notice contents differ from the committed public manifest')
    print('Verified all vendor manifest entries against the pinned source distributions.')

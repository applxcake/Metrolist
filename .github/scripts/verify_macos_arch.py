"""Check the launcher, runtime and native libraries in a packaged macOS app."""

import argparse
from pathlib import Path
import subprocess
import tempfile
import zipfile


def verify_binary(path, architecture, label):
    description = subprocess.check_output(['file', '-b', str(path)], text=True).strip()
    architectures = subprocess.check_output(['lipo', '-archs', str(path)], text=True).strip()
    print(f'{label}: {description}; architectures: {architectures}', flush=True)
    if architectures.split() != [architecture]:
        raise ValueError(f'{label}: expected only {architecture}, found {architectures}')


def verify_app(app, architecture):
    launcher = app / 'Contents/MacOS/Metrolist'
    if not launcher.is_file():
        raise ValueError(f'Missing launcher: {launcher}')
    libraries = sorted(path for path in app.rglob('*') if path.suffix in ('.dylib', '.jnilib') and path.is_file())
    if not any(path.name == 'libjvm.dylib' for path in libraries):
        raise ValueError(f'Missing bundled libjvm.dylib in {app}')
    for path in [launcher, *libraries]:
        verify_binary(path, architecture, path.relative_to(app))
    # FFmpeg, SQLite, JNA, Skiko and WebView load native libraries from JAR resources.
    with tempfile.TemporaryDirectory(prefix='metrolist-macos-natives-') as directory:
        for jar in sorted(app.rglob('*.jar')):
            with zipfile.ZipFile(jar) as archive:
                for entry in archive.infolist():
                    if not entry.is_dir() and Path(entry.filename).suffix in ('.dylib', '.jnilib'):
                        library = Path(directory) / ('native' + Path(entry.filename).suffix)
                        library.write_bytes(archive.read(entry))
                        verify_binary(library, architecture, f'{jar.relative_to(app)}!/{entry.filename}')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('app', type=Path)
    parser.add_argument('architecture', choices=['x86_64', 'arm64'])
    args = parser.parse_args()
    verify_app(args.app, args.architecture)

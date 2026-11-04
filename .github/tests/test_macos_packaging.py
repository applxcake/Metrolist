"""Exercise macOS native checks and x64 packaging arguments without macOS tools."""

import contextlib
import importlib.util
import io
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch
import zipfile

from test_release_workflows import step_script

ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location('verify_macos_arch', ROOT / '.github/scripts/verify_macos_arch.py')
VERIFY = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(VERIFY)


class MacosArchitectureTest(unittest.TestCase):
    def setUp(self):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        self.app = Path(temporary.name) / 'Metrolist with spaces.app'
        self.launcher = self.app / 'Contents/MacOS/Metrolist'
        self.runtime = self.app / 'Contents/runtime/Contents/Home/lib/server/libjvm.dylib'
        self.library = self.app / 'Contents/app/resources/libsidecar.dylib'
        for path in (self.launcher, self.runtime, self.library):
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text('x86_64')
        self.jar = self.app / 'Contents/app/ffmpeg.jar'
        self.write_jar('x86_64')

    def write_jar(self, architecture, extension='.dylib'):
        with zipfile.ZipFile(self.jar, 'w') as archive:
            archive.writestr('org/bytedeco/ffmpeg/macosx-x86_64/libavcodec' + extension, architecture)
            archive.writestr('example.class', b'not a native library')

    def inspect(self, command, text):
        self.assertTrue(text)
        self.assertIn(command[:2], (['file', '-b'], ['lipo', '-archs']))
        architectures = Path(command[2]).read_text()
        if command[0] == 'file':
            return f'Mach-O {architectures}\n'
        return architectures + '\n'

    def verify(self):
        with patch.object(VERIFY.subprocess, 'check_output', side_effect=self.inspect) as tool:
            with contextlib.redirect_stdout(io.StringIO()) as output:
                VERIFY.verify_app(self.app, 'x86_64')
        return tool, output.getvalue()

    def test_checks_launcher_runtime_sidecars_and_jar_libraries(self):
        tool, output = self.verify()
        self.assertEqual(8, tool.call_count)
        self.assertIn('Contents/MacOS/Metrolist', output)
        self.assertIn('libjvm.dylib', output)
        self.assertIn('ffmpeg.jar!/org/bytedeco/ffmpeg/macosx-x86_64/libavcodec.dylib', output)

    def test_rejects_wrong_or_mixed_architecture_at_each_location(self):
        for path in (self.launcher, self.runtime, self.library):
            for architecture in ('arm64', 'x86_64 arm64'):
                with self.subTest(path=path, architecture=architecture):
                    path.write_text(architecture)
                    with self.assertRaisesRegex(ValueError, 'expected only x86_64'):
                        self.verify()
                    path.write_text('x86_64')
        for extension in ('.dylib', '.jnilib'):
            with self.subTest(extension=extension):
                self.write_jar('arm64', extension)
                with self.assertRaisesRegex(ValueError, 'ffmpeg.jar!/'):
                    self.verify()

    def test_requires_launcher_and_jvm(self):
        for path, message in ((self.launcher, 'Missing launcher'), (self.runtime, 'Missing bundled libjvm')):
            with self.subTest(path=path):
                path.unlink()
                with self.assertRaisesRegex(ValueError, message):
                    self.verify()
                path.write_text('x86_64')

    def test_tool_failure_and_corrupt_jar_fail_verification(self):
        for tool in ('file', 'lipo'):
            def inspect(command, text):
                if command[0] == tool:
                    raise subprocess.CalledProcessError(1, command)
                return self.inspect(command, text)

            with self.subTest(tool=tool), patch.object(VERIFY.subprocess, 'check_output', side_effect=inspect):
                with contextlib.redirect_stdout(io.StringIO()), self.assertRaises(subprocess.CalledProcessError):
                    VERIFY.verify_app(self.app, 'x86_64')
        self.jar.write_bytes(b'broken zip')
        with self.assertRaises(zipfile.BadZipFile):
            self.verify()


class MacosBuildTest(unittest.TestCase):
    def test_checks_the_final_dmg_and_propagates_verification_and_detach_failures(self):
        script = step_script('reusable-desktop-macos.yml', 'Verify x64 DMG native architectures')
        for count, attach_status, inspection_status, detach_status in (
            (1, 0, 0, 0), (1, 0, 1, 0), (1, 0, 0, 1), (1, 1, 0, 0), (0, 0, 0, 0), (2, 0, 0, 0),
        ):
            with self.subTest(count=count, attach=attach_status, inspection=inspection_status, detach=detach_status), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                output = root / 'desktopApp/build/compose/binaries/main-release/dmg'
                output.mkdir(parents=True)
                for index in range(count):
                    (output / f'Metrolist-{index}.dmg').touch()
                tools = root / 'tools'
                tools.mkdir()
                for name, body in (
                    ('hdiutil', 'echo "$1" >> "$TOOL_LOG"\nif [[ "$1" == detach ]]; then exit "$DETACH_STATUS"; fi\nexit "$ATTACH_STATUS"'),
                    ('python3', 'printf "%s\\n" "$@" >> "$TOOL_LOG"\nexit "$INSPECTION_STATUS"'),
                ):
                    tool = tools / name
                    tool.write_text('#!/bin/bash\n' + body + '\n')
                    tool.chmod(0o755)
                result = subprocess.run(['bash', '-c', script], cwd=root, capture_output=True, text=True, env={
                    **os.environ, 'RUNNER_TEMP': str(root), 'PATH': f'{tools}:{os.environ["PATH"]}',
                    'TOOL_LOG': str(root / 'tools.log'), 'DETACH_STATUS': str(detach_status),
                    'INSPECTION_STATUS': str(inspection_status), 'ATTACH_STATUS': str(attach_status),
                })
                self.assertEqual(int(count != 1) or attach_status or inspection_status or detach_status, result.returncode, result.stderr)
                if count != 1:
                    self.assertFalse((root / 'tools.log').exists())
                    continue
                log = (root / 'tools.log').read_text().splitlines()
                self.assertEqual('attach', log[0])
                if attach_status:
                    self.assertEqual(['attach', 'detach'], log)
                    continue
                self.assertEqual('.github/scripts/verify_macos_arch.py', log[1])
                self.assertTrue(log[2].endswith('/Metrolist.app'))
                self.assertEqual(['x86_64', 'detach'], log[3:])

    def test_only_x64_restricts_toolchains_and_checks_the_gradle_jvm(self):
        script = step_script('reusable-desktop-macos.yml', 'Build macOS DMG')
        for architecture in ('x64', 'arm64'):
            with self.subTest(architecture=architecture), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                gradlew = root / 'gradlew'
                gradlew.write_text('#!/bin/bash\nprintf "%s\\n" "$@"\n')
                gradlew.chmod(0o755)
                result = subprocess.run(['bash', '-c', script], cwd=root, capture_output=True, text=True, env={
                    **os.environ, 'ARCH': architecture, 'RUNNER_TEMP': str(root), 'JAVA_HOME': '/test JDK/Contents/Home',
                })
                self.assertEqual(0, result.returncode, result.stderr)
                arguments = result.stdout.splitlines()
                self.assertEqual(':desktopApp:packageReleaseDmg', arguments[0])
                self.assertIn('--no-configuration-cache', arguments)
                init = root / 'verify-x64-jvm.gradle'
                if architecture == 'x64':
                    self.assertIn('--init-script', arguments)
                    self.assertIn('-Dorg.gradle.java.installations.auto-detect=false', arguments)
                    self.assertIn('-Dorg.gradle.java.installations.auto-download=false', arguments)
                    self.assertIn('-Dorg.gradle.java.installations.paths=/test JDK/Contents/Home', arguments)
                    self.assertIn("System.getProperty('os.arch') in ['x86_64', 'amd64']", init.read_text())
                else:
                    self.assertEqual([
                        ':desktopApp:packageReleaseDmg', '--no-daemon', '--no-configuration-cache',
                    ], arguments)
                    self.assertFalse(init.exists())


if __name__ == '__main__':
    unittest.main()

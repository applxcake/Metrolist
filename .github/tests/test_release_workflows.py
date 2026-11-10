"""Exercise release asset validation and retry source checks without network access."""

import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import textwrap
import unittest

ROOT = Path(__file__).resolve().parents[2]


def step_script(workflow, step):
    text = (ROOT / '.github/workflows' / workflow).read_text()
    body = text.split(f'- name: {step}\n', 1)[1].split('        run: |\n', 1)[1]
    lines = []
    for line in body.splitlines():
        if line and not line.startswith('          '):
            break
        lines.append(line[10:])
    return '\n'.join(lines)


class ReleaseWorkflowsTest(unittest.TestCase):
    def test_manual_pixeldrain_routes_only_requested_packages(self):
        text = (ROOT / '.github/workflows/build-desktop.yml').read_text()
        guards = dict(re.findall(r'^  (\w+):\n    name: [^\n]+\n    if: ([^\n]+)', text, re.MULTILINE))
        for event in ('push', 'pull_request', 'workflow_dispatch'):
            for windows in (False, True):
                for linux in (False, True):
                    expected = {
                        'macos': event == 'workflow_dispatch' and not windows and not linux,
                        'windows': event == 'workflow_dispatch' and windows,
                        'linux': event == 'workflow_dispatch' and linux,
                    }
                    for job, enabled in expected.items():
                        with self.subTest(event=event, windows=windows, linux=linux, job=job):
                            guard = guards[job].replace('github.event_name', repr(event)).replace(
                                'inputs.windows-pixeldrain', '1 == 1' if windows else '1 == 0'
                            ).replace('inputs.linux-pixeldrain', '1 == 1' if linux else '1 == 0').replace('!', '! ')
                            result = subprocess.run(['bash', '-c', f'[[ {guard} ]]'], capture_output=True, text=True)
                            self.assertIn(result.returncode, (0, 1), result.stderr)
                            self.assertEqual(result.returncode == 0, enabled)

    def test_linux_pixeldrain_skips_artifacts_and_preserves_release_architectures(self):
        text = (ROOT / '.github/workflows/reusable-desktop-linux.yml').read_text()
        matrix = re.search(r"fromJSON\(inputs\.upload-pixeldrain\s*&& '([^']+)'\s*\|\| '([^']+)'\)", text)
        self.assertIsNotNone(matrix)
        x64 = {'arch': 'x64', 'runner': 'blacksmith-4vcpu-ubuntu-2404'}
        arm64 = {'arch': 'arm64', 'runner': 'blacksmith-8vcpu-ubuntu-2404-arm'}
        self.assertEqual([x64], json.loads(matrix[1]))
        self.assertEqual([x64, arm64], json.loads(matrix[2]))

        artifact = text.split('      - name: Upload Linux artifact\n', 1)[1].split('      - name:', 1)[0]
        condition = re.search(r'^        if: ([^\n]+)', artifact, re.MULTILINE)[1]
        for upload_artifact in (False, True):
            for pixeldrain in (False, True):
                with self.subTest(upload_artifact=upload_artifact, pixeldrain=pixeldrain):
                    guard = condition.replace(
                        'inputs.upload-artifact', '1 == 1' if upload_artifact else '1 == 0'
                    ).replace('inputs.upload-pixeldrain', '1 == 1' if pixeldrain else '1 == 0').replace('!', '! ')
                    result = subprocess.run(['bash', '-c', f'[[ {guard} ]]'], capture_output=True, text=True)
                    self.assertIn(result.returncode, (0, 1), result.stderr)
                    self.assertEqual(result.returncode == 0, upload_artifact and not pixeldrain)

        upload = text.split('      - name: Upload Linux AppImage to Pixeldrain\n', 1)[1].split('      - name:', 1)[0]
        self.assertIn('uses: ./.github/actions/upload-pixeldrain', upload)
        self.assertIn('PIXELDRAIN_API_KEY: ${{ secrets.PIXELDRAIN_API_KEY }}', upload)
        self.assertIn('file-path: ${{ steps.package.outputs.path }}', upload)
        self.assertIn('APPIMAGE_URL: ${{ steps.pixeldrain-appimage.outputs.pixeldrain_url }}', text)

    def test_nuget_cache_tracks_sdk_and_dependencies_without_writing_on_pull_requests(self):
        text = (ROOT / '.github/workflows/reusable-desktop-windows.yml').read_text()
        writable = text.split('      - name: Cache NuGet packages\n', 1)[1].split('      - name:', 1)[0]
        read_only = text.split('      - name: Restore NuGet packages (read-only)\n', 1)[1].split('      - name:', 1)[0]
        self.assertIn('if: ${{ !inputs.cache-read-only }}', writable)
        self.assertIn('uses: actions/cache@', writable)
        self.assertIn('if: inputs.cache-read-only', read_only)
        self.assertIn('uses: actions/cache/restore@', read_only)
        self.assertEqual(writable.split('key: ')[1].strip(), read_only.split('key: ')[1].strip())
        for cache in (writable, read_only):
            self.assertIn('path: ~/.nuget/packages', cache)
            self.assertIn('runner.os', cache)
            self.assertIn('runner.arch', cache)
            self.assertIn("hashFiles('metro-wv2-helper/global.json', 'metro-wv2-helper/**/*.csproj')", cache)
            self.assertNotIn('restore-keys:', cache)
        self.assertIn('dotnet run --project tests/LoginCompletion.Tests.csproj', text)

    def test_failed_publication_retains_packages_for_retry(self):
        for workflow, job, step in (
            ('release.yml', 'cleanup-artifacts', 'Delete artifacts from this run'),
            ('tester-release.yml', 'cleanup-staging', 'Delete package staging release'),
        ):
            text = (ROOT / '.github/workflows' / workflow).read_text()
            condition = re.search(rf'(?ms)^  {job}:\n.*?^    if: ([^\n]+)$', text)[1]
            script = step_script(workflow, step)
            for failed_result in ('failure', 'cancelled', 'skipped'):
                with self.subTest(workflow=workflow, result=failed_result), tempfile.TemporaryDirectory() as directory:
                    root = Path(directory)
                    package = root / 'package'
                    package.write_bytes(b'successful build output')
                    gh = root / 'gh'
                    gh.write_text(textwrap.dedent('''\
                        #!/bin/bash
                        if [[ " $* " == *" --method DELETE "* || "$1 $2" == 'release delete' ]]; then
                          rm -f "$PACKAGE"
                        elif [[ "$1 $2" == 'release view' ]]; then
                          test -f "$PACKAGE"
                        else
                          echo 123
                        fi
                        '''))
                    gh.chmod(0o755)
                    for publication in (failed_result, 'success'):
                        # Evaluate the workflow's actual job guard before its cleanup script.
                        guard = condition.replace('always()', 'true').replace(
                            'needs.prepare.outputs.should-release', "'true'"
                        ).replace('needs.publish.result', repr(publication))
                        result = subprocess.run(
                            ['bash', '-c', f'if [[ {guard} ]]; then\n{script}\nfi'],
                            cwd=root, capture_output=True, text=True, env={
                                **os.environ, 'PATH': f'{root}:{os.environ["PATH"]}',
                                'PACKAGE': str(package), 'GITHUB_REPOSITORY': 'test/repo',
                                'GITHUB_RUN_ID': '123', 'STAGING_RELEASE_TAG': 'tester-package-staging',
                            },
                        )
                        self.assertEqual(0, result.returncode, result.stderr)
                        self.assertEqual(publication != 'success', package.exists())
                        if package.exists():
                            self.assertEqual(b'successful build output', package.read_bytes())

    def test_stable_release_requires_and_checksums_ipa(self):
        script = step_script('release.yml', 'Validate and checksum release assets')
        assets = [
            'Metrolist-KMP.apk',
            'Metrolist-KMP-mapping.txt',
            'Metrolist-Desktop-Windows.zip',
            'metrolist-installer-windows-x64-14.0.0.exe',
            'metrolist-desktop-linux-x64-14.0.0.AppImage',
            'metrolist-desktop-linux-arm64-14.0.0.AppImage',
            'metrolist-desktop-macos-arm64-14.0.0.dmg',
            'metrolist-desktop-macos-x64-14.0.0.dmg',
        ]
        for include_ipa in (False, True):
            with self.subTest(include_ipa=include_ipa), tempfile.TemporaryDirectory() as directory:
                output = Path(directory) / 'release-assets'
                output.mkdir()
                for name in assets + (['Metrolist.ipa'] if include_ipa else []):
                    (output / name).write_bytes(b'package')
                result = subprocess.run(
                    ['bash', '-c', script], cwd=directory,
                    env={**os.environ, 'APP_VERSION': '14.0.0'}, capture_output=True, text=True,
                )
                self.assertEqual(result.returncode == 0, include_ipa, result.stderr)
                if include_ipa:
                    self.assertIn('Metrolist.ipa', (output / 'SHA256SUMS').read_text())
                else:
                    self.assertIn('Missing release asset: release-assets/Metrolist.ipa', result.stderr)

    def test_manual_retry_accepts_release_fixes_but_requires_main_and_matching_version(self):
        script = step_script('tester-release.yml', 'Resolve release range')
        version_commit = 'a' * 40
        newer_commit = 'b' * 40
        for event, revision, ref, requested, error in (
            ('workflow_dispatch', version_commit, 'refs/heads/main', '14.0.0-b2', None),
            ('workflow_dispatch', newer_commit, 'refs/heads/main', '14.0.0-b2', None),
            ('workflow_dispatch', newer_commit, 'refs/heads/main', '14.0.0-b1', 'does not match appVersion'),
            ('workflow_dispatch', newer_commit, 'refs/heads/fix/release', '14.0.0-b2', 'only run from the main branch'),
            ('push', version_commit, 'refs/heads/main', '', None),
        ):
            with self.subTest(event=event, revision=revision, ref=ref, requested=requested), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                (root / 'gradle.properties').write_text('appVersion=14.0.0-b2\n')
                git = root / 'git'
                git.write_text(textwrap.dedent(f'''\
                    #!/bin/bash
                    case "$1" in
                      log)
                        if [[ " $* " == *" -1 "* ]]; then echo '{version_commit}'; fi
                        ;;
                      show) echo 'appVersion=14.0.0-b1' ;;
                      rev-list) echo '{'c' * 40}' ;;
                      *) exit 99 ;;
                    esac
                    '''))
                git.chmod(0o755)
                result = subprocess.run(['bash', '-c', script], cwd=root, capture_output=True, text=True, env={
                    **os.environ, 'PATH': f'{root}:{os.environ["PATH"]}',
                    'GITHUB_REF': ref, 'GITHUB_SHA': revision,
                    'EVENT_NAME': event, 'REQUESTED_VERSION': requested,
                    'BEFORE_SHA': 'd' * 40, 'GITHUB_OUTPUT': str(root / 'output'),
                    'GITHUB_STEP_SUMMARY': str(root / 'summary'),
                })
                self.assertEqual(result.returncode == 0, error is None, result.stderr)
                if error is None:
                    self.assertIn('should-release=true', (root / 'output').read_text())
                    self.assertIn(f'..{revision[:8]}', (root / 'summary').read_text())
                else:
                    self.assertIn(error, result.stderr)
                    self.assertFalse((root / 'output').exists())


if __name__ == '__main__':
    unittest.main()

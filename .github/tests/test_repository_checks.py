"""Ensure edits to repository checks and their tooling inputs trigger verification."""

from fnmatch import fnmatchcase
from pathlib import Path
import re
import unittest

WORKFLOW = Path(__file__).resolve().parents[1] / 'workflows/verify-repository-checks.yml'


class RepositoryChecksTest(unittest.TestCase):
    def test_android_generator_changes_trigger_its_check(self):
        workflow = (WORKFLOW.parent / 'build-android.yml').read_text()
        for event in ('push', 'pull_request'):
            block = re.search(rf'(?ms)^  {event}:\n(.*?)(?=^  \w|^\w|\Z)', workflow)[1]
            patterns = re.findall(r"^      - '([^']+)'$", block, re.MULTILINE)
            for path in ('androidApp/build.gradle.kts', 'scripts/test_generate_android_strings.py'):
                self.assertTrue(any(fnmatchcase(path, pattern) for pattern in patterns), path)
        reusable = (WORKFLOW.parent / 'reusable-android-build.yml').read_text()
        self.assertIn('run: python3 scripts/test_generate_android_strings.py', reusable)

    def test_dmg_packaging_changes_trigger_desktop_checks(self):
        workflow = (WORKFLOW.parent / 'build-desktop.yml').read_text()
        for event in ('push', 'pull_request'):
            block = re.search(rf'(?ms)^  {event}:\n(.*?)(?=^  \w|^\w|\Z)', workflow)[1]
            patterns = re.findall(r"^      - '([^']+)'$", block, re.MULTILINE)
            for path in ('desktopApp/packaging-integrity.gradle.kts', 'scripts/test_dmg_packaging.py'):
                self.assertTrue(any(fnmatchcase(path, pattern) for pattern in patterns), path)
        reusable = (WORKFLOW.parent / 'reusable-desktop-verify.yml').read_text()
        self.assertIn('python3 scripts/test_dmg_packaging.py', reusable)

    def test_checks_and_tooling_inputs_trigger_both_events(self):
        workflow = WORKFLOW.read_text()
        commands = set(re.findall(r'^          python3 (\S+)\s*$', workflow, re.MULTILINE))
        self.assertIn('scripts/check_translation_mechanics.py', commands)
        self.assertIn('scripts/test_translation_mechanics.py', commands)
        self.assertIn('scripts/test_build_ios.py', commands)
        self.assertIn('scripts/test_metromem.py', commands)
        self.assertIn('.github/tests/test_repository_checks.py', commands)
        inputs = commands | {
            'scripts/ios_version.sh',
            'scripts/build_ios.sh',
            'scripts/build_appimage.sh',
            'scripts/generate_distribution.py',
            'scripts/propose_distribution.py',
            'packaging/winget/MetrolistGroup.Metrolist.yaml.in',
            'packaging/homebrew/metrolist.rb.in',
            'packaging/nix/package.nix',
            'packaging/flatpak/com.metrolist.desktop.json.in',
            'flake.nix',
            'shared/src/commonMain/composeResources/values/strings.xml',
            'shared/src/commonMain/composeResources/values-b+hi+Latn/strings.xml',
            'scripts/metromem',
            'desktopApp/packaging-launchers.gradle.kts',
            '.github/actions/upload-desktop-sentry/verify_metadata.py',
            '.github/scripts/llm-triage.cjs',
            '.github/scripts/llm-triage.test.cjs',
            '.githooks/pre-commit',
            '.githooks/commit-msg',
        }
        for event in ('push', 'pull_request'):
            block = re.search(rf'(?ms)^  {event}:\n(.*?)(?=^  \w|^\w|\Z)', workflow)[1]
            patterns = re.findall(r"^      - '([^']+)'$", block, re.MULTILINE)
            for path in inputs:
                with self.subTest(event=event, path=path):
                    self.assertTrue(any(fnmatchcase(path, pattern) for pattern in patterns), path)


if __name__ == '__main__':
    unittest.main()

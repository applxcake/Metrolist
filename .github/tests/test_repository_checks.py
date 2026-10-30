"""Ensure edits to repository checks and their tooling inputs trigger verification."""

from fnmatch import fnmatchcase
from pathlib import Path
import re
import unittest

WORKFLOW = Path(__file__).resolve().parents[1] / 'workflows/verify-repository-checks.yml'


class RepositoryChecksTest(unittest.TestCase):
    def test_checks_and_tooling_inputs_trigger_both_events(self):
        workflow = WORKFLOW.read_text()
        commands = set(re.findall(r'^          python3 (\S+)\s*$', workflow, re.MULTILINE))
        self.assertIn('scripts/test_import_official_translations.py', commands)
        self.assertIn('scripts/test_build_ios.py', commands)
        self.assertIn('scripts/test_metromem.py', commands)
        self.assertIn('.github/tests/test_repository_checks.py', commands)
        inputs = commands | {
            'scripts/ios_version.sh',
            'scripts/build_ios.sh',
            'scripts/build_appimage.sh',
            'scripts/import_official_translations.py',
            'scripts/kmp_only_base_strings.xml',
            'scripts/kmp_translations.json',
            'scripts/metromem',
            'desktopApp/packaging-launchers.gradle.kts',
            '.github/actions/upload-desktop-sentry/verify_metadata.py',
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

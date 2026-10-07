"""Exercise tester release ordering for custom and legacy suffixes."""

import re
import subprocess
import unittest
from pathlib import Path


class TesterReleaseVersionTest(unittest.TestCase):
    def test_forward_versions(self):
        workflow = (Path(__file__).resolve().parents[1] / ".github/workflows/tester-release.yml").read_text()
        function = re.search(r"(?ms)^          is_forward_version\(\) \{\n.*?^          \}", workflow)
        self.assertIsNotNone(function)
        script = "\n".join(line[10:] for line in function.group().splitlines())
        for previous, current, expected in (
            ("14.0.0-b2", "14.0.0-b3", True),
            ("14.0.0-b3", "14.0.0-b2", False),
            ("14.0.0-b3", "14.0.0-rc.test-42", True),
            ("14.0.0-rc.test-42", "14.0.0-custom", True),
            ("14.0.0-custom", "14.0.0-custom", False),
            ("14.0.0-custom", "14.0.0", True),
            ("14.0.0", "14.0.0-custom", True),
            ("14.0.0", "14.0.0", False),
            ("14.0.0-custom", "14.1.0-anything", True),
            ("14.1.0-custom", "14.0.0-other", False),
            ("bad", "14.0.0-custom", False),
        ):
            with self.subTest(previous=previous, current=current):
                result = subprocess.run(["bash", "-c", script + '\nis_forward_version "$1" "$2"', "--", previous, current])
                self.assertEqual(result.returncode == 0, expected)


if __name__ == "__main__":
    unittest.main()

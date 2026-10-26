#!/usr/bin/env python3
"""Exercise autofix against real temporary Git repositories."""

from pathlib import Path
import os
import subprocess
import sys
import tempfile
import unittest

from ktlint_autofix import KTLINT_VERSION, check_version, format_files, git, kotlin_files, publish


class AutofixTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name).resolve()
        git(self.root, "init", "--quiet")
        git(self.root, "config", "user.name", "Autofix test")
        git(self.root, "config", "user.email", "autofix@example.invalid")
        self.write("changed.kt", "before\n")
        self.write("unchanged.kt", "before\n")
        self.write("deleted.kt", "before\n")
        self.base = self.commit()
        self.write("changed.kt", "bad formatting\n")
        self.write("new [file].kts", "bad formatting\n")
        self.write("notes.txt", "bad formatting\n")
        self.write("module/build/generated/Generated.kt", "bad formatting\n")
        self.write("metroproto/Vendor.kt", "bad formatting\n")
        (self.root / "deleted.kt").unlink()
        self.head = self.commit()
        formatter_directory = tempfile.TemporaryDirectory()
        self.addCleanup(formatter_directory.cleanup)
        self.formatter = Path(formatter_directory.name) / "formatter.py"
        self.formatter.write_text(
            "import sys\n"
            "from pathlib import Path\n"
            "assert sys.argv[1:] == ['--log-level=none', '--format', '--patterns-from-stdin=']\n"
            "for raw in sys.stdin.buffer.read().split(b'\\0'):\n"
            "    if raw:\n"
            "        p = Path(raw.decode())\n"
            "        p.write_bytes(p.read_bytes().replace(b'bad formatting', b'formatted'))\n"
        )

    def write(self, path, content):
        target = self.root / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(content)

    def commit(self):
        git(self.root, "add", "--all")
        git(self.root, "commit", "--quiet", "-m", "Fixture")
        return git(self.root, "rev-parse", "HEAD").decode().strip()

    def test_only_tracked_repository_kotlin_files_are_formatted_and_staged(self):
        files = format_files(self.root, self.head, [sys.executable, str(self.formatter)])

        self.assertEqual(["changed.kt", "new [file].kts", "unchanged.kt"], files)
        self.assertEqual("formatted\n", (self.root / "new [file].kts").read_text())
        self.assertEqual("before\n", (self.root / "unchanged.kt").read_text())
        self.assertEqual("bad formatting\n", (self.root / "notes.txt").read_text())
        self.assertEqual("bad formatting\n", (self.root / "module/build/generated/Generated.kt").read_text())
        self.assertEqual("bad formatting\n", (self.root / "metroproto/Vendor.kt").read_text())
        staged = git(self.root, "diff", "--cached", "--name-only", "-z").decode().split("\0")
        self.assertEqual(["changed.kt", "new [file].kts", ""], staged)
        self.assertEqual(self.head, git(self.root, "rev-parse", "HEAD").decode().strip())

    def test_a_formatted_revision_produces_no_staged_changes(self):
        command = [sys.executable, str(self.formatter)]
        format_files(self.root, self.head, command)
        head = self.commit()

        format_files(self.root, head, command)

        self.assertEqual(b"", git(self.root, "diff", "--cached"))

    def test_unfixable_error_does_not_stage_changes(self):
        self.formatter.write_text("raise SystemExit(1)\n")

        with self.assertRaises(subprocess.CalledProcessError):
            format_files(self.root, self.head, [sys.executable, str(self.formatter)])

        self.assertEqual(b"", git(self.root, "diff", "--cached"))
        self.assertEqual("bad formatting\n", (self.root / "changed.kt").read_text())

    def test_newer_head_is_not_formatted(self):
        self.write("notes.txt", "new revision\n")
        newer_head = self.commit()
        with self.assertRaisesRegex(ValueError, "pushed revision"):
            format_files(self.root, self.head, [sys.executable, str(self.formatter)])
        self.assertEqual(newer_head, git(self.root, "rev-parse", "HEAD").decode().strip())

    def test_existing_work_is_not_staged(self):
        self.write("notes.txt", "local changes\n")
        with self.assertRaisesRegex(ValueError, "clean checkout"):
            format_files(self.root, self.head, [sys.executable, str(self.formatter)])
        self.assertEqual(b"", git(self.root, "diff", "--cached"))

    def test_symlinks_are_rejected(self):
        (self.root / "linked.kt").symlink_to("notes.txt")
        head = self.commit()

        with self.assertRaisesRegex(ValueError, "non-regular"):
            kotlin_files(self.root)
        self.assertEqual("bad formatting\n", (self.root / "notes.txt").read_text())

    def test_renames_select_the_destination_and_other_branches_are_not_formatted(self):
        git(self.root, "mv", "changed.kt", "renamed.kt")
        head = self.commit()
        git(self.root, "checkout", "--quiet", "--detach", self.base)
        self.write("base-only.kt", "before\n")
        new_base = self.commit()
        git(self.root, "checkout", "--quiet", "--detach", head)

        self.assertEqual(["new [file].kts", "renamed.kt", "unchanged.kt"], kotlin_files(self.root))

    def test_version_drift_is_rejected(self):
        self.write("build.gradle.kts", 'configure<KtlintExtension> { version.set("other") }')
        with self.assertRaisesRegex(ValueError, "version and workflow checksum"):
            check_version(self.root)

    def test_repository_uses_the_pinned_version(self):
        root = Path(__file__).resolve().parents[1]
        check_version(root)
        workflow = (root / ".github/workflows/ktlint-autofix.yml").read_text()
        self.assertIn(f"/releases/download/{KTLINT_VERSION}/ktlint", workflow)

    def add_remote(self):
        remote_directory = tempfile.TemporaryDirectory()
        self.addCleanup(remote_directory.cleanup)
        remote = Path(remote_directory.name) / "origin.git"
        git(self.root, "init", "--bare", "--quiet", str(remote))
        git(self.root, "remote", "add", "origin", str(remote))
        git(self.root, "push", "--quiet", "origin", "HEAD:refs/heads/main")
        return remote

    def test_no_changes_do_not_create_a_commit_or_push(self):
        remote = self.add_remote()
        self.assertFalse(publish(self.root, self.head))
        self.assertEqual(self.head, git(self.root, "rev-parse", "HEAD").decode().strip())
        self.assertEqual(self.head, git(remote, "rev-parse", "main").decode().strip())

    def test_unrelated_staged_files_are_not_published(self):
        remote = self.add_remote()
        self.write("notes.txt", "unrelated work\n")
        git(self.root, "add", "notes.txt")

        with self.assertRaisesRegex(ValueError, "Only tracked Kotlin"):
            publish(self.root, self.head)

        self.assertEqual(self.head, git(remote, "rev-parse", "main").decode().strip())
        self.assertEqual(self.head, git(self.root, "rev-parse", "HEAD").decode().strip())

    def test_formatting_creates_one_normal_commit_and_a_second_pass_does_not_push(self):
        remote = self.add_remote()
        command = [sys.executable, str(self.formatter)]
        format_files(self.root, self.head, command)

        self.assertTrue(publish(self.root, self.head))

        formatted_head = git(self.root, "rev-parse", "HEAD").decode().strip()
        self.assertEqual(formatted_head, git(remote, "rev-parse", "main").decode().strip())
        self.assertEqual(self.head, git(self.root, "rev-parse", "HEAD^").decode().strip())
        self.assertEqual(b"changed.kt\nnew [file].kts\n", git(self.root, "diff", "HEAD^", "HEAD", "--name-only"))
        format_files(self.root, formatted_head, command)
        self.assertFalse(publish(self.root, formatted_head))
        self.assertEqual(formatted_head, git(remote, "rev-parse", "main").decode().strip())

    def test_newer_remote_main_is_not_overwritten_or_committed_on_top_of(self):
        remote = self.add_remote()
        self.write("notes.txt", "new remote revision\n")
        newer = self.commit()
        git(self.root, "push", "--quiet", "origin", "HEAD:refs/heads/main")
        git(self.root, "checkout", "--quiet", "--detach", self.head)
        format_files(self.root, self.head, [sys.executable, str(self.formatter)])

        self.assertFalse(publish(self.root, self.head))
        self.assertEqual(self.head, git(self.root, "rev-parse", "HEAD").decode().strip())
        self.assertEqual(newer, git(remote, "rev-parse", "main").decode().strip())


@unittest.skipUnless(os.environ.get("KTLINT_JAR"), "Set KTLINT_JAR to run the real formatter integration")
class RealFormatterTest(unittest.TestCase):
    def test_batch_formatting_respects_editorconfig_and_literal_paths(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory).resolve()
            git(root, "init", "--quiet")
            git(root, "config", "user.name", "Autofix integration")
            git(root, "config", "user.email", "autofix@example.invalid")
            (root / ".editorconfig").write_text("root = true\n[*.kt]\nindent_size = 2\n")
            git(root, "add", ".")
            git(root, "commit", "--quiet", "-m", "Base")
            base = git(root, "rev-parse", "HEAD").decode().strip()
            source = root / "dir [files]" / "Sample.kt"
            source.parent.mkdir()
            source.write_text('fun sample( ){\nprintln("value")\n}\n')
            git(root, "add", ".")
            git(root, "commit", "--quiet", "-m", "Unformatted Kotlin")
            head = git(root, "rev-parse", "HEAD").decode().strip()
            java = str(Path(os.environ["JAVA_HOME"]) / "bin/java") if os.environ.get("JAVA_HOME") else "java"
            formatter = [java, "-jar", str(Path(os.environ["KTLINT_JAR"]).resolve())]

            format_files(root, head, formatter)

            self.assertEqual('fun sample() {\n  println("value")\n}\n', source.read_text())
            self.assertEqual(b"dir [files]/Sample.kt\n", git(root, "diff", "--cached", "--name-only"))
            git(root, "commit", "--quiet", "-m", "Formatting")
            head = git(root, "rev-parse", "HEAD").decode().strip()
            format_files(root, head, formatter)
            self.assertEqual(b"", git(root, "diff", "--cached"))


if __name__ == "__main__":
    unittest.main()

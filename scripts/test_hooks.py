#!/usr/bin/env python3
"""Exercise the pre-commit hook without committing or touching the real worktree."""
from pathlib import Path
import subprocess
import tempfile


hook = Path(__file__).resolve().parents[1] / ".githooks/pre-commit"
with tempfile.TemporaryDirectory() as directory:
    root = Path(directory)

    def git(*args):
        return subprocess.run(["git", *args], cwd=root, check=True, capture_output=True).stdout

    git("init", "--quiet")
    staged = root / "staged.txt"
    unstaged = root / "unstaged.txt"
    staged.write_text("staged\n")
    unstaged.write_text("saved\n")
    git("add", "staged.txt", "unstaged.txt")
    staged.write_text("staged\nworking copy\n")
    unstaged.write_text("unsaved\n")
    before = git("ls-files", "--stage")
    assert subprocess.run([str(hook)], cwd=root, check=False).returncode == 0
    assert git("ls-files", "--stage") == before
    assert staged.read_text() == "staged\nworking copy\n" and unstaged.read_text() == "unsaved\n"

    staged.write_text("trailing whitespace \n")
    git("add", "staged.txt")
    before = git("ls-files", "--stage")
    assert subprocess.run([str(hook)], cwd=root, check=False, capture_output=True).returncode != 0
    assert git("ls-files", "--stage") == before
    assert unstaged.read_text() == "unsaved\n"

assert not (hook.parent / "pre-push").exists()
assert not (hook.parent / "git").exists()
print("Git hook safety checks passed")

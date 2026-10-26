#!/usr/bin/env python3
"""Format tracked Kotlin files and publish a correction only when needed."""

import argparse
from pathlib import Path
import os
import re
import subprocess


KTLINT_VERSION = "1.8.0"


def git(root: Path, *args: str) -> bytes:
    return subprocess.check_output(["git", "-C", str(root), *args])


def check_version(root: Path) -> None:
    build = (root / "build.gradle.kts").read_text()
    match = re.search(r"configure<KtlintExtension>\s*\{\s*version\.set\(\"([^\"]+)\"\)", build)
    if match is None or match[1] != KTLINT_VERSION:
        raise ValueError("Update the autofix ktlint version and workflow checksum to match build.gradle.kts")


def kotlin_files(root: Path) -> list[str]:
    paths = git(root, "ls-files", "-z")
    selected = []
    for raw_path in paths.split(b"\0"):
        if not raw_path:
            continue
        path = raw_path.decode("utf-8")
        relative = Path(path)
        if relative.suffix not in {".kt", ".kts"}:
            continue
        if "build" in relative.parts or relative.parts[0] == "metroproto":
            continue
        absolute = root / relative
        if absolute.is_symlink() or absolute.resolve() != absolute or not absolute.is_file():
            raise ValueError(f"Refusing to format a non-regular repository file: {path!r}")
        selected.append(path)
    return selected


def format_files(root: Path, head: str, formatter: list[str]) -> list[str]:
    if git(root, "rev-parse", "HEAD").decode().strip() != head:
        raise ValueError("Checkout no longer matches the pushed revision")
    if git(root, "status", "--porcelain", "--untracked-files=no"):
        raise ValueError("Autofix requires a clean checkout")
    files = kotlin_files(root)
    if files:
        subprocess.run(
            [*formatter, "--log-level=none", "--format", "--patterns-from-stdin="],
            cwd=root,
            input=b"\0".join(path.encode("utf-8") for path in files) + b"\0",
            check=True,
        )
        subprocess.run(["git", "-C", str(root), "add", "--", *files], check=True)
    return files


def publish(root: Path, head: str) -> bool:
    staged = git(root, "diff", "--cached", "--name-only", "-z")
    if not staged:
        print("No formatting changes needed")
        return False
    allowed = set(kotlin_files(root))
    if any(path.decode("utf-8") not in allowed for path in staged.split(b"\0") if path):
        raise ValueError("Only tracked Kotlin formatting may be published")
    if git(root, "rev-parse", "HEAD").decode().strip() != head:
        raise ValueError("Checkout no longer matches the pushed revision")
    remote = git(root, "ls-remote", "origin", "refs/heads/main").decode().split()
    if not remote or remote[0] != head:
        print("main changed during formatting; leaving the newer revision untouched")
        return False
    git(root, "diff", "--cached", "--check")
    subprocess.run(["git", "-C", str(root), "commit", "-m", "style: apply ktlint formatting"], check=True)
    subprocess.run(["git", "-C", str(root), "push", "origin", "HEAD:refs/heads/main"], check=True)
    return True


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--head", required=True)
    parser.add_argument("--ktlint", type=Path)
    parser.add_argument("--publish", action="store_true")
    args = parser.parse_args()
    root = Path(git(Path.cwd(), "rev-parse", "--show-toplevel").decode().strip()).resolve()
    if args.publish:
        output_path = os.environ["GITHUB_OUTPUT"]
        changed = publish(root, args.head)
        with open(output_path, "a") as output:
            output.write(f"changed={str(changed).lower()}\n")
        return
    if not args.ktlint:
        parser.error("Formatting requires --ktlint")
    check_version(root)
    files = format_files(root, args.head, ["java", "-jar", str(args.ktlint.resolve())])
    print(f"Checked {len(files)} tracked Kotlin files")


if __name__ == "__main__":
    main()

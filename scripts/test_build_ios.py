#!/usr/bin/env python3
"""Check iOS build configurations without invoking Xcode or touching build outputs."""
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile


def main():
    callers = []
    for workflow in (Path(__file__).resolve().parents[1] / ".github/workflows").glob("*.yml"):
        text = "\n".join(line for line in workflow.read_text().splitlines() if not line.lstrip().startswith("#"))
        for job in re.split(r"(?m)^  [\w-]+:\s*$", text):
            if "    uses: ./.github/workflows/reusable-ios-build.yml" not in job:
                continue
            callers.append(workflow.name)
            for secret in ("LASTFM_API_KEY", "LASTFM_SECRET"):
                assert f"      {secret}: ${{{{ secrets.{secret} }}}}" in job, (workflow.name, secret)
    assert callers, "No iOS workflow callers checked"
    with tempfile.TemporaryDirectory() as directory:
        root = Path(directory)
        (root / "scripts").mkdir()
        (root / "bin").mkdir()
        script = root / "scripts/build_ios.sh"
        shutil.copy2(Path(__file__).with_name("build_ios.sh"), script)
        xcode = root / "bin/xcodebuild"
        xcode.write_text('#!/bin/sh\nprintf "%s\\n" "$@" > "$BUILD_TEST_ARGS"\nexit 77\n')
        xcode.chmod(0o755)
        args_file = root / "arguments"
        env = dict(os.environ, PATH=f'{root / "bin"}:{os.environ["PATH"]}', BUILD_TEST_ARGS=str(args_file))
        for option, configuration, command in (
            ("--ipa", "Release", "archive"),
            ("--release", "Release", "archive"),
            ("--sim", "Debug", "build"),
            ("--device", "Debug", "build"),
        ):
            result = subprocess.run(["bash", str(script), option], env=env, capture_output=True, text=True)
            assert result.returncode == 77, (option, result.stdout, result.stderr)
            args = args_file.read_text().splitlines()
            assert args[0] == command, (option, args)
            assert args[args.index("-configuration") + 1] == configuration, (option, args)
    print("iOS build configuration checks passed")


if __name__ == "__main__":
    main()

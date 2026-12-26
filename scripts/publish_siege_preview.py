"""Publish the already-tested Android scene while the remaining acceptance suite continues."""
import json
import os
import shutil
import subprocess
import tempfile
from pathlib import Path


def git(*args, cwd=None):
    return subprocess.check_output(["git", *args], cwd=cwd, stderr=subprocess.PIPE, text=True)


def main():
    source = os.environ["GITHUB_SHA"]
    branch = "artifacts/siege-preview-" + source[:8]
    files = ["Game-revision-siege-3d-Android.png", "Game-revision-siege-3d-light-second-Android.png"]
    assert all(Path(name).is_file() for name in files)
    with tempfile.TemporaryDirectory(prefix="siege-preview-") as temp:
        work = Path(temp, "checkout")
        git("worktree", "add", "--detach", str(work), source)
        try:
            for name in files:
                shutil.copyfile(name, work / name)
            (work / "Siege-Preview-Provenance.json").write_text(json.dumps({
                "source": os.environ.get("ARENA_APK_SOURCE_SHA", source),
                "validation_source": source,
                "scene_check": "passed",
                "full_android_acceptance": "pending",
                "android_api": 35,
                "synthetic_debug_fixture": True,
            }, indent=2))
            git("config", "user.name", "github-actions[bot]", cwd=work)
            git("config", "user.email", "41898282+github-actions[bot]@users.noreply.github.com", cwd=work)
            git("add", "--", *files, "Siege-Preview-Provenance.json", cwd=work)
            git("commit", "-m", "Android sculpted board preview; full acceptance pending [skip ci]", cwd=work)
            git("push", "origin", "HEAD:refs/heads/" + branch, cwd=work)
        finally:
            git("worktree", "remove", "--force", str(work))
    print("::notice::Android board preview: https://github.com/" + os.environ["GITHUB_REPOSITORY"] + "/tree/" + branch)


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        # This is an early preview only; the normal final evidence upload remains mandatory.
        print("::warning::Early board preview could not be published: " + type(exc).__name__)

"""Skip Android work only for known local tooling and documentation in PR merge commits."""
import os
import subprocess


LOCAL_FILES = {
    b"README.md",
    b"scripts/check-local.sh",
    b"scripts/android-env.sh",
    b"scripts/test_local_tools.py",
    b"scripts/test_android_env.py",
}


def needs_android(base, head):
    if not base or not head:
        return True
    try:
        # Check the synthetic merge itself, including any conflict resolution.
        parents = subprocess.check_output(["git", "show", "-s", "--format=%P", "HEAD"])
        if parents.decode().split() != [base, head]:
            return True
        diff = subprocess.check_output(
            ["git", "diff", "--no-renames", "--name-only", "-z", "HEAD^1", "HEAD"]
        )
    except (OSError, subprocess.CalledProcessError):
        return True
    # Count both paths of a rename. Never split filenames on whitespace or newlines.
    paths = diff.rstrip(b"\0").split(b"\0")
    return any(
        path not in LOCAL_FILES and not path.startswith((b"docs/", b"Screenshots/"))
        for path in paths
    )


if __name__ == "__main__":
    full = os.getenv("GITHUB_EVENT_NAME") != "pull_request" or needs_android(
        os.getenv("BASE_SHA"), os.getenv("HEAD_SHA")
    )
    print(f"android={str(full).lower()}")

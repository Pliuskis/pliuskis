#!/usr/bin/env python3
"""
Open the feature's pull request. Only the CodeReviewer runs this.

Refuses unless every epic is VERIFIED and every story is DONE, every file is
named explicitly, no file looks like a secret, and the branch is not the base
branch. Commits only the named files, pushes the feature branch, opens the pull
request (or returns the open one) and records it in
<output_dir>/<feature>/pull_request.json. It never merges and never force-pushes.

CLI:
    python _tools/create_pull_request.py --feature add_dark_mode \\
        --title "Add dark mode" --body-file _output/add_dark_mode/pull_request.md \\
        --files src/theme.py tests/test_theme.py [--dry-run]

Output (JSON on stdout):
    {"success": true, "url": "...", "branch": "...", "base": "...", "files": [...], "left_out": [...]}

`left_out` lists changed files that were not named. They stay uncommitted.
Exit codes: 0 success, 1 refused or failed.
"""

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

import yaml

SECRET = re.compile(
    r"(^|/)(\.env(\..*)?|secrets\.properties|wifi_secrets\.py|Secrets\.xcconfig|terraform\.tfvars|backend\.hcl"
    r"|google-services\.json|GoogleService-Info\.plist|credentials(\.json)?|id_(rsa|ed25519)"
    r"|[^/]+\.(pem|p8|p12|key|der|crt|jks|keystore|tfstate|tfplan|mobileprovision))$",
    re.IGNORECASE,
)
TEMPLATE = re.compile(r"example|template|sample", re.IGNORECASE)
TRAILER = "Co-Authored-By: Claude <noreply@anthropic.com>"


class Refused(Exception):
    pass


def run(*command, check=True):
    result = subprocess.run(command, capture_output=True, text=True)
    if check and result.returncode != 0:
        raise Refused(f"{' '.join(command[:3])} failed: {(result.stderr or result.stdout).strip()[-800:]}")
    return result


def git(*args, check=True):
    return run("git", *args, check=check)


def load_config():
    for folder in [Path.cwd(), *Path.cwd().parents]:
        path = folder / "sage-config.yaml"
        if path.exists():
            return yaml.safe_load(path.read_text(encoding="utf-8")) or {}
    raise Refused("sage-config.yaml not found")


def unfinished(feature_dir):
    problems = []
    for folder, pattern, wanted in (("epics", "EPIC-*.yaml", "VERIFIED"), ("stories", "STORY-*.yaml", "DONE")):
        files = sorted((feature_dir / folder).glob(pattern))
        if not files:
            problems.append(f"no {folder} found")
        for path in files:
            status = (yaml.safe_load(path.read_text(encoding="utf-8")) or {}).get("status")
            if status != wanted:
                problems.append(f"{path.stem} is {status}, needs {wanted}")
    return problems


def changed_files():
    fields = git("status", "--porcelain=v1", "-z", "--untracked-files=all", "--no-renames").stdout.split("\0")
    return {field[3:] for field in fields if field}


def committed_files(base):
    result = git("diff", "--name-only", "-z", f"origin/{base}...HEAD", check=False)
    if result.returncode != 0:
        raise Refused(f"cannot compare with origin/{base}: {result.stderr.strip()}")
    return {name for name in result.stdout.split("\0") if name}


def feature_branch(feature, base):
    current = git("branch", "--show-current").stdout.strip()
    if current and current not in {base, "main", "master"}:
        return current, False
    return f"feature/{feature.replace('_', '-')}", True


def open_pull_request(args):
    config = load_config()
    feature_dir = Path((config.get("paths") or {}).get("output_dir", "_output")) / args.feature
    record = feature_dir / "pull_request.json"
    base = (config.get("pull_request") or {}).get("base")
    if not base:
        raise Refused("pull_request.base is not set in sage-config.yaml")
    problems = unfinished(feature_dir)
    if problems:
        raise Refused("feature is not finished: " + "; ".join(problems))
    body = Path(args.body_file).read_text(encoding="utf-8").strip()
    if not body:
        raise Refused("the pull request body is empty")

    root = Path(git("rev-parse", "--show-toplevel").stdout.strip()).resolve()
    if root != Path.cwd().resolve():
        raise Refused(f"run this from the repository root: {root}")
    changed = changed_files()
    files = sorted(set(args.files))
    unknown = [name for name in files if name not in changed]
    if unknown:
        raise Refused("not changed in the working tree: " + ", ".join(unknown))
    branch, create = feature_branch(args.feature, base)
    earlier = committed_files(base)
    if not files and not earlier:
        raise Refused("nothing to put in the pull request")
    if create and earlier:
        raise Refused(f"local {base} has commits that are not on origin/{base}")
    secret = sorted(name for name in {*files, *earlier} if SECRET.search(name) and not TEMPLATE.search(Path(name).name))
    if secret:
        raise Refused("these files look like secrets: " + ", ".join(secret))
    result = {
        "success": True, "url": None, "branch": branch, "base": base, "files": files,
        "already_committed": sorted(earlier), "left_out": sorted(changed - set(files)), "dry_run": args.dry_run,
    }
    if args.dry_run:
        return result

    if create:
        git("switch", "-c", branch)
    if files:
        git("add", "-A", "--", *files)
        git("commit", "--only", "-m", f"{args.title}\n\n{TRAILER}", "--", *files)
    git("push", "-u", "origin", f"HEAD:refs/heads/{branch}")
    existing = run("gh", "pr", "list", "--head", branch, "--state", "open", "--json", "url", "--jq", ".[0].url // empty").stdout.strip()
    if existing:
        result["url"] = existing
    else:
        output = run("gh", "pr", "create", "--base", base, "--head", branch, "--title", args.title, "--body", body).stdout
        found = re.search(r"https://\S+/pull/\d+", output)
        if not found:
            raise Refused(f"gh did not return a pull request link: {output.strip()}")
        result["url"] = found.group(0)
    record.write_text(json.dumps({"url": result["url"], "branch": branch, "base": base}, indent=2) + "\n", encoding="utf-8")
    return result


def main():
    parser = argparse.ArgumentParser(description="Open the pull request for a verified feature.")
    parser.add_argument("--feature", required=True)
    parser.add_argument("--title", required=True)
    parser.add_argument("--body-file", required=True)
    parser.add_argument("--files", nargs="*", default=[], help="Every changed file that belongs to the feature")
    parser.add_argument("--dry-run", action="store_true", help="Check everything and change nothing")
    args = parser.parse_args()
    try:
        result = open_pull_request(args)
    except (Refused, OSError, yaml.YAMLError) as error:
        result = {"success": False, "error": str(error)}
    print(json.dumps(result, indent=2))
    sys.exit(0 if result["success"] else 1)


if __name__ == "__main__":
    main()

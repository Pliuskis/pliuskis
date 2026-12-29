#!/usr/bin/env python3

import argparse
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path

import yaml


SAGE_ROLES = {"ProductOwner", "Approver", "TestCreator", "Developer", "Tester", "CodeReviewer", "EpicVerifier"}


def find_sage_config():
    cur = Path.cwd()
    for _ in range(10):
        c = cur / "sage-config.yaml"
        if c.exists():
            return c
        if cur.parent == cur:
            break
        cur = cur.parent
    return None


def load_config():
    p = find_sage_config()
    if p is None:
        return {}
    with p.open("r", encoding="utf-8") as f:
        return yaml.safe_load(f) or {}


def project_root_to_slug(abs_root):
    return re.sub(r"[^A-Za-z0-9]", "-", str(abs_root))


def get_output_dir(config):
    return Path((config.get("paths") or {}).get("output_dir", "_output"))


def get_projects_root():
    return Path.home() / ".claude" / "projects"


def get_project_dir(project_slug):
    return get_projects_root() / project_slug


def find_session_slug(session_id):
    matches = sorted(get_projects_root().glob(f"*/{session_id}/subagents"))
    return matches[0].parent.parent.name if matches else None


def get_subagents_dirs(project_slug, session_id=None):
    pattern = f"{session_id or '*'}/subagents"
    return sorted(d for d in get_project_dir(project_slug).glob(pattern) if d.is_dir())


def detect_current_session_id(project_slug):
    base = get_project_dir(project_slug)
    if not base.exists():
        return None

    candidates = []
    for session_dir in base.iterdir():
        if not session_dir.is_dir():
            continue
        newest = 0.0
        for path in session_dir.rglob("*"):
            try:
                mt = path.stat().st_mtime
                if mt > newest:
                    newest = mt
            except OSError:
                continue
        if newest > 0:
            candidates.append((newest, session_dir.name))

    if not candidates:
        return None
    candidates.sort(reverse=True)
    return candidates[0][1]


def parse_worker_name(name):
    if not name:
        return ("Unknown", "-", 1)
    cycle_m = re.search(r"-c(\d+)$", name)
    cycle = int(cycle_m.group(1)) if cycle_m else 1
    if cycle_m:
        name = name[: cycle_m.start()]
    story_m = re.search(r"-((?:STORY|EPIC)-\d+)$", name)
    if story_m:
        return (name[: story_m.start()], story_m.group(1), cycle)
    return (name, "-", cycle)


def is_sage_worker(worker_name):
    role, _story, _cycle = parse_worker_name(worker_name)
    return role in SAGE_ROLES


def already_recorded(store, transcript_path):
    return any(
        w.get("transcript") == str(transcript_path) and w.get("transcript_size") == transcript_path.stat().st_size
        for w in store.get("workers", [])
    )


def collect_candidates(project_slug, since_minutes=None, session_id=None):
    cutoff = (time.time() - since_minutes * 60) if since_minutes else None
    for sub_dir in get_subagents_dirs(project_slug, session_id=session_id):
        for jsonl in sub_dir.glob("agent-*.jsonl"):
            meta_path = jsonl.with_suffix(".meta.json")
            if not meta_path.exists():
                continue
            try:
                meta = json.loads(meta_path.read_text(encoding="utf-8"))
            except Exception:
                continue
            worker_name = meta.get("name") or meta.get("agentType")
            if not worker_name:
                continue
            if not is_sage_worker(worker_name):
                continue
            mtime = jsonl.stat().st_mtime
            if cutoff is not None and mtime < cutoff:
                continue
            yield jsonl, worker_name, mtime


def main():
    parser = argparse.ArgumentParser(description="Discover and record sage worker token usage from Claude Code subagent transcripts.")
    parser.add_argument("--feature", required=True, help="Feature name (snake_case)")
    parser.add_argument("--project-slug", default=None, help="Override the auto-derived Claude Code project slug")
    parser.add_argument("--since-minutes", type=int, default=None, help="Only consider transcripts modified in the last N minutes")
    parser.add_argument("--session-id", default=None, help="Scope to a specific Claude Code session UUID (default: auto-detect current session)")
    parser.add_argument("--all-sessions", action="store_true", help="Scan transcripts from EVERY session dir for this project (legacy behavior; gives inflated totals across past runs). Useful for one-time audits/backfills.")
    parser.add_argument("--force", action="store_true", help="Re-record even if already in the store")
    parser.add_argument("--dry-run", action="store_true", help="List what would be recorded without writing")
    args = parser.parse_args()

    config = load_config()
    config_path = find_sage_config()
    session_id = None if args.all_sessions else args.session_id or os.environ.get("CLAUDE_CODE_SESSION_ID")
    project_slug = args.project_slug or (find_session_slug(session_id) if session_id else None)
    if project_slug is None and config_path is not None:
        project_slug = project_root_to_slug(config_path.resolve().parent)
    if project_slug is None:
        print(json.dumps({"success": False, "error": "no --project-slug given and no sage-config.yaml found from the current directory"}))
        sys.exit(1)

    if args.all_sessions:
        session_scope = "all-sessions"
    elif session_id:
        session_scope = f"session {session_id}"
    else:
        session_id = detect_current_session_id(project_slug)
        if session_id is None:
            print(json.dumps({
                "success": False,
                "error": f"could not auto-detect current Claude Code session for project {project_slug}. Pass --session-id <uuid> or --all-sessions explicitly.",
                "project_slug": project_slug,
            }))
            sys.exit(1)
        session_scope = f"auto-detected session {session_id}"

    output_dir = get_output_dir(config)
    feature_dir = output_dir / args.feature
    json_path = feature_dir / "tokens.json"

    if json_path.exists():
        store = json.loads(json_path.read_text(encoding="utf-8"))
    else:
        store = {"feature": args.feature, "workers": []}

    candidates = list(collect_candidates(project_slug, args.since_minutes, session_id=session_id))
    candidates.sort(key=lambda t: t[2])

    if not candidates:
        print(json.dumps({
            "success": True,
            "project_slug": project_slug,
            "session_scope": session_scope,
            "discovered": 0,
            "recorded": 0,
            "skipped_already_recorded": 0,
            "message": f"no sage worker transcripts found ({session_scope})",
        }))
        return

    recorder = Path(__file__).parent / "record_worker_usage.py"

    discovered = 0
    recorded = 0
    skipped = 0
    failed = []
    actions = []

    for jsonl, worker_name, _mtime in candidates:
        discovered += 1
        if not args.force and already_recorded(store, jsonl):
            skipped += 1
            continue

        role, story, cycle = parse_worker_name(worker_name)

        if args.dry_run:
            actions.append({
                "would_record": worker_name,
                "role": role, "story": story, "cycle": cycle,
                "transcript": str(jsonl),
            })
            continue

        cmd = [
            sys.executable, str(recorder),
            "--feature", args.feature,
            "--role", role,
            "--story", story,
            "--cycle", str(cycle),
            "--transcript", str(jsonl),
        ]
        try:
            result = subprocess.run(cmd, capture_output=True, text=True, timeout=60)
            if result.returncode != 0:
                failed.append({"worker": worker_name, "transcript": str(jsonl), "error": result.stdout + result.stderr})
                continue
            recorded += 1
            actions.append({"recorded": worker_name, "role": role, "story": story, "cycle": cycle})
        except Exception as e:
            failed.append({"worker": worker_name, "transcript": str(jsonl), "error": str(e)})

    print(json.dumps({
        "success": True,
        "project_slug": project_slug,
        "session_scope": session_scope,
        "feature": args.feature,
        "discovered": discovered,
        "recorded": recorded,
        "skipped_already_recorded": skipped,
        "failed": len(failed),
        "actions": actions,
        "failures": failed,
    }, indent=2))

    if failed and not args.dry_run:
        sys.exit(1)


if __name__ == "__main__":
    main()

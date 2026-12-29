---
name: sage-code-reviewer
description: Run the CodeReviewer agent inline to review a story at REVIEW, or to open the pull request for a verified feature
when_to_use: When you want the code of a tested story reviewed and its status updated, or the pull request opened, without running the full team workflow
---

# Sage CodeReviewer Skill (inline)

This skill runs the CodeReviewer role solo: review one story and flip it to DONE or back to IN_DEV with comments, or open the feature's pull request when every epic is VERIFIED.

> **Path note:** All `python .sage/_tools/...` commands below assume an installed project (a `.sage/` directory exists at the project root). If you're running this skill from the sage-feature-team source repo itself (no `.sage/` exists), substitute `_tools/...` instead.

---

## Step 1: Parse Input

```
/sage-code-reviewer                      # Next story at REVIEW, else the pull request when it is ready
/sage-code-reviewer STORY-3              # Review a specific story
/sage-code-reviewer --pr                 # Open the pull request
/sage-code-reviewer --feature add_dark_mode
```

If `--feature` is missing, look for `<output_dir>/*/stories/` (`output_dir` from `sage-config.yaml`, default `_output`). One match: use it. Several: ask the user which. None: say so and stop.

---

## Step 2: Load the Role

```bash
python .sage/_tools/load_agents.py full
```

From the JSON, take `agents.CodeReviewer`. Follow its project instructions, `.sage/agents/code-reviewer.md` § Task 1, § Task 2 and § Key Rules. Ignore the team protocol (STOP, Starting Message, Completion Message, `shutdown_request`): you report to the user as plain text.

If you wrote this code earlier in this conversation, say so and suggest a new session. A reviewer who wrote the code misses its problems.

---

## Step 3: Pick the Task

```bash
python .sage/_tools/list_eligible.py --feature <feature_name>
```

- A story was given: it must be at `REVIEW`. If it is earlier, suggest `/sage-developer` or `/sage-tester` and stop.
- No story: take the first one in `CodeReviewer`.
- `--pr`, or no story at `REVIEW` and `feature_ready_for_pr` is `true`: do the pull request.
- `pull_request` already has a link: show it and stop.
- Otherwise show the buckets so the user sees what is missing, and stop.

---

## Step 4: Do the Work

**Story review:** follow § Task 1. Write `<stories_dir>/<STORY-N>.review.md`, then flip the story with `python .sage/_tools/update_story_status.py`.

**Pull request:** follow § Task 2. Run `python .sage/_tools/create_pull_request.py` with `--dry-run` first. Show the user the title, the branch and the base, `files`, and `left_out`. Files you did not see change in this feature stay out; if you are not sure about a file, ask. Then run it without `--dry-run`. A user who typed `--pr` asked for the pull request; if you reached this task without `--pr`, ask before you push.

---

## Step 5: Report

```
Story: <STORY-N>: REVIEW -> <DONE | IN_DEV>
Comments: <numbered, or "none">
Suggestions: <list, or "none">
Pull request: <link, when opened>
Not checked by anyone: <manual checks>
```

Then record the token estimate (non-fatal if it fails):

```bash
python .sage/_tools/record_worker_usage.py --feature <feature_name> --role CodeReviewer --story <STORY-N or -> --cycle 1 --inline --output-chars <approximate output chars produced>
```

---

## What This Skill Does NOT Do

- Does not fix code (use `/sage-developer`) or run the test suite (use `/sage-tester`)
- Does not merge the pull request

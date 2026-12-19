#!/usr/bin/env python3
import argparse
import json
import sys
from collections import Counter
from pathlib import Path


BUCKETS = ("input", "output", "cache_read", "cache_create", "cache_create_1h")
LONG_PROMPT_THRESHOLD = 100_000


def read_count(usage, field):
    value = usage.get(field)
    return int(value) if isinstance(value, (int, float)) else 0


def read_usage(usage):
    cache_create = read_count(usage, "cache_creation_input_tokens")
    by_lifetime = usage.get("cache_creation")
    one_hour = read_count(by_lifetime, "ephemeral_1h_input_tokens") if isinstance(by_lifetime, dict) else 0
    return {
        "input": read_count(usage, "input_tokens"),
        "output": read_count(usage, "output_tokens"),
        "cache_read": read_count(usage, "cache_read_input_tokens"),
        "cache_create": cache_create - one_hour,
        "cache_create_1h": one_hour,
    }


def prompt_length(tokens):
    return sum(tokens[bucket] for bucket in BUCKETS if bucket != "output")


def read_responses(path):
    responses = {}
    line_count = 0
    parse_errors = 0
    with path.open("r", encoding="utf-8") as f:
        for line in f:
            line_count += 1
            if not line.strip():
                continue
            try:
                record = json.loads(line)
            except json.JSONDecodeError:
                parse_errors += 1
                continue
            message = record.get("message") if isinstance(record, dict) else None
            usage = message.get("usage") if isinstance(message, dict) else None
            if not isinstance(usage, dict):
                continue
            tokens = read_usage(usage)
            if any(tokens.values()):
                key = message.get("id") or f"line-{line_count}"
                responses[key] = (message.get("model"), tokens)
    return list(responses.values()), line_count, parse_errors


def group_responses(responses):
    groups = {}
    for model, tokens in responses:
        long_prompt = prompt_length(tokens) > LONG_PROMPT_THRESHOLD
        totals = groups.setdefault((model, long_prompt), dict.fromkeys(BUCKETS, 0))
        for bucket in BUCKETS:
            totals[bucket] += tokens[bucket]
    return [
        {"model": model, "long_prompt": long_prompt, "tokens": totals}
        for (model, long_prompt), totals in groups.items()
    ]


def aggregate_transcript(jsonl_path):
    path = Path(jsonl_path)
    if not path.exists():
        return {
            "success": False,
            "transcript": str(path),
            "error": f"transcript file not found: {path}",
        }

    size = path.stat().st_size
    responses, line_count, parse_errors = read_responses(path)
    if not responses:
        return {
            "success": False,
            "transcript": str(path),
            "lines": line_count,
            "parse_errors": parse_errors,
            "error": "no usage records found in transcript",
        }

    groups = group_responses(responses)
    totals = {bucket: sum(group["tokens"][bucket] for group in groups) for bucket in BUCKETS}
    return {
        "success": True,
        "transcript": str(path),
        "transcript_size": size,
        "model": Counter(model for model, _ in responses).most_common(1)[0][0],
        "message_count": len(responses),
        "lines": line_count,
        "parse_errors": parse_errors,
        "tokens": {
            "input": totals["input"],
            "output": totals["output"],
            "cache_read": totals["cache_read"],
            "cache_create": totals["cache_create"] + totals["cache_create_1h"],
        },
        "usage_groups": groups,
    }


def main():
    parser = argparse.ArgumentParser(description="Aggregate token usage from a Claude Code agent JSONL transcript.")
    parser.add_argument("transcript", help="Path to the agent's JSONL transcript file")
    args = parser.parse_args()

    try:
        result = aggregate_transcript(args.transcript)
    except Exception as e:
        result = {
            "success": False,
            "transcript": args.transcript,
            "error": str(e),
            "error_type": type(e).__name__,
        }

    print(json.dumps(result))
    sys.exit(0 if result.get("success") else 1)


if __name__ == "__main__":
    main()

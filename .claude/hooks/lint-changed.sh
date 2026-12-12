#!/bin/bash
# PostToolUse (Edit|Write): lints the Swift file just changed with the repository's rules. Silent when clean;
# on a violation exits 2 so the violations go back to Claude, trimmed to 20 lines.
file=$(jq -r '.tool_input.file_path // empty' 2>/dev/null)
root="${CLAUDE_PROJECT_DIR:-$PWD}"
[[ "$file" == *.swift && -f "$file" && "$file" == "$root"/* ]] || exit 0
cd "$root" || exit 0
command -v swiftlint >/dev/null || exit 0
out=$(swiftlint lint --strict --quiet --force-exclude "$file" 2>/dev/null)
[[ -z "$out" ]] && exit 0
echo "$out" | head -20 >&2
exit 2

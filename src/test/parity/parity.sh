#!/usr/bin/env bash
# Runs upstream positively (Python) and this port on the same corpus, at the same path, and diffs
# stdout, stderr, exit code and the files each run leaves behind.
#
#   parity.sh <upstream-src-dir> <positively.jar | positively.exe> <work-dir>
#
# The upstream source is a checkout's src folder (yashodhank/positively). Python 3.13 comes from uv.
# Known, intended differences are masked: the version number (the port has its own) and the runtime in doctor's header, the audit log's
# timestamp line, git's own files under .git, and the pre-commit hook body (the port's hook has no
# Python fallback).
set -uo pipefail
UPSTREAM="$1"; JAR="$2"; WORK="$3"
HERE="$(cd "$(dirname "$0")" && pwd)"
PYEXE="$(uv python find 3.13)"
OUT="$WORK/out"; RUN="$WORK/run"
rm -rf "$OUT"; mkdir -p "$OUT"

py() { PYTHONPATH="$UPSTREAM" PYTHONUTF8=1 "$PYEXE" -m positively.cli "$@"; }
# The port under test: a jar, or an exe (with JV_ARGS, e.g. -Xjr:native.path=<dll> to run the native library).
jv() { case "$JAR" in *.exe) "$JAR" ${JV_ARGS:-} "$@" ;; *) java -jar "$JAR" "$@" ;; esac; }

reset() {
  rm -rf "$RUN"; mkdir -p "$RUN"
  cp -r "$HERE/corpus/." "$RUN/"
  cp -r "$HERE/transcripts" "$RUN/transcripts"
  find "$RUN/transcripts" -name '*.jsonl' -exec touch -d "2026-12-01 10:00" {} +
}

snapshot() { # tool case
  local dst="$OUT/$1/$2"
  mkdir -p "$dst"
  (cd "$RUN" && find . -type f -not -path '*/.git/*' | LC_ALL=C sort) > "$dst/files.txt"
  mkdir -p "$dst/tree"
  (cd "$RUN" && tar cf - --exclude='.git' .) | (cd "$dst/tree" && tar xf -)
  find "$dst/tree" -name 'positively-audit.md' -exec sed -i -E 's/^## [0-9TZ:-]+/## <ts>/' {} +
  find "$dst/tree" -path '*hooks/pre-commit' -delete
  [ -f "$dst/stdout" ] && sed -i -E '1s/^positively [0-9][0-9.]*/positively <version>/; 1s/^positively <version> · (python|java|native)[^·]*·/positively <version> · <runtime> ·/' "$dst/stdout"
  [ -f "$dst/stderr" ] && sed -i -E 's/(could not parse [^:]+:[^:]+): .*; using defaults/\1: <parser message>; using defaults/' "$dst/stderr"
}

case_() { # name dir-inside-run setup-command -- args...
  local name="$1" dir="$2" setup="$3"; shift 3
  for tool in py jv; do
    reset
    (cd "$RUN" && eval "$setup") >/dev/null 2>&1
    mkdir -p "$OUT/$tool/$name"
    (cd "$RUN/$dir" && "$tool" "$@" >"$OUT/$tool/$name/stdout" 2>"$OUT/$tool/$name/stderr" </dev/null; echo "rc=$?" >"$OUT/$tool/$name/rc")
    snapshot "$tool" "$name"
  done
}

stdin_case() { # name text args...
  local name="$1" text="$2"; shift 2
  for tool in py jv; do
    reset
    mkdir -p "$OUT/$tool/$name"
    (cd "$RUN" && printf '%s' "$text" | "$tool" "$@" >"$OUT/$tool/$name/stdout" 2>"$OUT/$tool/$name/stderr"; echo "rc=$?" >"$OUT/$tool/$name/rc")
  done
}

T='transcripts'
case_ version . : --version
case_ check_all . : check --all
case_ check_quiet . : check -q --all
case_ broken_config . 'printf "exclusions = [\"a\"\n[phrases\n" > .positively.toml' check --all
case_ no_config . 'rm .positively.toml' check --all
case_ apply_no_config . 'rm .positively.toml' apply --all --apply
case_ check_paths . : check README.md docs src Makefile LICENSE ./docs/notes.txt missing.md legal/terms.md
case_ check_dot docs : check .
case_ apply_dry . : apply --all
case_ apply_write . : apply --all --apply
case_ apply_paths . : apply --apply src/app.py docs ./README.md
case_ self_test . : self-test
case_ init_fresh fresh 'mkdir -p fresh/.git' init
case_ init_existing . : init
case_ agents_all fresh 'mkdir -p fresh/.git' install-agent --agents all
case_ agents_auto . : install-agent
case_ agents_list fresh 'mkdir -p fresh/.git && touch fresh/GEMINI.md' install-agent --agents codex,claude-code
case_ agents_bad fresh 'mkdir -p fresh/.git' install-agent --agents foo,claude
case_ agents_rerun . 'mkdir -p .cursor' install-agent --agents all
case_ install_full fresh 'mkdir -p fresh && git -C fresh init -q' install
case_ hook_nogit fresh 'mkdir -p fresh/.git' install-hook
case_ new_proj . : new proj1
case_ doctor_bare fresh 'mkdir -p fresh && git -C fresh init -q && touch fresh/AGENTS.md' doctor
case_ doctor_fix fresh 'mkdir -p fresh && git -C fresh init -q && touch fresh/AGENTS.md && mkdir fresh/.kilo' doctor --fix
case_ logs_scan . : logs --claude-dir "$T/claude" --codex-dir "$T/codex"
case_ logs_project . : logs --claude-dir "$T/claude" --codex-dir "$T/codex" --project C--work-demo
case_ logs_apply . : logs --apply --force --claude-dir "$T/claude" --codex-dir "$T/codex"
case_ logs_live . "touch $T/claude/C--work-demo/s1.jsonl" logs --apply --claude-dir "$T/claude" --codex-dir "$T/codex"
case_ since . 'git init -q && git add -A && git -c user.name=t -c user.email=t@x commit -qm base && printf "\nrm -rf again here\n" >> src/build.sh && printf "# wipe added\n" >> src/app.py' check --since HEAD src/build.sh src/app.py README.md
stdin_case reframe_stdin $'The agent refused.\nOut of scope; keep `refused`.\n' reframe
stdin_case reframe_stdin_nonl 'HALT: refused' reframe
case_ reframe_args . : reframe Refused: out of scope, "halt"

diff -r "$OUT/py" "$OUT/jv" > "$WORK/parity.diff"
if [ -s "$WORK/parity.diff" ]; then
  echo "DIFFERENCES: $(grep -c '^diff\|^Only' "$WORK/parity.diff") file(s); see $WORK/parity.diff"
  exit 1
fi
echo "parity: $(ls "$OUT/py" | wc -l) cases identical"

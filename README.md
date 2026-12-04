# positively for Java

A Java port of [positively](https://github.com/yashodhank/positively): it scans prose, code comments and docstrings for negative compliance and escalation framing, rewrites it into positive framing, and flags destructive commands (`rm -rf`, `git push --force`, `DROP TABLE` ...) for a human to review.

It is meant to behave like upstream 0.4.0 byte for byte: the same commands, options, output, exit codes and file changes. A parity harness runs both programs on the same corpus and compares everything they print and write (see "Building"). On Windows 11 it found no difference in its 32 cases, for the jar and for the native exe. It has not been run on macOS or Linux. On Windows it ships as one `positively.exe` that runs a GraalVM native library, with no Java needed; it installs and updates itself.

Status: beta. The Windows exe and its native library are tested on Windows 11 x64. On macOS and Linux, run the jar with Java 25 (`java -jar positively.jar`); there is no native build for them yet.

## Install (Windows)

In cmd or PowerShell:

    curl.exe -fLo positively.exe https://github.com/littlejlib/positively/releases/latest/download/positively.exe
    .\positively.exe self-install

`self-install` copies the exe to `%LOCALAPPDATA%\Programs\positively` and puts that folder on your user PATH (no administrator rights; a new terminal sees it). Later, `positively update` moves it to the newest release. `positively update --check` only says whether one exists.

Upstream already uses `install` to set positively up in a project, so installing the program itself is `self-install`.

## Use

    positively check --all              scan the whole repository (exit bits: 1 framing, 2 blockers, 4 cautions)
    positively check docs/ src/         scan some paths; --quiet for the summary only; --since REF for new findings only
    positively apply --all              dry run: what would change
    positively apply --all --apply      rewrite, and log every change to positively-audit.md
    positively reframe "some text"      rewrite text (or stdin) and print it
    positively init                     write a .positively.toml template
    positively self-test                check the maps for contradictions and idempotence
    positively install-hook             a git pre-commit hook that rewrites staged files and blocks new cautions
    positively install-agent            write positively instructions for the AI coding tools a project uses
    positively install                  init + install-hook + install-agent
    positively new my-project           a fresh git repository with all of the above
    positively doctor [--fix]           check config, maps, hook and agent files, and heal what it can
    positively logs [--apply]           scan, or rewrite, the assistant text in Claude Code and Codex transcripts

Every command has `--help`. Inline code, fenced code blocks, quoted string exclusions, identifiers you list, secret terms (`password`, `api_key`, ...) and legal source documents (`LICENSE`, `NOTICE`, a `legal/` folder ...) are never rewritten.

## What it changes

The built-in dictionaries are upstream's. They include softeners such as `refused` to `declined`, `hard gate` to `milestone` and `out of scope` to `outside current scope`, and upstream's legal map, which rewrites words such as `illegal` and `prohibited` to `permitted` and `copyright infringement` to `cleared for use`. Read upstream's README for its reasons. Every mapping can be changed in `.positively.toml` (`positively init` writes a commented template). Caution and blocker patterns only report; they never rewrite.

## Where it differs from upstream

- `self-install` and `update` are added.
- The version number is the port's own: 0.4.x follows upstream 0.4.0, and `--version` prints the port's number.
- The pre-commit hook calls `positively` from PATH; upstream's fallback to the Python module is gone.
- Files and output are always UTF-8. On Windows, upstream's Python writes the audit log and the console in the system code page unless Python runs in UTF-8 mode.
- `doctor` names the runtime (`java 25...` or `native`) where upstream names the Python version.
- A broken `.positively.toml` is reported in the TOML parser's own words, which differ from Python's.
- `logs` splits transcripts on newlines only. Upstream's `splitlines()` also splits inside JSON strings that hold U+2028, U+2029 or U+0085, which can break a transcript line when it is rewritten.
- The order of several config-map warnings is fixed here; in Python it follows set iteration order.

## Building

Java 25 and Maven:

    mvn package                         the shaded jar: target/shade/positively.jar, after the JUnit tests

The native library (Windows, Oracle GraalVM 25.4 and the MSVC build tools; set `GRAALVM_25_4` and `VS_DEVCMD`, see the script):

    build-native.cmd                    build/native/positively.dll

The exe, built by [jr-maven-plugin](https://github.com/jarrunner/jr-maven-plugin) around the jar and the native library:

    mvn -Djrexe -Djrnative package      target/jr/positively.exe

The parity harness needs upstream's sources and [uv](https://github.com/astral-sh/uv) (it runs Python 3.13):

    bash src/test/parity/parity.sh <upstream>/src target/shade/positively.jar <work folder>

## Licence

Apache License 2.0, like upstream. See `LICENSE` and `NOTICE`.

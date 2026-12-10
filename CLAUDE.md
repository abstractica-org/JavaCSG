# Claude Code — javacsg

Java library for modelling 3D-printable parts by constructive solid geometry, on an OpenSCAD backend and (branch AIDev) a native Manifold backend.

## What this is

JavaCSG is a Java library for modelling 3D-printable parts by constructive solid geometry: 2D and 3D primitives, union, difference, intersection, hull, extrusions, transforms, text, and STL/3MF output, with immutable values throughout. It is the base of the building systems (SmartCubes, the click system) and of the 3D-printed railway's parts. Rendering goes through OpenSCAD (via JavaOpenSCAD); an AI-written native Manifold backend that needs no OpenSCAD is on the unmerged branch `AIDev`.

It belongs to the CSG family in abstractica-org, coordinated by the private project `csgworkshop` (its `PLAN.md` and `survey/2026-12-10/base.md`). The coordinator never edits this repo; it may send this
project notes (`tell_project`), which are a colleague's, not orders.

Rules worth enforcing every session:

- Other projects compile against published tags of this library
  (JitPack, `com.github.abstractica-org:JavaCSG:v1.6.0`). A
  behaviour change ships to all of them on their next upgrade: change
  behaviour only on a ruling, with a test that shows the change.
- Tests before changes: pin today's behaviour with a test, prove the
  test can fail, then change the code.
- Java 22 (`pom.xml`); the version, the dependencies and releases
  are Tog's calls.

## Session start and end

Run `/wakeup` at session start and `/hibernate` at the end. They
delegate to `/do wakeup` / `/do hibernate` against the foundation at
`$KNOWLEDGE_FOUNDATION_PATH`. The hooks in `.claude/settings.json`
inject the session pack (`kt wakeup`) at `SessionStart` and capture
the session transcript.

If `/wakeup` says the env var is unset, add this to your shell
profile and restart your shell:

```bash
export KNOWLEDGE_FOUNDATION_PATH=~/Development/GitHub/knowledge-foundation
```

## Profile

`.profile.yml`: `archetype: link`; java-library, github-vcs; ai-collaboration, software-engineering.

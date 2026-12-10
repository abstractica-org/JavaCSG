---
id: 2026-12-10-approve-the-autopilot-delegation-for-javacsg
title: Approve the autopilot delegation for javacsg
status: ruled
stakes: medium
confidence: 80
opened: 2026-12-10
ruled: 2026-12-10
repo: javacsg
by: 86265b00
recommends: approve-as-drafted
---

## Problem

JavaCSG was onboarded into the foundation on 2026-12-10 as part of bringing the JavaCSG family up to date (the plan is in csgworkshop's PLAN.md). A driven run may only work inside a written delegation that says what it may decide by itself and what always comes back to you; without one the project stays parked. The draft below is grounded in what JavaCSG is: a small library other projects compile against by JitPack tag, with no tests yet. It lets runs add tests and do housekeeping, and work on the Manifold backend on its branch, and keeps every other behaviour change, the public API, releases and the build with you. Approving it as drafted writes it to tools/autopilot/DELEGATION.md; nothing runs until you also set the project to driven.

### The draft

```markdown
# Delegation — javacsg

JavaCSG is a plain Java library in the JavaCSG family; other
projects compile against its published JitPack tags. Its worth is
the geometry every printed part in the family is made from: a silent change to a primitive, a boolean or a transform changes real parts, and every project pins a JitPack tag of it. What is expensive to undo here is a silent behaviour
change that ships in a tag, or a public API shape that others build on.

## A driven run may decide on its own

- Housekeeping: the knowledge tree, `README.md` Status, `STARTUP.md`,
  crystallizing session logs, decision-record shape, `kt check` fixes.
- Add JUnit 5 as a test-scoped dependency (with the Surefire plugin),
  and nothing else in the build.
- Add tests that pin today's behaviour, each proven able to fail by a
  one-line change, without changing `src/main`.
- Work on the Manifold backend on branches off `AIDev`: tests, the
  two-backend comparison, and the known gaps listed in the knowledge
  tree; open pull requests into `AIDev` and merge them after a
  fresh-context review.
- Move demo programs out of `src/main` into tests or `examples/`,
  without changing what they show.
- Carry out a ruling already made, exactly as ruled.
- Write decision records proposing the next cleanup or design step.
- Work on a branch, open a pull request, and merge it into `main` once
  a fresh-context review approves it.

## Always goes to Tog

- Any other change to what the library does, and any change to its
  public API (interfaces, factory methods, names).
- Deleting or weakening a test, or marking one as skipped.
- Releases: version numbers and tags.
- The dependency list beyond JUnit, the Java version, the build.
- The licence.
- Merging `AIDev` into `main`, and making Manifold the default
  backend.
- Anything in another repository.
```

## Options

### Approve as drafted

**Pros:**
- Runs can pin today's behaviour with tests, which only adds safety, and do the housekeeping
- The Manifold backend can be made trustworthy on its own branch without touching what consumers use
- Every other behaviour change, API change, release and build change still comes to you

**Cons:**
- Runs cost money from your pool
- You review a run's work only through its results; merges happen after an AI review, not yours

### Keep the project parked

**Pros:**
- No spend and no unattended changes
- Nothing changes for the projects that use this library

**Cons:**
- The work waits for an interactive session
- Everything above this library in the family waits too

## Recommendation

Approve as drafted (confidence 80). The work it allows is the start every option in the plan needs, and what it allows is either additive (tests, housekeeping) or a named, tested bug fix. If you would rather see each bug fix first, move that item to the second list.

## If nothing is decided

javacsg stays parked: no driven run touches it, and the plan for the JavaCSG family waits at this library.

## Ruling

**Approve as drafted** (`approve-as-drafted`). Tog, 2026-12-10, from the project pages.

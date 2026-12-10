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

_Approved by Tog, 2026-12-10, as drafted in decisions/2026-12-10-approve-the-autopilot-delegation-for-javacsg.md._

---
id: 2026-12-10-manifold-becomes-the-default-backend
title: "Make Manifold JavaCSG's default backend and remove minkowski"
status: done
stakes: high
confidence: 85
opened: 2026-12-10
ruled: 2026-12-10
repo: javacsg
by: 86265b00
recommends: manifold-default-after-fixing-its-gaps-with-a-two-backend-comparison-as-the-gate-minkowski-removed
---

## Problem

JavaCSG has two backends: OpenSCAD (the default; needs OpenSCAD installed, slow) and Manifold (only on the AIDev branch; much faster and more robust, but Linux-only, needs system libraries on LD_LIBRARY_PATH, refuses minkowski and 3MF, ignores colour, and turns OpenSCAD-wound polyhedra inside out). Tog wants Manifold as the default and asked whether all its problems can be fixed; minkowski is used by none of his projects.

## Options

### Manifold default after fixing its gaps, with a two-backend comparison as the gate; minkowski removed

**Pros:**
- No OpenSCAD install for users; faster, more robust geometry
- The comparison over every part finds the problems nobody knows yet
- Removing an operation one backend cannot do removes a trap; nothing calls it

**Cons:**
- Cross-platform natives (Windows, macOS) are real work, least certain
- Removing minkowski breaks the API for anyone outside Tog's repos who uses it
- AIDev must be merged into main

### Keep OpenSCAD default, Manifold optional

**Pros:**
- No migration risk

**Cons:**
- Every user installs OpenSCAD; slower; the better backend stays a side branch

### Manifold default now, gaps later

**Pros:**
- Fastest

**Cons:**
- Breaks 3MF saving (7 files), the railroad rails (inside-out polyhedra) and every non-Linux user

## Recommendation

In four steps: compare both backends over every part in the family; fix polyhedron orientation, empty bounds, 3MF with colour, remove minkowski; ship natives for Windows, macOS and Linux (researched first); merge AIDev into main and flip the default. OpenSCAD stays as the second backend and the comparison's reference. Removing minkowski lands in the first Maven Central release.

## If nothing is decided

OpenSCAD stays the default and the Manifold backend stays on a side branch.

## Ruling

**Manifold default after fixing its gaps, with a two-backend comparison as the gate; minkowski removed** (`manifold-default-after-fixing-its-gaps-with-a-two-backend-comparison-as-the-gate-minkowski-removed`). Tog, 2026-12-10, in conversation with session 86265b00.

Tog's words: “I think we should make manifold the default instead of openscad, can we fix all current problems in the manifold implementation? Also I do not think I have used minkowsky sum in any projects, so maybe it could be removed...”

What it means, as the session reads it (not Tog's words): Tog then approved all four steps: "yes, go ahead with all four steps".

## Done

2026-12-10, all four steps, by session 86265b00 and its agents:

1. The comparison over every part: csgworkshop `tools/backend-compare/`.
   First run 92/113 agree; after the fixes 95/104 agree
   (`survey/2026-12-10/backend-compare-2.md`). Of the rest, five are text
   with fallback fonts, and on four Manifold is right and OpenSCAD wrong.
2. The fixes: #5 (empty solids), #6 (polyhedron winding, empty bounds,
   3MF, colour, minkowski removed), and in #7 twist direction, offset
   mitres and partial revolve segments.
3. Natives: #7. Our own FFM binding to Manifold v4.0.0, built for Windows
   x64, macOS arm64 and Intel, and Linux x64 and arm64 in GitHub Actions,
   and bundled in the jar.
4. #8: AIDev merged into main; `createDefault()` returns Manifold;
   `createOpenSCAD()` keeps the old backend.

Open: text compared with the same font in both backends (a bundled font
follows); a release tag for users.

Released as v2.0.0 on 2026-12-10 (Tog: "go with 2.0.0"); the bundled font came in #9, so text now compares with the same font in both backends.

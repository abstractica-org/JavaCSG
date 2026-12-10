---
type: project-node
summary: "Java library for modelling 3D-printable parts by constructive solid geometry, on two backends: OpenSCAD, and a native Manifold backend that needs no OpenSCAD."
---

# javacsg

Java library for modelling 3D-printable parts by constructive solid geometry, on two backends: OpenSCAD, and a native Manifold backend that needs no OpenSCAD.

It belongs to the CSG family in abstractica-org, coordinated by the private project `csgworkshop` (its `PLAN.md` and `survey/2026-12-10/base.md`).

## Where things are

- `src/main/java/org/abstractica/javacsg/` — the API: `JavaCSG` (one
  large interface), `Geometry2D`/`Geometry3D`, `Vector2D`/`Vector3D`,
  `Angle`, `Transform2D`/`Transform3D`, `Color`, and `JavaCSGFactory`
  (`createDefault()` = `createManifold()` = Manifold since 2026-12-10;
  `createOpenSCAD()` and `createCached(dir)` = OpenSCAD).
- `impl/` — `JavaCSGImpl` over a `JavaCSGBase`; `impl/baseimpl/` holds
  the backends (`javaopenscad/` and `manifold/`, with its FFM
  binding in `manifold/ffm/`).
- `src/main/resources/natives/` — the Manifold C library for five
  platforms; `native/` — its build recipe; `.github/workflows/natives.yml`
  — builds it and runs the tests on all five.
- `src/test/java/` — JUnit tests (`mvn verify`), mostly the Manifold
  backend's.
- `examples/` — demo `main`s in `src/main`.
- `docs/` — generated Javadoc; `docs/guide.md` — the former README
  (features, Maven/Gradle setup, usage example).
- `ToDo.md` — the owner's old wish list.
- Branch `AIDev` (the Manifold backend, 2026-02-26 to 2026-12-10)
  was merged into `main` on 2026-12-10; its `CLAUDE.md` notes now
  follow the foundation ceremony in `CLAUDE.md`, its README changes
  are in `docs/guide.md`.

## Shape

`JavaCSGImpl` builds the friendly API on a small `JavaCSGBase` interface; each backend implements that base. With OpenSCAD, `view(g)` writes `OpenSCAD/View<n>.scad`; with Manifold it writes `STL/View<n>.stl`.

## Known problems (survey, 2026-12-10)

- **Manifold gaps** (survey 2026-12-10; most closed on `AIDev` before the merge): 3MF I/O, colour, OpenSCAD-winding `polyhedron3D`, twist direction and empty solids now work and are pinned by tests; minkowski was removed from both backends. Still different: `debugMark` and `disable` are no-ops, text uses a Java system font, `view` writes `STL/View<n>.stl`.
- The survey's "Manifold runs only on Linux x86_64 with six system libraries" is gone: the FFM binding (PR #7) bundles one self-contained library per platform (linux x86_64/aarch64, macOS aarch64/x86_64, windows x86_64).
- The survey's "Manifold `saveSTL` of an empty solid crashes" was fixed on `AIDev` (PR #5): an empty solid writes a zero-triangle STL (`ManifoldEmptyGeometryTest`).
- Manifold STL output changes triangle order between runs; the OpenSCAD script output is deterministic in a fresh JVM with caching off.
- Consumers pin many versions: v0.1.2 (FunWithCubes), v1.4.0 (Quarto3D), v1.6.0 (most), `main-SNAPSHOT` (GearMaker). v1.6.0 renamed `color(...)` to `colorRGB(...)`.
- JUnit tests since the merge; demo programs still in `src/main`; no licence file; the README was 535 words and is now `docs/guide.md`.

This tree holds what is learned about the library as work on it
proceeds; the survey is the starting point.

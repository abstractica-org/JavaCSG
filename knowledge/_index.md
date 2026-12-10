---
type: project-node
summary: "Java library for modelling 3D-printable parts by constructive solid geometry, on an OpenSCAD backend and (branch AIDev) a native Manifold backend."
---

# javacsg

Java library for modelling 3D-printable parts by constructive solid geometry, on an OpenSCAD backend and (branch AIDev) a native Manifold backend.

It belongs to the CSG family in abstractica-org, coordinated by the private project `csgworkshop` (its `PLAN.md` and `survey/2026-12-10/base.md`).

## Where things are

- `src/main/java/org/abstractica/javacsg/` — the API: `JavaCSG` (one
  large interface), `Geometry2D`/`Geometry3D`, `Vector2D`/`Vector3D`,
  `Angle`, `Transform2D`/`Transform3D`, `Color`, and `JavaCSGFactory`
  (`createDefault()` = OpenSCAD).
- `impl/` — `JavaCSGImpl` over a `JavaCSGBase`; `impl/baseimpl/` holds
  the backends (`javaopenscad/`, and on `AIDev` also `manifold/`).
- `examples/` — demo `main`s in `src/main`.
- `docs/` — generated Javadoc; `docs/guide.md` — the former README
  (features, Maven/Gradle setup, usage example).
- `ToDo.md` — the owner's old wish list.
- Branch `AIDev` (3 commits, 2026-02-26): the Manifold backend
  (`JavaCSGFactory.createManifold()`), its own `CLAUDE.md`, a README
  section.

## Shape

`JavaCSGImpl` builds the friendly API on a small `JavaCSGBase` interface; each backend implements that base. With OpenSCAD, `view(g)` writes `OpenSCAD/View<n>.scad`; with Manifold it writes `STL/View<n>.stl`.

## Known problems (survey, 2026-12-10)

- **Manifold gaps** (survey 2026-12-10): `minkowski2D/3D`, `load3MF`, `save3MF` throw; colour, `debugMark` and `disable` are ignored; text uses a Java system font; OpenSCAD-style `polyhedron3D` faces come out inside-out (volume −350 for 350); twist on linear extrusion may turn the other way.
- **Manifold runs only on Linux x86_64**, and only with `libtbb12`, `libtbbmalloc2`, `libassimp5`, `libdraco8`, `libminizip1t64` and `libpugixml1v5` present; the macOS package the build asks for does not exist on Clojars, and there is no Windows support.
- **Manifold `saveSTL` of an empty solid crashes** with a NullPointerException in `STLWriter.write` (found 2026-12-10, saving the intersection of two gears that do not touch); OpenSCAD writes an empty file.
- The `AIDev` change to `SaveSTLExample` calls `save3MF`, which the Manifold backend refuses.
- Manifold STL output changes triangle order between runs; the OpenSCAD script output is deterministic in a fresh JVM with caching off.
- Consumers pin many versions: v0.1.2 (FunWithCubes), v1.4.0 (Quarto3D), v1.6.0 (most), `main-SNAPSHOT` (GearMaker). v1.6.0 renamed `color(...)` to `colorRGB(...)`.
- No tests; demo programs in `src/main`; no licence file; the README was 535 words and is now `docs/guide.md`.
- `AIDev` carries its own `CLAUDE.md` and README changes, written before onboarding: merging it into `main` will conflict with the onboarded `CLAUDE.md` and README; keep the onboarded shape and fold `AIDev`'s content into `knowledge/` and `docs/guide.md`.

This tree holds what is learned about the library as work on it
proceeds; the survey is the starting point.

# JavaCSG

JavaCSG is a Java library for modelling 3D-printable parts by constructive solid geometry: 2D and 3D primitives, union, difference, intersection, hull, extrusions, transforms, text, and STL/3MF output, with immutable values throughout. It is the base of the building systems (SmartCubes, the click system) and of the 3D-printed railway's parts. Rendering goes through OpenSCAD (via JavaOpenSCAD); an AI-written native Manifold backend that needs no OpenSCAD is on the unmerged branch `AIDev`.

This repository belongs to the CSG family in abstractica-org, coordinated by the private project `csgworkshop` (its `PLAN.md` and `survey/2026-12-10/base.md`).

## Status

**Being onboarded** — v1.6.0 (March 2025) is the release every project uses; `main` was last changed in October 2025. No tests. The Manifold backend on `AIDev` (February 2026) works on Linux x86_64 once five system libraries are supplied, and has known gaps; it must be proven against the OpenSCAD backend before anything is generated with it. (2026-12-10)

## Quick start

```xml
<repositories>
    <repository><id>jitpack.io</id><url>https://jitpack.io</url></repository>
</repositories>
<dependency>
    <groupId>com.github.abstractica-org</groupId>
    <artifactId>JavaCSG</artifactId>
    <version>v1.6.0</version>
</dependency>
```

## Documentation

- [Guide](docs/guide.md)
- [Knowledge tree](knowledge/)
- [Open decisions](decisions/)
- [For AI sessions](CLAUDE.md)

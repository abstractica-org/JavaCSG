# JavaCSG

JavaCSG is a Java library for modelling 3D-printable parts by constructive solid geometry: 2D and 3D primitives, union, difference, intersection, hull, extrusions, transforms, text, and STL/3MF output, with immutable values throughout. It is the base of the building systems (SmartCubes, the click system) and of the 3D-printed railway's parts. Geometry is computed by [Manifold](https://github.com/elalish/manifold), bundled in the jar, so there is nothing to install; OpenSCAD is available as an optional second backend.

This repository belongs to the CSG family in abstractica-org, coordinated by the private project `csgworkshop` (its `PLAN.md` and `survey/2026-12-10/base.md`).

## Status


**v2.0.0** (10 December 2026) — Manifold is the default backend ([decision](decisions/2026-12-10-manifold-becomes-the-default-backend.md)): its native library is bundled for Windows x64, macOS (Apple silicon and Intel) and Linux (x64 and arm64), so nothing needs installing; `createOpenSCAD()` keeps the old backend. Minkowski sums are removed. Projects still on v1.6.0 keep OpenSCAD until they move up. (2026-12-10)

## Quick start


Needs Java 22 or newer, and nothing else — no OpenSCAD.

```xml
<repositories>
    <repository><id>jitpack.io</id><url>https://jitpack.io</url></repository>
</repositories>
<dependency>
    <groupId>com.github.abstractica-org</groupId>
    <artifactId>JavaCSG</artifactId>
    <version>v2.0.0</version>
</dependency>
```

```java
JavaCSG csg = JavaCSGFactory.createDefault();   // Manifold
Geometry3D part = csg.difference3D(csg.box3D(10, 10, 10, true), csg.sphere3D(6, 64, true));
csg.saveSTL("STL/part.stl", part);
```

Run with `--enable-native-access=ALL-UNNAMED` to silence Java's native-access warning. Want OpenSCAD's live preview, or a comparison? `JavaCSGFactory.createOpenSCAD()` uses OpenSCAD instead (it must be on your path). Minkowski sums are gone from both backends. More in the [guide](docs/guide.md).

## Documentation

- [Guide](docs/guide.md)
- [Knowledge tree](knowledge/)
- [Open decisions](decisions/)
- [For AI sessions](CLAUDE.md)
- [Licence](LICENSE) — Apache 2.0; third-party notices in [NOTICE](NOTICE)
- [Text and its font](docs/guide.md) — text in the bundled JetBrains Mono Bold, the same in both backends

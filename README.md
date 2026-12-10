# JavaCSG

JavaCSG is a Java library for modelling 3D-printable parts by constructive solid geometry: 2D and 3D primitives, union, difference, intersection, hull, extrusions, transforms, text, and STL/3MF output, with immutable values throughout. It is the base of the building systems (SmartCubes, the click system) and of the 3D-printed railway's parts. Geometry is computed by [Manifold](https://github.com/elalish/manifold), bundled in the jar, so there is nothing to install; OpenSCAD is available as an optional second backend.

This repository belongs to the CSG family in abstractica-org, coordinated by the private project `csgworkshop` (its `PLAN.md` and `survey/2026-12-10/base.md`).

## Status

**Being onboarded** — v1.6.0 (March 2025) is the release every project uses, and it renders through OpenSCAD. On `main`, Manifold is the default backend (ruled 2026-12-10, [decision](decisions/2026-12-10-manifold-becomes-the-default-backend.md)): its native library is bundled for Windows x64, macOS (Apple silicon and Intel) and Linux (x64 and arm64), and JUnit tests pin it. Not yet in a release. (2026-12-10)

## Quick start

Needs Java 22 or newer, and nothing else — no OpenSCAD.

```xml
<repositories>
    <repository><id>jitpack.io</id><url>https://jitpack.io</url></repository>
</repositories>
<dependency>
    <groupId>com.github.abstractica-org</groupId>
    <artifactId>JavaCSG</artifactId>
    <version>main-SNAPSHOT</version> <!-- v1.6.0 is the last release, on OpenSCAD -->
</dependency>
```

```java
JavaCSG csg = JavaCSGFactory.createDefault();   // Manifold
Geometry3D part = csg.difference3D(csg.box3D(10, 10, 10, true), csg.sphere3D(6, 64, true));
csg.saveSTL("STL/part.stl", part);
```

Run with `--enable-native-access=ALL-UNNAMED` to silence Java's native-access warning. Want OpenSCAD's live preview, or a comparison? `JavaCSGFactory.createOpenSCAD()` uses OpenSCAD instead (it must be on your path). Minkowski sums are gone from both backends. More in the [guide](docs/guide.md).

## Text and its font

`text2D` and `char2D` draw in **JetBrains Mono Bold**, bundled in the jar, so text looks the same on every machine and in both backends (nothing is looked up among installed fonts). JetBrains Mono is © 2020 The JetBrains Mono Project Authors, licensed under the SIL Open Font License 1.1, whose text ships beside it as `fonts/OFL.txt` (in `src/main/resources/fonts/`).

## Documentation

- [Guide](docs/guide.md)
- [Knowledge tree](knowledge/)
- [Open decisions](decisions/)
- [For AI sessions](CLAUDE.md)

## Licence

Apache License 2.0 — see LICENSE. Copyright 2022-2026 Tog Grundtvig.

- Bundles Manifold v4.0.0 (Apache-2.0) in its native libraries; licence and third-party notices in `src/main/resources/natives/`.
- Bundles the font JetBrains Mono Bold (SIL OFL 1.1); licence text in `src/main/resources/fonts/OFL.txt`.
- The generated Javadoc site in `docs/` contains jQuery and jQuery UI (MIT) and javadoc's own files (GPL-2.0 with Classpath Exception); see `docs/legal/`.

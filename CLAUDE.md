# Claude Code — javacsg

Java library for modelling 3D-printable parts by constructive solid geometry, on two backends: OpenSCAD, and a native Manifold backend that needs no OpenSCAD.

## What this is

JavaCSG is a Java library for modelling 3D-printable parts by constructive solid geometry: 2D and 3D primitives, union, difference, intersection, hull, extrusions, transforms, text, and STL/3MF output, with immutable values throughout. It is the base of the building systems (SmartCubes, the click system) and of the 3D-printed railway's parts. Rendering goes through Manifold, called natively with the library bundled in the jar (developed on `AIDev`, merged into `main` 2026-12-10, the default since `decisions/2026-12-10-manifold-becomes-the-default-backend.md`), or through OpenSCAD (via JavaOpenSCAD) on request.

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

## Build Commands

### Maven Build
```bash
mvn clean compile          # Compile the source code
mvn clean package          # Build JAR and attach sources/Javadoc
mvn clean install          # Install to local Maven repository
mvn clean verify           # Run full build with the JUnit tests
```

### Generate Javadoc
```bash
mvn javadoc:javadoc       # Generate Javadoc (excludes impl packages)
```

The build configuration automatically:
- Attaches source JARs via `maven-source-plugin`
- Generates Javadoc JARs via `maven-javadoc-plugin`
- Excludes implementation packages from public Javadoc

### Key Build Configuration
- **Target Java Version:** Java 22 (both source and target)
- **Encoding:** UTF-8
- **Source:** `src/main/java/`
- **Target Artifact:** `target/JavaCSG-1.6.0.jar`

## High-Level Architecture

### Layered Architecture (API → Implementation → External Engine)

```
┌─────────────────────────────────────────────────┐
│  Public API Layer (org.abstractica.javacsg)     │
│  - Interfaces: JavaCSG, Geometry2D/3D, etc.     │
│  - Value types: Vector2D/3D, Angle, Color       │
│  - Factory: JavaCSGFactory                      │
└─────────────────────────────────────────────────┘
                      ↓
┌─────────────────────────────────────────────────┐
│  Implementation Layer (org.abstractica.javacsg  │
│  .impl & .impl.baseimpl)                        │
│  - JavaCSGImpl (delegates to base)               │
│  - Value type implementations                   │
│  - JavaCSGBase interface (strategy pattern)     │
└─────────────────────────────────────────────────┘
                      ↓
┌─────────────────────────────────────────────────┐
│  Adapter Layer (.impl.baseimpl.javaopenscad)   │
│  - JavaCSGBaseOpenSCADImpl                       │
│  - Inner classes: Geometry2DImpl, Geometry3DImpl,│
│    13 Transform* classes                        │
│  - Adapts JavaOpenSCAD library to JavaCSG API   │
└─────────────────────────────────────────────────┘
                      ↓
┌─────────────────────────────────────────────────┐
│  External: JavaOpenSCAD + OpenSCAD Engine       │
│  - Calls OpenSCAD executable                    │
│  - Returns computed geometries                  │
└─────────────────────────────────────────────────┘
```

The second backend sits beside the OpenSCAD adapter: `.impl.baseimpl.manifold.JavaCSGBaseManifoldImpl` implements the same `JavaCSGBase` on Manifold's C API through FFM (`.impl.baseimpl.manifold.ffm`); see "Manifold backend" below.

### Package Organization

| Package | Purpose |
|---------|---------|
| `org.abstractica.javacsg` | Public interfaces for all API types (Geometry2D/3D, Transform2D/3D, Vector2D/3D, etc.) |
| `org.abstractica.javacsg.impl` | Value type implementations (Vector2DImpl, AngleImpl, ColorImpl, etc.) |
| `org.abstractica.javacsg.impl.baseimpl` | Base interface and abstract behavior (JavaCSGBase) |
| `org.abstractica.javacsg.impl.baseimpl.javaopenscad` | OpenSCAD adapter implementation (JavaCSGBaseOpenSCADImpl) |
| `org.abstractica.javacsg.impl.baseimpl.manifold` (+ `.ffm`) | Manifold backend (JavaCSGBaseManifoldImpl) and its FFM binding |
| `org.abstractica.javacsg.examples` | Example implementations and tests |

### Key Architectural Patterns

1. **Factory Pattern**: `JavaCSGFactory` hides the backends: `createDefault()` = `createManifold()` (Manifold, nothing to install); `createOpenSCAD()` (OpenSCAD on PATH, no cache) and `createCached(dir)` (OpenSCAD, `cache(g)` results stored in `dir` across runs). `createDefault()` returned OpenSCAD until 2026-12-10 (pinned by `JavaCSGFactoryTest`).
2. **Adapter Pattern**: JavaCSGBaseOpenSCADImpl adapts JavaOpenSCAD to JavaCSG API
3. **Strategy Pattern**: JavaCSGBase allows different CSG engine implementations (OpenSCAD and Manifold)
4. **Facade Pattern**: JavaCSG interface provides comprehensive facade with 1520+ lines of operations
5. **Immutability**: All operations return new instances, never modify inputs
6. **Value Object Pattern**: Vector2D, Vector3D, Angle, Color are immutable value types
7. **Lazy Initialization**: Geometry bounds (min/max) cached after first access

### 2D and 3D Geometry System

**Parallel Structure:**
- Both 2D and 3D follow identical patterns for operations (union, intersection, difference, transforms)
- 2D operations: `union2D()`, `rotate2D()`, `translate2D()`, etc.
- 3D operations: `union3D()`, `rotate3D()`, `translate3D()`, etc.

**Bridge Operations (2D ↔ 3D):**
- `linearExtrude()` / `rotateExtrude()`: Convert 2D geometry → 3D
- `project()`: Convert 3D geometry → 2D (projection)

**Specialized Types:**
- **Angle**: Supports multiple units (degrees, radians, rotations) with automatic conversion
- **Polar2D**: Polar coordinates for circular patterns (radius + angle)
- **Color**: RGBA in floating-point range [0, 1] (only for 3D rendering)

### Data Flow Example

```java
JavaCSG csg = JavaCSGFactory.createDefault();
  // Returns JavaCSGImpl wrapping JavaCSGBaseManifoldImpl (the walk-through below
  // follows createOpenSCAD(), whose base is JavaCSGBaseOpenSCADImpl)

Geometry3D box = csg.box3D(10, 10, 10, true);
  // JavaCSGImpl → base.box3D() → JavaCSGBaseOpenSCADImpl
  // Creates Geometry3DImpl wrapping OpenSCADGeometry3D

Transform3D rotate = csg.rotate3DZ(csg.degrees(45));
  // csg.degrees(45) creates AngleImpl
  // Creates Transform3DRotateZ inner class

Geometry3D rotated = rotate.transform(box);
  // Inner class calls OpenSCAD rotation
  // Returns new Geometry3DImpl with result

Geometry3D result = csg.difference3D(box, rotated);
  // Extracts underlying OpenSCAD objects
  // Performs CSG operation via OpenSCAD
  // Wraps result in new Geometry3DImpl
```

### Immutability Guarantee

All operations guarantee immutability:
- **No setters** in public interfaces
- **All methods return new instances** (never modify input)
- **Private implementations** prevent access to mutable internals
- **Functional programming style**: compose operations without side effects

```java
Geometry3D original = csg.box3D(10, 10, 10, true);
Transform3D t = csg.translate3D(5, 5, 5);
Geometry3D moved = t.transform(original);
// 'original' is completely unchanged
// 'moved' is a brand new Geometry3D instance
```

## Key Classes and Interfaces

### Entry Points
- **JavaCSGFactory**: Factory for creating JavaCSG instances (use `createDefault()` for standard usage)
- **JavaCSG**: Main API interface with 1520+ lines defining all operations

### Public API Interfaces (Never Implement Directly)
- **Geometry**: Base interface for all geometries (minimal API)
- **Geometry2D / Geometry3D**: Extend Geometry, add bounds queries (getMin/getMax)
- **Transform2D / Transform3D**: Transformation objects that can be applied to geometries
- **Vector2D / Vector3D**: Immutable coordinate vectors
- **Angle**: Rotation with automatic unit conversion (degrees, radians, rotations)
- **Polar2D**: Polar coordinates (radius + angle)
- **Color**: RGBA color (floats in [0, 1])

### Implementation Classes (Hidden from Users)
- **JavaCSGImpl**: Implements JavaCSG (delegates to base)
- **Vector2DImpl / Vector3DImpl**: Immutable vector holders
- **AngleImpl**: Stores as rotations internally, converts on demand
- **ColorImpl**: Stores RGBA as doubles
- **Polar2DImpl**: Stores radius and Angle
- **JavaCSGBaseOpenSCADImpl**: Core OpenSCAD adapter with 13 inner Transform classes and 2 inner Geometry classes

## Dependencies

### Primary
- **JavaOpenSCAD** (v0.6.1): Adapter for OpenSCAD functionality
  - Accessed via `com.github.abstractica-org:JavaOpenSCAD:v0.6.1` from JitPack (v0.6.1 adds `registerFontFile`, used for the bundled font)

### Build Plugins
- **maven-source-plugin** (3.2.1): Attaches source JAR
- **maven-javadoc-plugin** (3.5.0): Generates Javadoc (excludes impl packages)

### External Requirement
- **None for the default (Manifold) backend**: its native library is bundled for five platforms.
- **OpenSCAD backend only** (`createOpenSCAD()`, `createCached(dir)`): OpenSCAD must be installed and available on system PATH
- **Note**: Must use OpenSCAD development snapshot with manifold engine enabled

## Common Development Workflows

### Adding a New 3D Primitive Shape
1. Add method signature to `JavaCSG` interface (e.g., `Geometry3D myShape3D(...)`)
2. Implement in `JavaCSGImpl` (delegates to `base.myShape3D(...)`)
3. Add implementation in `JavaCSGBaseOpenSCADImpl` (creates and returns `Geometry3DImpl`)
4. The `Geometry3DImpl` wraps the result from JavaOpenSCAD
5. Test with an example in `org.abstractica.javacsg.examples`

### Adding a New Transformation
1. Add method signature to `JavaCSG` interface (e.g., `Transform3D myTransform(...)`)
2. Create new inner class in `JavaCSGBaseOpenSCADImpl` extending appropriate base (follows naming: `Transform2DMyTransform` or `Transform3DMyTransform`)
3. Inner class wraps OpenSCAD transform and implements `transform(Geometry)` method
4. Return from `JavaCSGImpl` delegating to base implementation
5. Test by composing with existing geometries

### Running Examples
```bash
# Compile and run an example (from project root)
mvn compile exec:java -Dexec.mainClass="org.abstractica.javacsg.examples.BoxTest"
mvn compile exec:java -Dexec.mainClass="org.abstractica.javacsg.examples.SphereTest"
```

### Testing Changes
- JUnit 5 tests live in `src/test/java/` and run with `mvn verify` (Surefire passes `--enable-native-access=ALL-UNNAMED`). No `LD_LIBRARY_PATH` or system packages: the Manifold library comes from `src/main/resources/natives/`.
- Otherwise: run examples and visually inspect results
- Examples on the OpenSCAD backend generate OpenSCAD files in `OpenSCAD/` directory for inspection; on Manifold, `view` writes `STL/View<n>.stl`
- Check output files in `STL/` directory for correctness

### Manifold backend: native library and FFM binding
- Manifold v4.0.0 (commit pinned in `native/manifold.version`) is called through its C API with Java's FFM API (`java.lang.foreign`); no JNI, no JavaCPP. The binding is `impl/baseimpl/manifold/ffm/`: `ManifoldC` (raw downcalls, only the functions used), `NativeObject` (owns one C object; freed by `close()` or a `Cleaner`; `liveObjects()` for leak tests), `Manifold`/`CrossSection`/`MeshGL`/`Polygons`, `NativeLoader`.
- Ownership: a C function returning `T*` gives a new object, wrapped at once in its `NativeObject`; `const T*` buffers are copied before their owner can be freed; vectors/boxes/rects never leave the method that made them. Geometry objects are left to the cleaner (they are shared); meshes and polygon sets are closed with try-with-resources. Every native call keeps its wrapper reachable (`Reference.reachabilityFence`).
- The jar carries one library per platform: `natives/{linux-x86_64,linux-aarch64,macos-x86_64,macos-aarch64,windows-x86_64}/` (`libmanifoldc.so`/`.dylib`, `manifoldc.dll`). `NativeLoader` extracts the matching one to `<tmp>/javacsg-natives-<user>/<platform>-<sha256>/` (atomic rename; falls back to `~/.cache/javacsg/natives`; `-Djavacsg.native.dir=` chooses, `-Djavacsg.manifold.library=<file>` overrides). Built by `native/build.sh` (see `native/README.md`) and by `.github/workflows/natives.yml`, which also runs the tests on all five platforms. The libraries are committed because JitPack builds the jar from the repository on Linux and cannot build the others.
- `--enable-native-access=ALL-UNNAMED` silences the JVM's warning about native access (JDK 22–25 warn and continue; a future JDK will refuse without it). For an executable jar, `Enable-Native-Access: ALL-UNNAMED` in the jar's manifest does the same.
- Changing Manifold's version: edit `native/manifold.version`, push, take the libraries from the workflow's `natives-all` artifact, commit them.

### Manifold backend: behaviour and remaining gaps
`JavaCSGFactory.createDefault()` / `createManifold()` → `JavaCSGBaseManifoldImpl`. Pinned by the JUnit tests in `src/test/java/.../manifold/`:
- `polyhedron3D` accepts OpenSCAD's winding (clockwise seen from outside) and the opposite one: the winding is picked from the sign of the enclosed volume (OpenSCAD itself makes an inside-out solid from the opposite winding). Concave faces are ear-clipped (`PolygonTriangulator`). Bad indices or a non-closed mesh throw `IllegalArgumentException`.
- `getMin()/getMax()` (and `slice3DX/Y/Z`) on an empty geometry throw `IllegalStateException`; the OpenSCAD backend fails there too (OpenSCAD will not export an empty object).
- `save3MF`/`load3MF` (`ThreeMF`): 3MF Core, one object + one build item, millimetres; empty geometry → model with no objects. `load3MF` ignores colour.
- `color3D`: `asOriginal()` + a static map originalID → colour; per-triangle colour comes from MeshGL `runOriginalID`/`runIndex` and is written to 3MF as `<basematerials>` + `pid`/`p1`. Cut faces of a difference take the cutter's colour; an outer colour replaces inner ones; hull results are uncoloured (all as OpenSCAD). STL has no colour.
- Manifold 4 keeps degenerate triangles in solids built from meshes, extrusions and revolutions; the backend removes them (`removeDegenerates`), as Manifold 2/3 did. `project()` output is simplified with tolerance 1e-6 (Manifold 4 stopped doing that). Matched to OpenSCAD and pinned by tests against OpenSCAD 2026.12.08 output: `linearExtrude` twists clockwise seen from +z and `slices` counts segments along z (`ManifoldTwistTest`; the twisted side faces are still triangulated differently, ~1 % volume at 32 slices); `offset2D` without chamfer never cuts a mitre (limit 1e6, `ManifoldOffsetTest`); a partial `rotateExtrude` gets `ceil(max(n,3)*angle/360)` segments (`ManifoldRotateExtrudeTest`).
- Still different from OpenSCAD: `debugMark`/`disable` are no-ops; `view` writes `STL/View<n>.stl`.

### Text: the bundled font (ruled 2026-12-10)
- Both backends draw text in JetBrains Mono Bold v2.304, `src/main/resources/fonts/JetBrainsMono-Bold.ttf`, with its licence `fonts/OFL.txt` (SIL OFL 1.1; no Reserved Font Name; ship the licence with the font, do not modify or rename it). `impl/baseimpl/BundledFont` owns it: `awtFont()` (`Font.createFont` from the jar), `advanceEm()`, `file()` (extracted for OpenSCAD with `NativeLoader.extract`: `<tmp>/javacsg-fonts-<user>/<sha256>/`, `~/.cache/javacsg/fonts`, `-Djavacsg.font.dir=`).
- Manifold: glyph outlines from the AWT font; each curve is cut into OpenSCAD's count of segments for `$fn` (`curveSegments`: max(floor(max(fn,3)/8+1),2)), so the polygons match OpenSCAD's. OpenSCAD: `registerFontFile(BundledFont.file())` (a `use <font.ttf>` line in every script) and `text(font="JetBrains Mono:style=Bold")`.
- Sizing unchanged: a char of width w advances by w (Manifold: 1/advance('M'); OpenSCAD: size 10 is 10/0.72 em, so scale 1/(10/0.72·0.6)).
- `TextBackendAgreementTest` (needs openscad on PATH) pins agreement: area within 5e-4 relative, bounds within 5e-4·width; `ManifoldBundledFontTest` pins that the Manifold backend's glyphs are the jar font's.
- Minkowski sums were removed from the library in both backends (2026-12-10). The generated Javadoc site under `docs/` still lists them until it is regenerated.

## Javadoc and Documentation

- **Comprehensive Javadoc**: Available at https://abstractica-org.github.io/JavaCSG
- **Excluded from Javadoc**: Implementation packages (`org.abstractica.javacsg.impl.*`)
- **Documentation Pattern**: Public interfaces are fully documented; implementations are not (intentionally hidden)
- **Building Javadoc locally**: `mvn javadoc:javadoc` generates to `target/site/apidocs/`

## Important Architectural Decisions

1. **Public API as Interfaces**: All user-facing types are interfaces. Users cannot instantiate implementations directly, ensuring API stability and consistency.

2. **Single Factory Method**: `JavaCSGFactory.createDefault()` (Manifold) is the standard entry point. The OpenSCAD backend: `createOpenSCAD()`, or with a cache `createCached(path)`.

3. **Lazy Bounds Calculation**: Geometry min/max values are computed on first access and cached (avoiding repeated expensive calculations).

4. **Adapters, not a CSG kernel**: The library doesn't implement CSG directly; it adapts Manifold (via FFM) or the JavaOpenSCAD library, which calls the OpenSCAD executable.

5. **No Direct OpenSCAD Exposure**: Users never interact with OpenSCAD types directly. The adapter layer keeps this detail hidden.

6. **Parallel 2D/3D APIs**: Both systems are independently functional with bridge operations for conversion.

7. **Explicit Geometry Types**: Methods distinguish 2D/3D explicitly (e.g., `union2D()` vs `union3D()`) rather than using overloading, improving discoverability and type safety.

## Common Gotchas and Tips

1. **Must Use Factory**: Always use `JavaCSGFactory.createDefault()`. Direct instantiation is not possible.

2. **Angles Are Unit-Agnostic**: Create angles with `degrees()`, `radians()`, or `rotations()`. They're equivalent internally.

3. **Geometry Bounds Are Cached**: First call to `getMin()` or `getMax()` is expensive; subsequent calls are instant (cached).

4. **Transform Application Creates New Instance**: Transformations don't modify the original geometry; always capture the result: `geometry = transform.transform(geometry)`.

5. **2D Operations Return 2D**: Even if your 2D shapes look 3D visually, the return type is `Geometry2D`. Use extrusion to create true 3D.

6. **Color Is 3D-Only**: Colors only apply to 3D geometries. 2D geometries are rendered without color information.

7. **View Files Generate Incrementally**: `view()` generates `STL/View0.stl`, `View1.stl`, … on Manifold, `OpenSCAD/view0.scad`, `view1.scad`, … on OpenSCAD. Each call creates a new file.

8. **STL/3MF Requires Compilation (OpenSCAD backend)**: Saving to STL/3MF formats compiles the full geometry via OpenSCAD, which may be slow for complex shapes. Manifold computes in memory as you go.

# JavaCSG — guide
Java Constructive Solid Geometry. 

**JavaCSG** is a Java framework for constructive solid geometry (CSG), geometric modeling, and manipulation of 2D and 3D shapes. It provides an extensive set of immutable operations and data types, including vectors, angles, transformations, and boolean operations on geometries. This makes JavaCSG suitable for computational geometry tasks, CAD/CAM applications, and procedural shape generation.

## What you need

- **Java 22 or newer.**
- **Nothing else.** JavaCSG computes geometry with [Manifold](https://github.com/elalish/manifold), whose native library ships inside the JavaCSG jar for five platforms: Windows (x64), macOS (Apple silicon and Intel) and Linux (x64 and arm64). You do not need to install OpenSCAD.

Run your program with the JVM option `--enable-native-access=ALL-UNNAMED` (in IntelliJ: *Run → Edit Configurations → VM options*). Without it Java prints a warning when JavaCSG loads Manifold; Java 22–25 warn and carry on, a future Java will refuse. For an executable jar started with `java -jar`, put `Enable-Native-Access: ALL-UNNAMED` in its manifest instead.

The library is extracted to a folder under the system temp directory on first use (`-Djavacsg.native.dir=<folder>` chooses another).

## CSG Backends

JavaCSG has two backends, the engines that compute your geometry. You pick one when you create the `JavaCSG` object; the rest of your code is the same.

### Manifold (default)

```java
JavaCSG csg = JavaCSGFactory.createDefault();   // same as JavaCSGFactory.createManifold()
```

Fast, in memory, nothing to install. Supports all 2D/3D primitives, boolean operations, transformations, hull, linear/rotate extrude, text, and STL and 3MF I/O. `csg.view(g)` writes `STL/View0.stl`, `View1.stl`, … for any STL viewer.

**Colour:** `color3D` survives transforms and booleans (a difference gives the cut faces the cutter's colour; an outer colour replaces inner ones, as in OpenSCAD) and is written to 3MF as core `<basematerials>` with per-triangle `pid`/`p1`. STL has no colour.

### OpenSCAD (optional)

```java
JavaCSG csg = JavaCSGFactory.createOpenSCAD();
JavaCSG cached = JavaCSGFactory.createCached("cache");   // OpenSCAD, with csg.cache(g) results kept on disk between runs
```

Uses OpenSCAD as the engine through [JavaOpenSCAD](https://github.com/abstractica-org/JavaOpenSCAD). Choose it when you want a live OpenSCAD preview (`view(g)` writes `OpenSCAD/view0.scad`, which OpenSCAD reloads when it changes), or to compare the two backends.

It needs OpenSCAD installed and on the system path. JavaCSG uses the manifold engine in OpenSCAD, which (as of when this was written) is only in the development snapshot: [OpenSCAD development snapshot](https://openscad.org/downloads.html#snapshots). **Check that `openscad` can be called from a command prompt (Windows) or a terminal (Linux / macOS).**

Minkowski sums are no longer part of JavaCSG (removed 2026-12-10, in both backends).

### Text

`text2D(text, letterWidth, ...)` and `char2D(ch, width, ...)` draw in **JetBrains Mono Bold**, a monospaced font bundled in the jar. Both backends use that same file: Manifold reads it from the jar, and OpenSCAD is handed a copy (extracted to `<tmp>/javacsg-fonts-<user>/`, or `~/.cache/javacsg/fonts`, or `-Djavacsg.font.dir=<dir>`), so it need not be installed and no system font stands in for it. The same text comes out the same in both backends (area within 0.05 %). A character of width `w` advances by `w`, so `text2D("abc", 5, ...)` is 15 wide in either backend. Before 2026-12-10 the backends asked for "Consolas", which Linux and most Macs lack, and each fell back to a different font.

JetBrains Mono is © 2020 The JetBrains Mono Project Authors (https://github.com/JetBrains/JetBrainsMono), licensed under the [SIL Open Font License 1.1](../src/main/resources/fonts/OFL.txt). The licence travels with the font in the jar (`fonts/OFL.txt`).

## Features

- **Immutable Data Structures:**  
  All operations return new, immutable objects without altering the input data, ensuring a clean and functional programming style that’s easy to reason about.

- **2D and 3D Support:**  
  Work with both 2D and 3D geometries, convert between them, and apply transformations, extrusions, and projections.

- **Boolean Operations & Modeling Tools:**  
  Perform union, intersection, difference and hull operations to create complex shapes from simpler primitives.

- **Transformations:**  
  Apply translations, rotations, scaling, mirroring, and more through dedicated 2D and 3D transformation interfaces.

- **Geometric Primitives & Constructive Techniques:**  
  Create circles, rectangles, polygons, spheres, boxes, cylinders, cones, tori, and more. Extrude 2D geometries into 3D, slice shapes along axes, and manipulate shapes with various geometric filters.

- **Angles & Vectors:**  
  Use unified interfaces for angles (rotations, degrees, radians) and vectors (2D and 3D) for precise geometric calculations.

- **Integration with External Tools:**  
  Load and save geometries in STL and 3MF formats, enabling interoperability with external modeling software and 3D printers.

## Getting Started

Add JavaCSG to your project using Maven or Gradle. That is all the setup there is.

v1.6.0, the release shown below, still defaults to OpenSCAD; Manifold becomes the default in the next release. Until it is tagged, use version `main-SNAPSHOT` for the bundled Manifold backend.

**Maven Example:**

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>com.github.abstractica-org</groupId>
        <artifactId>JavaCSG</artifactId>
        <version>v1.6.0</version>
    </dependency>
</dependencies>
```

**Gradle Example:**

```gradle
repositories {
    maven { url 'https://jitpack.io' }
}

dependencies {
    implementation 'com.github.abstractica-org:JavaCSG:v1.6.0'
}
```

## Usage example
```java
import org.abstractica.javacsg.*;

import java.io.IOException;

public class Example {
    public static void main(String[] args) throws IOException
    {
        JavaCSG csg = JavaCSGFactory.createDefault();   // Manifold: nothing to install
        // JavaCSG csg = JavaCSGFactory.createOpenSCAD(); // OpenSCAD on your path instead

        Geometry3D box = csg.box3D(10, 10, 10, true);
        Geometry3D sphere = csg.sphere3D(12, 64, true);

        Geometry3D intersection = csg.intersection3D(box, sphere);
        // The 'intersection' now represents the shape where the box and sphere overlap.

        csg.view(intersection);
        // Creates STL/View0.stl (OpenSCAD backend: OpenSCAD/view0.scad for live preview)

        csg.saveSTL("STL/example.stl", intersection);
    }
}
```

## Example project

An example project using JavaCSG can be found here: [Quarto3D](https://github.com/abstractica-org/Quarto3D)

Feel free to clone or fork the project and play around with it :-)

## Documentation

Extensive Javadoc documentation is available at:  
**[JavaCSG Javadoc](https://abstractica-org.github.io/JavaCSG)**

This site provides detailed information on all the interfaces and the factory class that makes up the API.

## Contributing

Contributions are welcome! If you have ideas for enhancements, bug fixes, or additional features, feel free to open an issue or create a pull request.

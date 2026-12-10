# JavaCSG — guide
Java Constructive Solid Geometry. 

**JavaCSG** is a Java framework for constructive solid geometry (CSG), geometric modeling, and manipulation of 2D and 3D shapes. It provides an extensive set of immutable operations and data types, including vectors, angles, transformations, and boolean operations on geometries. This makes JavaCSG suitable for computational geometry tasks, CAD/CAM applications, and procedural shape generation.

## CSG Backends

JavaCSG supports two CSG backends. Choose the one that best fits your needs:

### OpenSCAD (default)

The default backend uses OpenSCAD as its CSG engine through [JavaOpenSCAD](https://github.com/abstractica-org/JavaOpenSCAD). This backend supports all features, including text rendering with OpenSCAD's fonts and 3MF I/O.

For this backend to work, OpenSCAD must be installed and available on the system path. JavaCSG uses the [manifold](https://github.com/elalish/manifold) engine in OpenSCAD which (as of when this was written) is only available in the development snapshot of OpenSCAD:
[OpenSCAD development snapshot](https://openscad.org/downloads.html#snapshots)

**Make sure to add OpenSCAD to the system path after installation and check that OpenSCAD can be called from a command prompt (windows) or a terminal (linux / mac)**

```java
JavaCSG csg = JavaCSGFactory.createDefault();
```

### Manifold (native)

An alternative backend uses [Manifold](https://github.com/elalish/manifold) directly, calling its C API through Java's foreign function API (`java.lang.foreign`). It is significantly faster for boolean operations and needs no external tools: the Manifold library for Windows (x64), macOS (Apple silicon and Intel) and Linux (x64 and arm64) ships inside the JavaCSG jar, so adding the Maven dependency is all you do. Java 22 or newer is required.

```java
JavaCSG csg = JavaCSGFactory.createManifold();
```

Run your program with `--enable-native-access=ALL-UNNAMED`, or Java prints a warning when the backend loads its library (Java 22–25 warn and carry on; a future Java will refuse). For an executable jar started with `java -jar`, put `Enable-Native-Access: ALL-UNNAMED` in its manifest instead.

The library is extracted to a folder under the system temp directory on first use (`-Djavacsg.native.dir=<folder>` chooses another).

**Supported:** All 2D/3D primitives, boolean operations, transformations, hull, linear/rotate extrude, text rendering, STL and 3MF I/O.

**Colour:** `color3D` survives transforms and booleans (a difference gives the cut faces the cutter's colour; an outer colour replaces inner ones, as in OpenSCAD) and is written to 3MF as core `<basematerials>` with per-triangle `pid`/`p1`. STL has no colour.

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

Add JavaCSG to your project using Maven or Gradle.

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
        // Use either backend:
        JavaCSG csg = JavaCSGFactory.createDefault();   // OpenSCAD backend
        // JavaCSG csg = JavaCSGFactory.createManifold(); // Manifold backend (no OpenSCAD needed)

        Geometry3D box = csg.box3D(10, 10, 10, true);
        Geometry3D sphere = csg.sphere3D(12, 64, true);

        Geometry3D intersection = csg.intersection3D(box, sphere);
        // The 'intersection' now represents the shape where the box and sphere overlap.

        csg.view(intersection);
        // OpenSCAD backend: creates OpenSCAD/view0.scad for live preview
        // Manifold backend: creates STL/View0.stl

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

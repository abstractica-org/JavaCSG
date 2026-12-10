package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.Geometry2D;
import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Empty results (e.g. the intersection of two solids that do not touch)
 * must be handled like any other geometry by the Manifold backend.
 */
class ManifoldEmptyGeometryTest
{
	private final JavaCSG csg = JavaCSGFactory.createManifold();

	@TempDir
	Path dir;

	private Geometry3D empty3D()
	{
		Geometry3D a = csg.box3D(1, 1, 1, false);
		Geometry3D b = csg.translate3D(10, 0, 0).transform(a);
		return csg.intersection3D(a, b);
	}

	private Geometry2D empty2D()
	{
		Geometry2D a = csg.rectangle2D(1, 1);
		Geometry2D b = csg.translate2D(10, 10).transform(a);
		return csg.intersection2D(a, b);
	}

	private static void assertZeroTriangleStl(Path file) throws Exception
	{
		byte[] data = Files.readAllBytes(file);
		assertEquals(84, data.length, "80-byte header + uint32 triangle count");
		int count = ByteBuffer.wrap(data, 80, 4).order(ByteOrder.LITTLE_ENDIAN).getInt();
		assertEquals(0, count);
	}

	@Test
	void savingEmptyIntersectionWritesZeroTriangleStl() throws Exception
	{
		Path file = dir.resolve("empty.stl");
		csg.saveSTL(file.toString(), empty3D());
		assertZeroTriangleStl(file);
	}

	@Test
	void savingUnionOfNothingWritesZeroTriangleStl() throws Exception
	{
		Path file = dir.resolve("nothing.stl");
		csg.saveSTL(file.toString(), csg.union3D(List.of()));
		assertZeroTriangleStl(file);
	}

	@Test
	void savingExtrusionOfEmpty2DWritesZeroTriangleStl() throws Exception
	{
		Path file = dir.resolve("extruded.stl");
		csg.saveSTL(file.toString(), csg.linearExtrude(1, false, empty2D()));
		assertZeroTriangleStl(file);
	}

	@Test
	void emptyStlRoundTrips() throws Exception
	{
		Path first = dir.resolve("first.stl");
		Path second = dir.resolve("second.stl");
		csg.saveSTL(first.toString(), empty3D());
		Geometry3D loaded = csg.loadSTL(first.toString());
		csg.saveSTL(second.toString(), loaded);
		assertZeroTriangleStl(second);
	}

	@Test
	void slicingEmptySolidGivesEmpty2D()
	{
		Geometry2D slice = csg.project(true, empty3D());
		assertTrue(((JavaCSGBaseManifoldImpl.Geometry2DImpl) slice).getCrossSection().isEmpty());
	}
}

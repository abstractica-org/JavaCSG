package org.abstractica.javacsg;

import org.abstractica.javacsg.impl.baseimpl.manifold.JavaCSGBaseManifoldImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Manifold is the default backend (ruled 2026-12-10): createDefault() works with
 * nothing installed, and the OpenSCAD backend stays reachable by name.
 */
class JavaCSGFactoryTest
{
	private static double volume(Geometry3D g)
	{
		return assertInstanceOf(JavaCSGBaseManifoldImpl.Geometry3DImpl.class, g).getManifold().volume();
	}

	@Test
	void defaultIsTheManifoldBackend()
	{
		JavaCSG csg = JavaCSGFactory.createDefault();
		assertInstanceOf(JavaCSGBaseManifoldImpl.Geometry3DImpl.class, csg.box3D(1, 1, 1, true));
	}

	@Test
	void defaultComputesABooleanWithNoSetup(@TempDir Path dir) throws Exception
	{
		JavaCSG csg = JavaCSGFactory.createDefault();
		Geometry3D box = csg.box3D(10, 10, 10, false);
		Geometry3D cutter = csg.translate3D(5, 0, 0).transform(box);
		Geometry3D half = csg.difference3D(box, cutter);
		assertEquals(500.0, volume(half), 1e-6);

		Path stl = dir.resolve("half.stl");
		csg.saveSTL(stl.toString(), half);
		assertTrue(Files.size(stl) > 84, "a binary STL with triangles");
	}

	@Test
	void createManifoldIsTheSameBackendAsDefault()
	{
		assertInstanceOf(JavaCSGBaseManifoldImpl.Geometry3DImpl.class,
				JavaCSGFactory.createManifold().box3D(1, 1, 1, true));
	}

	@Test
	void createOpenSCADIsNotManifold()
	{
		// Building a primitive does not run OpenSCAD, so this needs no installation.
		Geometry3D box = JavaCSGFactory.createOpenSCAD().box3D(1, 1, 1, true);
		assertFalse(box instanceof JavaCSGBaseManifoldImpl.Geometry3DImpl);
	}
}

package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.Geometry2D;
import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * An empty geometry has no bounding box. The OpenSCAD backend fails on it
 * (OpenSCAD refuses to export an empty top-level object, exit code 1); the
 * Manifold backend throws an IllegalStateException saying so, instead of
 * returning NaN or infinite coordinates.
 */
class ManifoldEmptyBoundsTest
{
	private final JavaCSG csg = JavaCSGFactory.createManifold();

	private Geometry3D empty3D()
	{
		Geometry3D a = csg.box3D(1, 1, 1, false);
		return csg.intersection3D(a, csg.translate3D(10, 0, 0).transform(a));
	}

	private Geometry2D empty2D()
	{
		Geometry2D a = csg.rectangle2D(1, 1);
		return csg.intersection2D(a, csg.translate2D(10, 10).transform(a));
	}

	private static void assertNoBounds(Executable call)
	{
		IllegalStateException e = assertThrows(IllegalStateException.class, call);
		assertTrue(e.getMessage().contains("empty"), e.getMessage());
	}

	@Test
	void empty3DHasNoMin()
	{
		assertNoBounds(() -> empty3D().getMin());
	}

	@Test
	void empty3DHasNoMax()
	{
		assertNoBounds(() -> empty3D().getMax());
	}

	@Test
	void unionOfNothingHasNoBounds()
	{
		assertNoBounds(() -> csg.union3D(List.of()).getMin());
	}

	@Test
	void empty2DHasNoMin()
	{
		assertNoBounds(() -> empty2D().getMin());
	}

	@Test
	void empty2DHasNoMax()
	{
		assertNoBounds(() -> empty2D().getMax());
	}

	@Test
	void nonEmptyBoundsAreUnchanged()
	{
		Geometry3D box = csg.boxCorners3D(1, 2, 3, 4, 6, 8);
		assertEquals(1, box.getMin().x(), 1e-9);
		assertEquals(8, box.getMax().z(), 1e-9);
		Geometry2D rect = csg.translate2D(5, 5).transform(csg.rectangle2D(2, 4));
		assertEquals(2, rect.getMax().x() - rect.getMin().x(), 1e-9);
		assertEquals(4, rect.getMax().y() - rect.getMin().y(), 1e-9);
	}
}

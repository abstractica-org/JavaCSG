package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.Geometry2D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.abstractica.javacsg.Vector2D;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * offset2D and offsetRound2D give OpenSCAD's offset(delta=, chamfer=) and
 * offset(r=, $fn=). Expected values from OpenSCAD 2026.12.08 for the right
 * triangle {@code polygon([[0,0],[20,0],[0,4]])} (its 11.3 degree corner is sharp
 * enough that a limited mitre would cut it).
 */
class ManifoldOffsetTest
{
	private final JavaCSG csg = JavaCSGFactory.createManifold();

	private Geometry2D triangle()
	{
		List<Vector2D> pts = List.of(csg.vector2D(0, 0), csg.vector2D(20, 0), csg.vector2D(0, 4));
		return csg.polygon2D(pts);
	}

	private static double area(Geometry2D g)
	{
		return ((JavaCSGBaseManifoldImpl.Geometry2DImpl) g).getCrossSection().area();
	}

	@Test
	void deltaWithoutChamferKeepsSharpCorners()
	{
		// offset(delta=2, chamfer=false): mitred corners are never cut
		Geometry2D g = csg.offset2D(2, false, triangle());
		assertEquals(178.0674, area(g), 1e-3);
		assertEquals(40.1980, g.getMax().x(), 1e-3);
		assertEquals(6.4396, g.getMax().y(), 1e-3);
		assertEquals(-2.0, g.getMin().x(), 1e-9);
	}

	@Test
	void deltaWithChamfer()
	{
		// offset(delta=2, chamfer=true)
		Geometry2D g = csg.offset2D(2, true, triangle());
		assertEquals(143.1391, area(g), 1e-3);
		assertEquals(22.1688, g.getMax().x(), 1e-3);
		assertEquals(6.1468, g.getMax().y(), 1e-3);
	}

	@Test
	void roundOffset()
	{
		// offset(r=2, $fn=16). Both use 16 segments per circle, but place the arc
		// vertices differently (OpenSCAD starts each arc on the edge normals), so the
		// rounded outline differs by up to 0.01.
		Geometry2D g = csg.offsetRound2D(2, 16, triangle());
		assertEquals(141.0530, area(g), 0.01 * 141.0530);
		assertEquals(22.0, g.getMax().x(), 0.02);
		assertEquals(-2.0, g.getMin().y(), 0.02);
	}
}

package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.Geometry2D;
import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.MeshGL;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * linearExtrude with a twist turns the way OpenSCAD's linear_extrude does: a
 * positive twist is clockwise seen from +z. Expected values from OpenSCAD
 * 2026.12.08 for
 * {@code linear_extrude(height=10, twist=90, slices=N) translate([10,-1]) square([4,2]);}:
 * the rectangle starts at x 10..14 and ends at y -14..-10, so the solid spans
 * y -14..1 (counter-clockwise would give -1..14).
 */
class ManifoldTwistTest
{
	private final JavaCSG csg = JavaCSGFactory.createManifold();

	private Geometry3D twisted(int slices)
	{
		Geometry2D rect = csg.translate2D(10, -1).transform(csg.rectangleCorners2D(0, 0, 4, 2));
		return csg.linearExtrude(10, csg.degrees(90), 1.0, slices, false, rect);
	}

	@Test
	void positiveTwistIsClockwiseSeenFromAbove()
	{
		Geometry3D g = twisted(4);
		assertEquals(-14.0, g.getMin().y(), 1e-6);
		assertEquals(1.0, g.getMax().y(), 1e-6);
		assertEquals(-1.0, g.getMin().x(), 1e-6);
		assertEquals(14.0, g.getMax().x(), 1e-6);
	}

	@Test
	void slicesCountTheSegmentsAlongZ()
	{
		// OpenSCAD's slices=4 gives vertices at z = 0, 2.5, 5, 7.5, 10
		assertEquals(Set.of(0.0, 2.5, 5.0, 7.5, 10.0), zLevels(twisted(4)));
		assertEquals(Set.of(0.0, 10.0), zLevels(twisted(1)));
	}

	@Test
	void twistedVolumeIsCloseToOpenSCADs()
	{
		// The twisted side faces are triangulated differently (OpenSCAD also splits the
		// profile's edges), so volumes differ slightly: OpenSCAD 80.6221 at 32 slices,
		// the exact twisted solid 80.
		assertEquals(80.6221, volume(twisted(32)), 80.6221 * 0.02);
	}

	private static Set<Double> zLevels(Geometry3D g)
	{
		Set<Double> z = new TreeSet<>();
		try (MeshGL mesh = ((JavaCSGBaseManifoldImpl.Geometry3DImpl) g).getManifold().getMesh())
		{
			float[] p = mesh.vertProperties();
			for (int i = 2; i < p.length; i += mesh.numProp())
			{
				z.add(Math.round(p[i] * 1e4) / 1e4);
			}
		}
		return z;
	}

	private static double volume(Geometry3D g)
	{
		return ((JavaCSGBaseManifoldImpl.Geometry3DImpl) g).getManifold().volume();
	}
}

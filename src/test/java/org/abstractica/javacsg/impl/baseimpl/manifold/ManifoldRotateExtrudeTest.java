package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.Geometry2D;
import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A partial rotateExtrude has as many segments as OpenSCAD's
 * {@code rotate_extrude(angle=a, $fn=n)}: max(ceil(max(n, 3) * a / 360), 1).
 * Expected volumes from OpenSCAD 2026.12.08 for a 2x2 square at x 10..12.
 */
class ManifoldRotateExtrudeTest
{
	private final JavaCSG csg = JavaCSGFactory.createManifold();

	private double volume(double degrees, int resolution)
	{
		Geometry2D square = csg.rectangleCorners2D(10, 0, 12, 2);
		Geometry3D g = csg.rotateExtrude(csg.degrees(degrees), resolution, square);
		return ((JavaCSGBaseManifoldImpl.Geometry3DImpl) g).getManifold().volume();
	}

	@Test
	void segmentsScaleWithTheAngle()
	{
		assertEquals(68.6718, volume(90, 32), 1e-3);   // 8 segments
		assertEquals(76.3141, volume(100, 32), 1e-3);  // ceil(8.9) = 9 segments
	}

	@Test
	void tooFewSegmentsCountAsThree()
	{
		assertEquals(44.0, volume(90, 2), 1e-3);       // ceil(3 * 90 / 360) = 1 segment
	}

	@Test
	void fullCircle()
	{
		// rotate_extrude($fn=32) of the same square
		assertEquals(volume(360, 32), 4 * volume(90, 32), 1e-6);
	}
}

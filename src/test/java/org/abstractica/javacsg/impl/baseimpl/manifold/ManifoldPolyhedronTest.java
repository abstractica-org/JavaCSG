package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.abstractica.javacsg.Vector3D;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * polyhedron3D must accept faces in OpenSCAD's winding (clockwise seen from
 * outside) and give the same solid as the OpenSCAD backend; faces in the
 * opposite winding must give the same solid too.
 * <p>
 * The expected volumes are analytic; OpenSCAD 2026.12.08 gives the same
 * volumes for the OpenSCAD-wound inputs (and an inside-out solid, volume
 * -350, for the oppositely wound cube, which the Manifold backend corrects).
 */
class ManifoldPolyhedronTest
{
	private final JavaCSG csg = JavaCSGFactory.createManifold();

	private static double volume(Geometry3D g)
	{
		return ((JavaCSGBaseManifoldImpl.Geometry3DImpl) g).getManifold().volume();
	}

	private static double surfaceArea(Geometry3D g)
	{
		return ((JavaCSGBaseManifoldImpl.Geometry3DImpl) g).getManifold().surfaceArea();
	}

	private List<Vector3D> points(double[][] coords)
	{
		List<Vector3D> res = new ArrayList<>();
		for (double[] c : coords)
		{
			res.add(csg.vector3D(c[0], c[1], c[2]));
		}
		return res;
	}

	private static List<List<Integer>> reversed(List<List<Integer>> faces)
	{
		List<List<Integer>> res = new ArrayList<>();
		for (List<Integer> face : faces)
		{
			res.add(new ArrayList<>(face).reversed());
		}
		return res;
	}

	// The cube from the OpenSCAD manual's polyhedron() page: 10 x 7 x 5.
	private static final double[][] CUBE_POINTS = {
			{0, 0, 0}, {10, 0, 0}, {10, 7, 0}, {0, 7, 0},
			{0, 0, 5}, {10, 0, 5}, {10, 7, 5}, {0, 7, 5}};
	private static final List<List<Integer>> CUBE_FACES_OPENSCAD = List.of(
			List.of(0, 1, 2, 3), List.of(4, 5, 1, 0), List.of(7, 6, 5, 4),
			List.of(5, 6, 2, 1), List.of(6, 7, 3, 2), List.of(7, 4, 0, 3));

	private static final double[][] TETRA_POINTS = {{0, 0, 0}, {10, 0, 0}, {0, 10, 0}, {0, 0, 10}};
	private static final List<List<Integer>> TETRA_FACES_OPENSCAD = List.of(
			List.of(0, 1, 2), List.of(0, 3, 1), List.of(0, 2, 3), List.of(1, 3, 2));

	// An L-shaped prism (area 300, height 5). The outline starts at (20,10), so
	// a fan from the first vertex would cover the notch: the caps are concave
	// faces that must be triangulated properly.
	private static final double[][] L_OUTLINE = {{20, 10}, {10, 10}, {10, 20}, {0, 20}, {0, 0}, {20, 0}};

	// two caps of 300 plus a perimeter of 80 times the height 5
	private static final double L_PRISM_SURFACE = 2 * 300 + 80 * 5;

	private double[][] lPrismPoints()
	{
		int n = L_OUTLINE.length;
		double[][] pts = new double[2 * n][];
		for (int i = 0; i < n; i++)
		{
			pts[i] = new double[]{L_OUTLINE[i][0], L_OUTLINE[i][1], 0};
			pts[i + n] = new double[]{L_OUTLINE[i][0], L_OUTLINE[i][1], 5};
		}
		return pts;
	}

	/** Faces counter-clockwise seen from outside (the opposite of OpenSCAD's winding). */
	private static List<List<Integer>> lPrismFacesCounterClockwise()
	{
		int n = L_OUTLINE.length; // outline is counter-clockwise seen from +z
		List<List<Integer>> faces = new ArrayList<>();
		List<Integer> bottom = new ArrayList<>();
		List<Integer> top = new ArrayList<>();
		for (int i = 0; i < n; i++)
		{
			bottom.add(n - 1 - i);
			top.add(n + i);
		}
		faces.add(bottom);
		faces.add(top);
		for (int i = 0; i < n; i++)
		{
			int j = (i + 1) % n;
			faces.add(List.of(i, j, j + n, i + n));
		}
		return faces;
	}

	@Test
	void cubeInOpenSCADWindingHasPositiveVolume()
	{
		Geometry3D g = csg.polyhedron3D(points(CUBE_POINTS), CUBE_FACES_OPENSCAD);
		assertEquals(350, volume(g), 1e-6);
	}

	@Test
	void cubeInOppositeWindingHasPositiveVolume()
	{
		Geometry3D g = csg.polyhedron3D(points(CUBE_POINTS), reversed(CUBE_FACES_OPENSCAD));
		assertEquals(350, volume(g), 1e-6);
	}

	@Test
	void tetrahedronInOpenSCADWindingHasPositiveVolume()
	{
		Geometry3D g = csg.polyhedron3D(points(TETRA_POINTS), TETRA_FACES_OPENSCAD);
		assertEquals(1000.0 / 6.0, volume(g), 1e-6);
	}

	@Test
	void tetrahedronInOppositeWindingHasPositiveVolume()
	{
		Geometry3D g = csg.polyhedron3D(points(TETRA_POINTS), reversed(TETRA_FACES_OPENSCAD));
		assertEquals(1000.0 / 6.0, volume(g), 1e-6);
	}

	@Test
	void concaveFacesInOpenSCADWindingAreTriangulatedCorrectly()
	{
		Geometry3D g = csg.polyhedron3D(points(lPrismPoints()), reversed(lPrismFacesCounterClockwise()));
		assertEquals(1500, volume(g), 1e-6);
		assertEquals(L_PRISM_SURFACE, surfaceArea(g), 1e-6, "overlapping triangles would add area");
	}

	@Test
	void concaveFacesInOppositeWindingAreTriangulatedCorrectly()
	{
		Geometry3D g = csg.polyhedron3D(points(lPrismPoints()), lPrismFacesCounterClockwise());
		assertEquals(1500, volume(g), 1e-6);
		assertEquals(L_PRISM_SURFACE, surfaceArea(g), 1e-6, "overlapping triangles would add area");
	}

	@Test
	void openPolyhedronIsRejectedWithAClearMessage()
	{
		List<List<Integer>> missingTop = new ArrayList<>(CUBE_FACES_OPENSCAD);
		missingTop.remove(2);
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> csg.polyhedron3D(points(CUBE_POINTS), missingTop));
		assertTrue(e.getMessage().contains("not a closed manifold"), e.getMessage());
	}

	@Test
	void faceWithAnUnknownVertexIsRejectedWithAClearMessage()
	{
		List<List<Integer>> faces = new ArrayList<>(CUBE_FACES_OPENSCAD);
		faces.set(0, List.of(0, 1, 2, 99));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> csg.polyhedron3D(points(CUBE_POINTS), faces));
		assertTrue(e.getMessage().contains("99"), e.getMessage());
	}
}

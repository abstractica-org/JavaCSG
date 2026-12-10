package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Element;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.abstractica.javacsg.impl.baseimpl.manifold.ThreeMFTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * color3D survives booleans and transforms and reaches 3MF as core
 * basematerials with a per-triangle pid/p1. Behaviour matches OpenSCAD
 * 2026.12.08's 3MF export: the faces a difference cuts get the cutter's
 * colour, and an outer colour overrides colours inside it.
 */
class ManifoldColorTest
{
	private static final String RED = "#FF0000FF";
	private static final String BLUE = "#0000FFFF";
	private static final String GREEN = "#00FF00FF";
	private static final String DEFAULT = "#F9D72CFF";

	private final JavaCSG csg = JavaCSGFactory.createManifold();

	@TempDir
	Path dir;

	private Geometry3D redCube()
	{
		return csg.color3D(csg.colorRGB(1, 0, 0), csg.boxCorners3D(0, 0, 0, 10, 10, 10));
	}

	private Geometry3D blueCube()
	{
		return csg.color3D(csg.colorRGB(0, 0, 1), csg.boxCorners3D(5, 5, 5, 15, 15, 15));
	}

	/** Surface area per display colour of the saved 3MF; triangles without a property are under "". */
	private Map<String, Double> areaByColor(Geometry3D g) throws Exception
	{
		Path file = dir.resolve("colors.3mf");
		csg.save3MF(file.toString(), g);
		Element root = xml(parts(file).get("3D/3dmodel.model")).getDocumentElement();
		List<Element> materials = elements(root, "basematerials");
		List<Element> bases = elements(root, "base");
		Element object = elements(root, "object").get(0);
		Mesh mesh = mesh(object);
		Map<String, Double> res = new HashMap<>();
		for (int t = 0; t < mesh.triangles().length; t++)
		{
			Element tri = mesh.triangleElements()[t];
			String color = "";
			if (tri.hasAttribute("pid"))
			{
				assertEquals(1, materials.size());
				assertEquals(materials.get(0).getAttribute("id"), tri.getAttribute("pid"));
				assertEquals(tri.getAttribute("pid"), object.getAttribute("pid"),
						"an object with triangle properties must have an object-level pid");
				color = bases.get(Integer.parseInt(tri.getAttribute("p1"))).getAttribute("displaycolor");
			}
			res.merge(color, area(mesh, t), Double::sum);
		}
		return res;
	}

	private static double area(Mesh mesh, int t)
	{
		int[] tri = mesh.triangles()[t];
		double[] a = mesh.vertices()[tri[0]], b = mesh.vertices()[tri[1]], c = mesh.vertices()[tri[2]];
		double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
		double vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
		double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
		return Math.sqrt(nx * nx + ny * ny + nz * nz) / 2;
	}

	@Test
	void unionKeepsEachPartsColourOnItsSurface() throws Exception
	{
		Map<String, Double> areas = areaByColor(csg.union3D(redCube(), blueCube()));
		// each cube loses three 5x5 quarter faces to the other
		assertEquals(Map.of(RED, 525.0, BLUE, 525.0).keySet(), areas.keySet());
		assertEquals(525, areas.get(RED), 1e-6);
		assertEquals(525, areas.get(BLUE), 1e-6);
	}

	@Test
	void unionOfRedCubeAndBlueSphereHasBothColours() throws Exception
	{
		Geometry3D sphere = csg.color3D(csg.colorRGB(0, 0, 1),
				csg.translate3D(25, 5, 5).transform(csg.sphere3D(10, 32, true)));
		Geometry3D union = csg.union3D(redCube(), sphere);
		Map<String, Double> areas = areaByColor(union);
		assertEquals(600, areas.get(RED), 1e-6);
		double sphereArea = ((JavaCSGBaseManifoldImpl.Geometry3DImpl) sphere).getManifold().surfaceArea();
		assertEquals(sphereArea, areas.get(BLUE), sphereArea * 1e-6);
	}

	@Test
	void differenceGivesTheCutFacesTheCuttersColour() throws Exception
	{
		Map<String, Double> areas = areaByColor(csg.difference3D(redCube(), blueCube()));
		assertEquals(525, areas.get(RED), 1e-6);
		assertEquals(75, areas.get(BLUE), 1e-6);
	}

	@Test
	void intersectionKeepsBothColours() throws Exception
	{
		Map<String, Double> areas = areaByColor(csg.intersection3D(redCube(), blueCube()));
		assertEquals(75, areas.get(RED), 1e-6);
		assertEquals(75, areas.get(BLUE), 1e-6);
	}

	@Test
	void uncolouredPartsGetTheDefaultColour() throws Exception
	{
		Geometry3D plain = csg.boxCorners3D(5, 5, 5, 15, 15, 15);
		Map<String, Double> areas = areaByColor(csg.union3D(redCube(), plain));
		assertEquals(525, areas.get(RED), 1e-6);
		assertEquals(525, areas.get(DEFAULT), 1e-6);
	}

	@Test
	void outerColourOverridesInnerColours() throws Exception
	{
		Geometry3D green = csg.color3D(csg.colorRGB(0, 1, 0), csg.union3D(redCube(), blueCube()));
		Map<String, Double> areas = areaByColor(green);
		assertEquals(Map.of(GREEN, 1050.0).keySet(), areas.keySet());
		assertEquals(1050, areas.get(GREEN), 1e-6);
	}

	@Test
	void colourSurvivesTransforms() throws Exception
	{
		Geometry3D moved = csg.rotate3DZ(csg.degrees(30)).transform(
				csg.translate3D(40, 0, 0).transform(redCube()));
		Map<String, Double> areas = areaByColor(csg.union3D(moved, blueCube()));
		assertEquals(600, areas.get(RED), 1e-4); // float vertices after a rotation
		assertEquals(600, areas.get(BLUE), 1e-6);
	}

	@Test
	void sameShapeColouredTwiceKeepsBothColours() throws Exception
	{
		Geometry3D shape = csg.boxCorners3D(0, 0, 0, 10, 10, 10);
		Geometry3D red = csg.color3D(csg.colorRGB(1, 0, 0), shape);
		Geometry3D blue = csg.color3D(csg.colorRGB(0, 0, 1), csg.translate3D(20, 0, 0).transform(shape));
		Map<String, Double> areas = areaByColor(csg.union3D(red, blue, csg.translate3D(40, 0, 0).transform(shape)));
		assertEquals(600, areas.get(RED), 1e-6);
		assertEquals(600, areas.get(BLUE), 1e-6);
		assertEquals(600, areas.get(DEFAULT), 1e-6);
	}

	@Test
	void geometryWithoutColourIsWrittenWithoutMaterials() throws Exception
	{
		Path file = dir.resolve("plain.3mf");
		csg.save3MF(file.toString(), csg.boxCorners3D(0, 0, 0, 10, 10, 10));
		Element root = xml(parts(file).get("3D/3dmodel.model")).getDocumentElement();
		assertEquals(0, elements(root, "basematerials").size());
		assertFalse(elements(root, "object").get(0).hasAttribute("pid"));
	}
}

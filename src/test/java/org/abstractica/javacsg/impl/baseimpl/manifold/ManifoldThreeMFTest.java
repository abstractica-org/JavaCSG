package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.Manifold;
import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.abstractica.javacsg.impl.baseimpl.manifold.ThreeMFTestSupport.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * save3MF writes a 3MF Core package that slicers open: [Content_Types].xml,
 * _rels/.rels and 3D/3dmodel.model in millimetres, with one object (the saved
 * geometry) and one build item, as the OpenSCAD backend's export does.
 */
class ManifoldThreeMFTest
{
	private final JavaCSG csg = JavaCSGFactory.createManifold();

	@TempDir
	Path dir;

	private static Manifold manifold(Geometry3D g)
	{
		return ((JavaCSGBaseManifoldImpl.Geometry3DImpl) g).getManifold();
	}

	private Geometry3D boxAndSphere()
	{
		Geometry3D box = csg.box3D(10, 20, 30, false);
		Geometry3D sphere = csg.translate3D(5, 20, 30).transform(csg.sphere3D(12, 32, true));
		return csg.union3D(box, sphere);
	}

	@Test
	void packageHasTheCorePartsAndRelationship() throws Exception
	{
		Path file = dir.resolve("part.3mf");
		csg.save3MF(file.toString(), boxAndSphere());
		Map<String, byte[]> parts = parts(file);
		assertEquals(java.util.Set.of("[Content_Types].xml", "_rels/.rels", "3D/3dmodel.model"), parts.keySet());

		String types = new String(parts.get("[Content_Types].xml"), StandardCharsets.UTF_8);
		assertTrue(types.contains("Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\""), types);
		assertTrue(types.contains("Extension=\"model\" ContentType=\"application/vnd.ms-package.3dmanufacturing-3dmodel+xml\""), types);

		Document rels = xml(parts.get("_rels/.rels"));
		Element rel = (Element) rels.getElementsByTagNameNS(
				"http://schemas.openxmlformats.org/package/2006/relationships", "Relationship").item(0);
		assertEquals("/3D/3dmodel.model", rel.getAttribute("Target"));
		assertEquals("http://schemas.microsoft.com/3dmanufacturing/2013/01/3dmodel", rel.getAttribute("Type"));
	}

	@Test
	void modelHasOneObjectWhoseMeshIsTheGeometry() throws Exception
	{
		Geometry3D g = boxAndSphere();
		Path file = dir.resolve("part.3mf");
		csg.save3MF(file.toString(), g);
		Document model = xml(parts(file).get("3D/3dmodel.model"));
		Element root = model.getDocumentElement();
		assertEquals(CORE_NS, root.getNamespaceURI());
		assertEquals("model", root.getLocalName());
		assertEquals("millimeter", root.getAttribute("unit"));

		List<Element> objects = elements(root, "object");
		assertEquals(1, objects.size());
		Element object = objects.get(0);
		assertEquals("model", object.getAttribute("type"));
		List<Element> items = elements(root, "item");
		assertEquals(1, items.size());
		assertEquals(object.getAttribute("id"), items.get(0).getAttribute("objectid"));

		Mesh mesh = mesh(object);
		Manifold m = manifold(g);
		assertEquals(m.numVert(), mesh.vertices().length);
		assertEquals(m.numTri(), mesh.triangles().length);
		for (int[] t : mesh.triangles())
		{
			for (int v : t)
			{
				assertTrue(v >= 0 && v < mesh.vertices().length);
			}
			assertTrue(t[0] != t[1] && t[1] != t[2] && t[0] != t[2]);
		}
		assertEquals(m.volume(), mesh.volume(), m.volume() * 1e-5);
		assertTrue(mesh.volume() > 6000);
	}

	@Test
	void emptyGeometryGivesAModelWithoutObjects() throws Exception
	{
		Geometry3D a = csg.box3D(1, 1, 1, false);
		Geometry3D empty = csg.intersection3D(a, csg.translate3D(5, 0, 0).transform(a));
		Path file = dir.resolve("empty.3mf");
		csg.save3MF(file.toString(), empty);
		Element root = xml(parts(file).get("3D/3dmodel.model")).getDocumentElement();
		assertEquals(0, elements(root, "object").size());
		assertEquals(0, elements(root, "item").size());
		assertTrue(manifold(csg.load3MF(file.toString())).isEmpty());
	}

	@Test
	void roundTripKeepsTheSolid() throws Exception
	{
		Geometry3D g = boxAndSphere();
		Path file = dir.resolve("part.3mf");
		csg.save3MF(file.toString(), g);
		Manifold loaded = manifold(csg.load3MF(file.toString()));
		assertEquals(0, loaded.status());
		assertEquals(manifold(g).volume(), loaded.volume(), manifold(g).volume() * 1e-5);
		assertEquals(manifold(g).numTri(), loaded.numTri());
	}

	@Test
	void fileNameMustEndWith3mf()
	{
		assertThrows(IllegalArgumentException.class,
				() -> csg.save3MF(dir.resolve("part.stl").toString(), boxAndSphere()));
	}
}

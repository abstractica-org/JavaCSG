package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Reads a 3MF package back for structural checks, independently of the production reader. */
final class ThreeMFTestSupport
{
	static final String CORE_NS = "http://schemas.microsoft.com/3dmanufacturing/core/2015/02";

	private ThreeMFTestSupport()
	{
	}

	/** The parts of the zip, by name. */
	static Map<String, byte[]> parts(Path file) throws Exception
	{
		Map<String, byte[]> res = new HashMap<>();
		try (ZipFile zip = new ZipFile(file.toFile()))
		{
			for (ZipEntry e : java.util.Collections.list(zip.entries()))
			{
				res.put(e.getName(), zip.getInputStream(e).readAllBytes());
			}
		}
		return res;
	}

	static Document xml(byte[] data) throws Exception
	{
		DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
		f.setNamespaceAware(true);
		return f.newDocumentBuilder().parse(new ByteArrayInputStream(data));
	}

	static List<Element> elements(Element parent, String localName)
	{
		NodeList nl = parent.getElementsByTagNameNS(CORE_NS, localName);
		List<Element> res = new ArrayList<>();
		for (int i = 0; i < nl.getLength(); i++)
		{
			res.add((Element) nl.item(i));
		}
		return res;
	}

	/** One object's mesh: vertices as x,y,z triples and triangles as index triples. */
	record Mesh(double[][] vertices, int[][] triangles, Element[] triangleElements)
	{
		double volume()
		{
			double v = 0;
			for (int[] t : triangles)
			{
				double[] a = vertices[t[0]], b = vertices[t[1]], c = vertices[t[2]];
				v += a[0] * (b[1] * c[2] - b[2] * c[1]) - a[1] * (b[0] * c[2] - b[2] * c[0])
						+ a[2] * (b[0] * c[1] - b[1] * c[0]);
			}
			return v / 6;
		}
	}

	static Mesh mesh(Element object)
	{
		List<Element> vs = elements(object, "vertex");
		List<Element> ts = elements(object, "triangle");
		double[][] verts = new double[vs.size()][];
		for (int i = 0; i < vs.size(); i++)
		{
			Element v = vs.get(i);
			verts[i] = new double[]{Double.parseDouble(v.getAttribute("x")),
					Double.parseDouble(v.getAttribute("y")), Double.parseDouble(v.getAttribute("z"))};
		}
		int[][] tris = new int[ts.size()][];
		for (int i = 0; i < ts.size(); i++)
		{
			Element t = ts.get(i);
			tris[i] = new int[]{Integer.parseInt(t.getAttribute("v1")),
					Integer.parseInt(t.getAttribute("v2")), Integer.parseInt(t.getAttribute("v3"))};
		}
		return new Mesh(verts, tris, ts.toArray(new Element[0]));
	}
}

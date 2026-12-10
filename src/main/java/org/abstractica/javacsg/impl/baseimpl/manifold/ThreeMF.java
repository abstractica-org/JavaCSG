package org.abstractica.javacsg.impl.baseimpl.manifold;

import manifold3d.FloatVector;
import manifold3d.Manifold;
import manifold3d.ManifoldVector;
import manifold3d.UIntVector;
import manifold3d.manifold.MeshGL;
import manifold3d.pub.OpType;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Reads and writes 3MF packages (3MF Core Specification 1.3): a zip holding
 * [Content_Types].xml, _rels/.rels and the model part 3D/3dmodel.model.
 * <p>
 * The writer emits one object (the saved geometry) and one build item, in
 * millimetres, like the OpenSCAD backend's export. Colours, if any, are written
 * as a core {@code <basematerials>} group with a per-triangle {@code pid}/{@code p1}.
 */
final class ThreeMF
{
	static final String CORE_NS = "http://schemas.microsoft.com/3dmanufacturing/core/2015/02";
	private static final String RELS_NS = "http://schemas.openxmlformats.org/package/2006/relationships";
	private static final String MODEL_REL_TYPE = "http://schemas.microsoft.com/3dmanufacturing/2013/01/3dmodel";
	private static final String MODEL_PATH = "3D/3dmodel.model";

	/** Colour of triangles that were never coloured (OpenSCAD's default face colour). */
	static final double[] DEFAULT_COLOR = {0xF9 / 255.0, 0xD7 / 255.0, 0x2C / 255.0, 1.0};

	private ThreeMF()
	{
	}

	/** A triangle mesh with optional per-triangle colours. */
	record Mesh(float[] xyz, int[] triangles, List<double[]> colors, int[] triangleColor)
	{
		int numVert()
		{
			return xyz.length / 3;
		}

		int numTri()
		{
			return triangles.length / 3;
		}
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Writing
	////////////////////////////////////////////////////////////////////////////////////////////////

	static void write(String fileName, Mesh mesh) throws IOException
	{
		File file = new File(fileName);
		File parent = file.getAbsoluteFile().getParentFile();
		if (parent != null && !parent.exists())
		{
			parent.mkdirs();
		}
		try (ZipOutputStream zip = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(file))))
		{
			putText(zip, "[Content_Types].xml",
					"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
					"<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">\n" +
					"  <Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>\n" +
					"  <Default Extension=\"model\" ContentType=\"application/vnd.ms-package.3dmanufacturing-3dmodel+xml\"/>\n" +
					"</Types>\n");
			putText(zip, "_rels/.rels",
					"<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
					"<Relationships xmlns=\"" + RELS_NS + "\">\n" +
					"  <Relationship Target=\"/" + MODEL_PATH + "\" Id=\"rel0\" Type=\"" + MODEL_REL_TYPE + "\"/>\n" +
					"</Relationships>\n");
			zip.putNextEntry(new ZipEntry(MODEL_PATH));
			Writer w = new OutputStreamWriter(new NonClosingStream(zip), StandardCharsets.UTF_8);
			writeModel(w, mesh);
			w.flush();
			zip.closeEntry();
		}
	}

	private static void putText(ZipOutputStream zip, String name, String text) throws IOException
	{
		zip.putNextEntry(new ZipEntry(name));
		zip.write(text.getBytes(StandardCharsets.UTF_8));
		zip.closeEntry();
	}

	private static void writeModel(Writer w, Mesh mesh) throws IOException
	{
		w.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
		w.write("<model unit=\"millimeter\" xml:lang=\"en-US\" xmlns=\"" + CORE_NS + "\">\n");
		w.write("  <metadata name=\"Application\">JavaCSG (Manifold backend)</metadata>\n");
		w.write("  <resources>\n");
		if (mesh.numTri() == 0)
		{
			// A mesh object needs triangles; an empty geometry is a model with nothing in it.
			w.write("  </resources>\n");
			w.write("  <build/>\n");
			w.write("</model>\n");
			return;
		}
		boolean colored = mesh.triangleColor() != null && !mesh.colors().isEmpty();
		int objectId = 1;
		if (colored)
		{
			// Material 0 is the default colour; mesh colour i is material i + 1.
			w.write("    <basematerials id=\"1\">\n");
			writeBase(w, "default", DEFAULT_COLOR);
			for (int i = 0; i < mesh.colors().size(); i++)
			{
				writeBase(w, "color" + (i + 1), mesh.colors().get(i));
			}
			w.write("    </basematerials>\n");
			objectId = 2;
		}
		w.write("    <object id=\"" + objectId + "\" type=\"model\"" + (colored ? " pid=\"1\" pindex=\"0\"" : "") + ">\n");
		w.write("      <mesh>\n");
		w.write("        <vertices>\n");
		float[] xyz = mesh.xyz();
		StringBuilder sb = new StringBuilder(64);
		for (int i = 0; i < mesh.numVert(); i++)
		{
			sb.setLength(0);
			sb.append("          <vertex x=\"").append(number(xyz[i * 3]))
					.append("\" y=\"").append(number(xyz[i * 3 + 1]))
					.append("\" z=\"").append(number(xyz[i * 3 + 2])).append("\"/>\n");
			w.write(sb.toString());
		}
		w.write("        </vertices>\n");
		w.write("        <triangles>\n");
		int[] tris = mesh.triangles();
		for (int t = 0; t < mesh.numTri(); t++)
		{
			sb.setLength(0);
			sb.append("          <triangle v1=\"").append(tris[t * 3])
					.append("\" v2=\"").append(tris[t * 3 + 1])
					.append("\" v3=\"").append(tris[t * 3 + 2]).append('"');
			if (colored)
			{
				sb.append(" pid=\"1\" p1=\"").append(mesh.triangleColor()[t] + 1).append('"');
			}
			sb.append("/>\n");
			w.write(sb.toString());
		}
		w.write("        </triangles>\n");
		w.write("      </mesh>\n");
		w.write("    </object>\n");
		w.write("  </resources>\n");
		w.write("  <build>\n");
		w.write("    <item objectid=\"" + objectId + "\"/>\n");
		w.write("  </build>\n");
		w.write("</model>\n");
	}

	private static void writeBase(Writer w, String name, double[] rgba) throws IOException
	{
		w.write("      <base name=\"" + name + "\" displaycolor=\"" + hexColor(rgba) + "\"/>\n");
	}

	static String hexColor(double[] rgba)
	{
		return String.format(Locale.ROOT, "#%02X%02X%02X%02X",
				channel(rgba[0]), channel(rgba[1]), channel(rgba[2]), channel(rgba[3]));
	}

	private static int channel(double v)
	{
		return (int) Math.round(Math.max(0, Math.min(1, v)) * 255);
	}

	/** Shortest decimal that reads back as the same float, without an exponent. */
	private static String number(float f)
	{
		if (f == 0)
		{
			return "0";
		}
		String s = Float.toString(f);
		if (s.indexOf('E') >= 0)
		{
			s = new BigDecimal(s).toPlainString();
		}
		if (s.endsWith(".0"))
		{
			s = s.substring(0, s.length() - 2);
		}
		return s;
	}

	/** Lets the model writer be flushed without closing the zip stream. */
	private static final class NonClosingStream extends OutputStream
	{
		private final OutputStream out;

		NonClosingStream(OutputStream out)
		{
			this.out = out;
		}

		@Override
		public void write(int b) throws IOException
		{
			out.write(b);
		}

		@Override
		public void write(byte[] b, int off, int len) throws IOException
		{
			out.write(b, off, len);
		}

		@Override
		public void flush() throws IOException
		{
			out.flush();
		}

		@Override
		public void close()
		{
		}
	}

	////////////////////////////////////////////////////////////////////////////////////////////////
	// Reading
	////////////////////////////////////////////////////////////////////////////////////////////////

	/**
	 * Reads the build of a 3MF package as one solid: every build item's object
	 * (meshes and components, with their transforms), scaled to millimetres and
	 * unioned. Colours and other properties are ignored.
	 */
	static Manifold read(String fileName) throws IOException
	{
		byte[] modelBytes;
		try (ZipFile zip = new ZipFile(fileName))
		{
			String modelPath = MODEL_PATH;
			ZipEntry relsEntry = zip.getEntry("_rels/.rels");
			if (relsEntry != null)
			{
				Document rels = parse(zip.getInputStream(relsEntry).readAllBytes(), fileName);
				NodeList nl = rels.getElementsByTagNameNS(RELS_NS, "Relationship");
				for (int i = 0; i < nl.getLength(); i++)
				{
					Element rel = (Element) nl.item(i);
					if (MODEL_REL_TYPE.equals(rel.getAttribute("Type")))
					{
						modelPath = rel.getAttribute("Target").replaceFirst("^/", "");
						break;
					}
				}
			}
			ZipEntry modelEntry = zip.getEntry(modelPath);
			if (modelEntry == null)
			{
				throw new IOException(fileName + " is not a 3MF file: it has no model part " + modelPath);
			}
			modelBytes = zip.getInputStream(modelEntry).readAllBytes();
		}

		Element model = parse(modelBytes, fileName).getDocumentElement();
		double unit = unitScale(model.getAttribute("unit"), fileName);
		Map<String, Element> objects = new HashMap<>();
		for (Element o : children(child(model, "resources"), "object"))
		{
			objects.put(o.getAttribute("id"), o);
		}

		List<float[]> xyzParts = new ArrayList<>();
		List<int[]> triParts = new ArrayList<>();
		Element build = child(model, "build");
		if (build != null)
		{
			for (Element item : children(build, "item"))
			{
				double[] m = scale(parseTransform(item.getAttribute("transform")), unit);
				collect(objects, item.getAttribute("objectid"), m, xyzParts, triParts, 0, fileName);
			}
		}

		ManifoldVector solids = new ManifoldVector();
		int count = 0;
		for (int i = 0; i < xyzParts.size(); i++)
		{
			long[] tris = new long[triParts.get(i).length];
			for (int k = 0; k < tris.length; k++)
			{
				tris[k] = triParts.get(i)[k];
			}
			MeshGL mesh = new MeshGL();
			mesh.numProp(3);
			mesh.vertProperties(FloatVector.FromArray(xyzParts.get(i)));
			mesh.triVerts(UIntVector.FromArray(tris));
			mesh.Merge();
			Manifold solid = new Manifold(mesh);
			if (solid.status() != 0)
			{
				throw new IOException(fileName + ": a mesh in the 3MF file is not a closed manifold " +
						"(Manifold error code " + solid.status() + ")");
			}
			solids.pushBack(solid);
			count++;
		}
		if (count == 0)
		{
			return new Manifold();
		}
		return count == 1 ? solids.get(0) : Manifold.BatchBoolean(solids, OpType.Add);
	}

	private static void collect(Map<String, Element> objects, String id, double[] transform,
	                            List<float[]> xyzParts, List<int[]> triParts, int depth, String fileName)
			throws IOException
	{
		Element object = objects.get(id);
		if (object == null)
		{
			throw new IOException(fileName + ": the 3MF file refers to object " + id + ", which it does not define");
		}
		if (depth > 64)
		{
			throw new IOException(fileName + ": the 3MF file's components nest too deeply (a cycle?)");
		}
		Element mesh = child(object, "mesh");
		if (mesh != null)
		{
			List<Element> vs = children(child(mesh, "vertices"), "vertex");
			float[] xyz = new float[vs.size() * 3];
			for (int i = 0; i < vs.size(); i++)
			{
				Element v = vs.get(i);
				double x = Double.parseDouble(v.getAttribute("x"));
				double y = Double.parseDouble(v.getAttribute("y"));
				double z = Double.parseDouble(v.getAttribute("z"));
				double[] m = transform;
				xyz[i * 3] = (float) (x * m[0] + y * m[3] + z * m[6] + m[9]);
				xyz[i * 3 + 1] = (float) (x * m[1] + y * m[4] + z * m[7] + m[10]);
				xyz[i * 3 + 2] = (float) (x * m[2] + y * m[5] + z * m[8] + m[11]);
			}
			// A mirroring transform turns the triangles inside out; turn them back.
			boolean flip = determinant(transform) < 0;
			List<Element> ts = children(child(mesh, "triangles"), "triangle");
			int[] tris = new int[ts.size() * 3];
			for (int i = 0; i < ts.size(); i++)
			{
				Element t = ts.get(i);
				int v1 = Integer.parseInt(t.getAttribute("v1"));
				int v2 = Integer.parseInt(t.getAttribute("v2"));
				int v3 = Integer.parseInt(t.getAttribute("v3"));
				tris[i * 3] = v1;
				tris[i * 3 + 1] = flip ? v3 : v2;
				tris[i * 3 + 2] = flip ? v2 : v3;
			}
			xyzParts.add(xyz);
			triParts.add(tris);
		}
		Element components = child(object, "components");
		if (components != null)
		{
			for (Element c : children(components, "component"))
			{
				double[] local = parseTransform(c.getAttribute("transform"));
				collect(objects, c.getAttribute("objectid"), compose(local, transform),
						xyzParts, triParts, depth + 1, fileName);
			}
		}
	}

	/** 3MF transform "m00 m01 m02 m10 m11 m12 m20 m21 m22 m30 m31 m32" (row vectors: p' = p M). */
	private static double[] parseTransform(String s)
	{
		if (s == null || s.isBlank())
		{
			return new double[]{1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0};
		}
		String[] parts = s.trim().split("\\s+");
		double[] m = new double[12];
		for (int i = 0; i < 12; i++)
		{
			m[i] = Double.parseDouble(parts[i]);
		}
		return m;
	}

	/** First a, then b. */
	private static double[] compose(double[] a, double[] b)
	{
		double[] r = new double[12];
		for (int row = 0; row < 4; row++)
		{
			for (int col = 0; col < 3; col++)
			{
				double v = row == 3 ? b[9 + col] : 0;
				for (int k = 0; k < 3; k++)
				{
					v += a[row * 3 + k] * b[k * 3 + col];
				}
				r[row * 3 + col] = v;
			}
		}
		return r;
	}

	private static double[] scale(double[] m, double s)
	{
		double[] r = m.clone();
		for (int i = 0; i < 12; i++)
		{
			r[i] *= s;
		}
		return r;
	}

	private static double determinant(double[] m)
	{
		return m[0] * (m[4] * m[8] - m[5] * m[7]) - m[1] * (m[3] * m[8] - m[5] * m[6]) + m[2] * (m[3] * m[7] - m[4] * m[6]);
	}

	private static double unitScale(String unit, String fileName) throws IOException
	{
		return switch (unit == null || unit.isEmpty() ? "millimeter" : unit)
		{
			case "micron" -> 0.001;
			case "millimeter" -> 1;
			case "centimeter" -> 10;
			case "inch" -> 25.4;
			case "foot" -> 304.8;
			case "meter" -> 1000;
			default -> throw new IOException(fileName + ": unknown 3MF unit \"" + unit + "\"");
		};
	}

	private static Document parse(byte[] data, String fileName) throws IOException
	{
		try
		{
			DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
			f.setNamespaceAware(true);
			f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			f.setExpandEntityReferences(false);
			return f.newDocumentBuilder().parse(new ByteArrayInputStream(data));
		}
		catch (ParserConfigurationException | SAXException e)
		{
			throw new IOException(fileName + ": invalid XML in 3MF file: " + e.getMessage(), e);
		}
	}

	private static Element child(Element parent, String localName)
	{
		if (parent == null)
		{
			return null;
		}
		for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling())
		{
			if (n instanceof Element e && CORE_NS.equals(e.getNamespaceURI()) && localName.equals(e.getLocalName()))
			{
				return e;
			}
		}
		return null;
	}

	private static List<Element> children(Element parent, String localName)
	{
		List<Element> res = new ArrayList<>();
		if (parent == null)
		{
			return res;
		}
		for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling())
		{
			if (n instanceof Element e && CORE_NS.equals(e.getNamespaceURI()) && localName.equals(e.getLocalName()))
			{
				res.add(e);
			}
		}
		return res;
	}
}

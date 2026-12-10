package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.CrossSection;
import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.JoinType;
import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.Manifold;
import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.MeshGL;
import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.OpType;
import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.Polygons;

import org.abstractica.javacsg.*;
import org.abstractica.javacsg.impl.baseimpl.BundledFont;
import org.abstractica.javacsg.impl.baseimpl.JavaCSGBase;
import org.abstractica.javacsg.impl.Vector2DImpl;
import org.abstractica.javacsg.impl.Vector3DImpl;

import java.awt.Font;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.PathIterator;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.LinkedHashMap;

public class JavaCSGBaseManifoldImpl implements JavaCSGBase
{
	private static final double RAD_TO_DEG = 180.0 / Math.PI;

	// OffsetNode::miter_limit in OpenSCAD
	private static final double OPENSCAD_MITER_LIMIT = 1000000.0;

	// Manifold original ID -> RGBA colour. Original IDs are unique in the process, so
	// one map serves every backend instance; entries are a few bytes per color3D call.
	private static final Map<Integer, double[]> COLORS = new ConcurrentHashMap<>();

	// An empty geometry has no bounding box: Manifold reports NaN/infinite corners for it.
	// The OpenSCAD backend fails here too (OpenSCAD refuses to export an empty object).
	private static final String EMPTY_BOUNDS_MESSAGE =
			"The geometry is empty, so it has no bounds (getMin/getMax). " +
			"This happens e.g. for the intersection of solids that do not touch.";

	private final Font awtFont;
	private final FontRenderContext frc;
	private final double textScale;

	public JavaCSGBaseManifoldImpl()
	{
		// The bundled JetBrains Mono Bold, never a system font: text looks the same
		// everywhere and matches the OpenSCAD backend, which is given the same file.
		this.awtFont = BundledFont.awtFont().deriveFont(100f);
		this.frc = new FontRenderContext(null, true, true);
		GlyphVector gv = awtFont.createGlyphVector(frc, "M");
		double advanceWidth = gv.getGlyphMetrics(0).getAdvance();
		this.textScale = 1.0 / advanceWidth;
	}

	/** The font text is drawn in (for tests). */
	Font textFont()
	{
		return awtFont;
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 2D Polygon
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry2D polygon2D(Iterable<Vector2D> vertices)
	{
		List<Vector2D> vertList = new ArrayList<>();
		for (Vector2D v : vertices)
		{
			vertList.add(v);
		}
		return new Geometry2DImpl(evenOdd(List.of(contour(vertList))));
	}

	@Override
	public Geometry2D polygon2D(Iterable<Vector2D> vertices, Iterable<? extends Iterable<Integer>> paths)
	{
		List<Vector2D> vertList = new ArrayList<>();
		for (Vector2D v : vertices)
		{
			vertList.add(v);
		}

		List<double[]> contours = new ArrayList<>();
		for (Iterable<Integer> path : paths)
		{
			List<Vector2D> pathVerts = new ArrayList<>();
			for (int idx : path)
			{
				pathVerts.add(vertList.get(idx));
			}
			contours.add(contour(pathVerts));
		}
		return new Geometry2DImpl(evenOdd(contours));
	}

	private static double[] contour(List<Vector2D> vertices)
	{
		double[] xy = new double[vertices.size() * 2];
		for (int i = 0; i < vertices.size(); i++)
		{
			xy[2 * i] = vertices.get(i).x();
			xy[2 * i + 1] = vertices.get(i).y();
		}
		return xy;
	}

	/** The region the contours enclose under the even-odd fill rule. */
	private static CrossSection evenOdd(List<double[]> contours)
	{
		try (Polygons polygons = Polygons.of(contours))
		{
			return CrossSection.evenOdd(polygons);
		}
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 2D Transformations
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Transform2D identity2D()
	{
		return Transform2DIdentity.INSTANCE;
	}

	@Override
	public Transform2D compose2D(List<Transform2D> transforms)
	{
		return new Transform2DComposed(transforms);
	}

	@Override
	public Transform2D translate2D(double x, double y)
	{
		return new Transform2DTranslate(x, y);
	}

	@Override
	public Transform2D rotate2D(Angle angle)
	{
		return new Transform2DRotate(angle);
	}

	@Override
	public Transform2D scale2D(double x, double y)
	{
		return new Transform2DScale(x, y);
	}

	@Override
	public Transform2D mirror2D(double normX, double normY)
	{
		return new Transform2DMirror(normX, normY);
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 2D Operations
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry2D union2D(Iterable<Geometry2D> geometries)
	{
		List<CrossSection> sections = new ArrayList<>();
		for (Geometry2D g : geometries)
		{
			sections.add(((Geometry2DImpl) g).getCrossSection());
		}
		if (sections.isEmpty())
		{
			return new Geometry2DImpl(CrossSection.empty());
		}
		if (sections.size() == 1)
		{
			return new Geometry2DImpl(sections.get(0));
		}
		return new Geometry2DImpl(CrossSection.batchBoolean(sections, OpType.ADD));
	}

	@Override
	public Geometry2D intersection2D(Iterable<Geometry2D> geometries)
	{
		List<CrossSection> sections = new ArrayList<>();
		for (Geometry2D g : geometries)
		{
			sections.add(((Geometry2DImpl) g).getCrossSection());
		}
		if (sections.isEmpty())
		{
			return new Geometry2DImpl(CrossSection.empty());
		}
		if (sections.size() == 1)
		{
			return new Geometry2DImpl(sections.get(0));
		}
		return new Geometry2DImpl(CrossSection.batchBoolean(sections, OpType.INTERSECT));
	}

	@Override
	public Geometry2D difference2D(Geometry2D filled, Iterable<Geometry2D> cutouts)
	{
		CrossSection filledCS = ((Geometry2DImpl) filled).getCrossSection();
		List<CrossSection> cutoutList = new ArrayList<>();
		for (Geometry2D g : cutouts)
		{
			cutoutList.add(((Geometry2DImpl) g).getCrossSection());
		}
		if (cutoutList.isEmpty())
		{
			return new Geometry2DImpl(filledCS);
		}
		// filled minus all cutouts in one batch boolean (the first minus the rest)
		List<CrossSection> all = new ArrayList<>(cutoutList.size() + 1);
		all.add(filledCS);
		all.addAll(cutoutList);
		return new Geometry2DImpl(CrossSection.batchBoolean(all, OpType.SUBTRACT));
	}

	@Override
	public Geometry2D hull2D(Iterable<Geometry2D> geometries)
	{
		List<CrossSection> sections = new ArrayList<>();
		for (Geometry2D g : geometries)
		{
			sections.add(((Geometry2DImpl) g).getCrossSection());
		}
		return new Geometry2DImpl(CrossSection.batchHull(sections));
	}

	@Override
	public Geometry2D offset2D(double delta, boolean chamfer, Iterable<Geometry2D> geometries)
	{
		// Union all geometries first
		CrossSection combined = unionCrossSections(geometries);
		// chamfer=false → Miter (sharp corners), chamfer=true → Square (chamfered)
		JoinType joinType = chamfer ? JoinType.SQUARE : JoinType.MITER;
		// OpenSCAD's offset(delta=) uses a mitre limit of 1e6, i.e. never cuts a mitre;
		// Manifold's usual limit of 2 would blunt every corner sharper than 60 degrees.
		return new Geometry2DImpl(combined.offset(delta, joinType, OPENSCAD_MITER_LIMIT, 0));
	}

	@Override
	public Geometry2D offsetRound2D(double radius, int angularResolution, Iterable<Geometry2D> geometries)
	{
		CrossSection combined = unionCrossSections(geometries);
		return new Geometry2DImpl(combined.offset(radius, JoinType.ROUND, 2.0, angularResolution));
	}

	private CrossSection unionCrossSections(Iterable<Geometry2D> geometries)
	{
		List<CrossSection> sections = new ArrayList<>();
		for (Geometry2D g : geometries)
		{
			sections.add(((Geometry2DImpl) g).getCrossSection());
		}
		if (sections.isEmpty())
		{
			return CrossSection.empty();
		}
		if (sections.size() == 1)
		{
			return sections.get(0);
		}
		return CrossSection.batchBoolean(sections, OpType.ADD);
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 2D Text
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry2D char2D(char ch, double width, int angularResolution)
	{
		CrossSection glyph = glyphToCrossSection(ch, curveSegments(angularResolution));
		double scale = width * textScale;
		CrossSection scaled = glyph.scale(scale, scale);
		return new Geometry2DImpl(scaled);
	}

	@Override
	public Geometry2D char2D(char ch, double width, double height, int angularResolution)
	{
		CrossSection glyph = glyphToCrossSection(ch, curveSegments(angularResolution));
		double scaleX = textScale * width;
		double scaleY = textScale * 0.5 * height;
		CrossSection scaled = glyph.scale(scaleX, scaleY);
		return new Geometry2DImpl(scaled);
	}

	@Override
	public double charHeight2D(double width)
	{
		return 2 * width;
	}

	@Override
	public double charBaseline2D(double height)
	{
		return 0.2 * height;
	}

	/**
	 * Straight segments per glyph curve, as OpenSCAD's FreetypeRenderer computes them for
	 * {@code $fn}: max(floor(fragments / 8 + 1), 2), where fragments = max($fn, 3). Using
	 * the same count makes both backends flatten each curve into the same polygon.
	 */
	static int curveSegments(int angularResolution)
	{
		int fragments = Math.max(angularResolution, 3);
		return Math.max((int) Math.floor(fragments / 8.0 + 1.0), 2);
	}

	private CrossSection glyphToCrossSection(char ch, int segments)
	{
		GlyphVector gv = awtFont.createGlyphVector(frc, new char[]{ch});
		Shape outline = gv.getOutline();

		AffineTransform yFlip = new AffineTransform(1, 0, 0, -1, 0, 0);
		PathIterator pi = outline.getPathIterator(yFlip);

		List<double[]> contours = new ArrayList<>();
		List<Double> current = null;
		double[] coords = new double[6];
		double x = 0, y = 0;

		while (!pi.isDone())
		{
			int type = pi.currentSegment(coords);
			switch (type)
			{
				case PathIterator.SEG_MOVETO:
					addContour(contours, current);
					current = new ArrayList<>();
					x = coords[0];
					y = coords[1];
					current.add(x);
					current.add(y);
					break;

				case PathIterator.SEG_LINETO:
					if (current != null)
					{
						x = coords[0];
						y = coords[1];
						current.add(x);
						current.add(y);
					}
					break;

				case PathIterator.SEG_CLOSE:
					addContour(contours, current);
					current = null;
					break;

				case PathIterator.SEG_QUADTO:
					if (current != null)
					{
						for (int i = 1; i <= segments; i++)
						{
							double t = (double) i / segments, u = 1 - t;
							current.add(u * u * x + 2 * u * t * coords[0] + t * t * coords[2]);
							current.add(u * u * y + 2 * u * t * coords[1] + t * t * coords[3]);
						}
						x = coords[2];
						y = coords[3];
					}
					break;

				case PathIterator.SEG_CUBICTO:
					if (current != null)
					{
						for (int i = 1; i <= segments; i++)
						{
							double t = (double) i / segments, u = 1 - t;
							current.add(u * u * u * x + 3 * u * u * t * coords[0] + 3 * u * t * t * coords[2] + t * t * t * coords[4]);
							current.add(u * u * u * y + 3 * u * u * t * coords[1] + 3 * u * t * t * coords[3] + t * t * t * coords[5]);
						}
						x = coords[4];
						y = coords[5];
					}
					break;
			}
			pi.next();
		}
		addContour(contours, current);

		if (contours.isEmpty())
		{
			return CrossSection.empty();
		}
		return evenOdd(contours);
	}

	private static void addContour(List<double[]> contours, List<Double> xy)
	{
		if (xy == null || xy.isEmpty())
		{
			return;
		}
		double[] arr = new double[xy.size()];
		for (int i = 0; i < arr.length; i++)
		{
			arr[i] = xy.get(i);
		}
		contours.add(arr);
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 3D Polyhedron
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	/**
	 * Builds a polyhedron the way the OpenSCAD backend does: faces are expected in
	 * OpenSCAD's winding (clockwise seen from outside), but faces wound the other
	 * way give the same solid, because the winding is chosen from the sign of the
	 * enclosed volume. Faces with more than three vertices may be concave; they
	 * are triangulated by ear clipping. A polyhedron that is not a closed
	 * manifold is rejected with an {@link IllegalArgumentException}.
	 */
	@Override
	public Geometry3D polyhedron3D(Iterable<Vector3D> vertices, Iterable<? extends Iterable<Integer>> faces)
	{
		List<Vector3D> vertList = new ArrayList<>();
		for (Vector3D v : vertices)
		{
			vertList.add(v);
		}

		List<int[]> triangles = new ArrayList<>();
		int faceIndex = 0;
		for (Iterable<Integer> face : faces)
		{
			List<Integer> faceVerts = new ArrayList<>();
			for (Integer idx : face)
			{
				if (idx == null || idx < 0 || idx >= vertList.size())
				{
					throw new IllegalArgumentException("polyhedron3D: face " + faceIndex +
							" refers to vertex " + idx + ", but there are only " + vertList.size() +
							" vertices (valid indices are 0.." + (vertList.size() - 1) + ")");
				}
				faceVerts.add(idx);
			}
			if (faceVerts.size() < 3)
			{
				throw new IllegalArgumentException("polyhedron3D: face " + faceIndex +
						" has " + faceVerts.size() + " vertices; a face needs at least 3");
			}
			PolygonTriangulator.triangulate(vertList, faceVerts, triangles);
			++faceIndex;
		}

		// Signed volume by the divergence theorem. Manifold wants faces counter-clockwise
		// seen from outside (positive volume); OpenSCAD's convention gives a negative one.
		double signedVolume = 0;
		for (int[] tri : triangles)
		{
			Vector3D a = vertList.get(tri[0]);
			Vector3D b = vertList.get(tri[1]);
			Vector3D c = vertList.get(tri[2]);
			signedVolume += a.x() * (b.y() * c.z() - b.z() * c.y())
					- a.y() * (b.x() * c.z() - b.z() * c.x())
					+ a.z() * (b.x() * c.y() - b.y() * c.x());
		}
		boolean flip = signedVolume < 0;

		float[] flatVerts = new float[vertList.size() * 3];
		for (int i = 0; i < vertList.size(); i++)
		{
			Vector3D v = vertList.get(i);
			flatVerts[i * 3] = (float) v.x();
			flatVerts[i * 3 + 1] = (float) v.y();
			flatVerts[i * 3 + 2] = (float) v.z();
		}

		int[] flatTris = new int[triangles.size() * 3];
		for (int i = 0; i < triangles.size(); i++)
		{
			int[] tri = triangles.get(i);
			flatTris[i * 3] = tri[0];
			flatTris[i * 3 + 1] = flip ? tri[2] : tri[1];
			flatTris[i * 3 + 2] = flip ? tri[1] : tri[2];
		}

		Manifold manifold;
		// Vertices at the same position under different indices are welded, as OpenSCAD does.
		try (MeshGL raw = MeshGL.of(flatVerts, 3, flatTris); MeshGL mesh = raw.merge())
		{
			manifold = solidOf(mesh);
		}
		int status = manifold.status();
		if (status != 0)
		{
			throw new IllegalArgumentException("polyhedron3D: Manifold rejected the polyhedron (" +
					manifoldError(status) + "). The faces must form a closed manifold surface: " +
					"every edge shared by exactly two faces, no holes, no self-intersections.");
		}
		return new Geometry3DImpl(manifold);
	}

	/**
	 * A solid from a mesh, without the mesh's degenerate (zero-area) triangles, which
	 * would otherwise end up in STL and 3MF output. An invalid mesh gives an empty
	 * solid whose status() says why.
	 */
	static Manifold solidOf(MeshGL mesh)
	{
		return clean(Manifold.of(mesh));
	}

	/**
	 * {@code raw} without degenerate triangles; {@code raw} is freed. Manifold 4 keeps
	 * them in solids built from meshes, extrusions and revolutions (e.g. the slivers at
	 * the poles of a revolved sphere), where 3.x removed them.
	 */
	private static Manifold clean(Manifold raw)
	{
		try (raw)
		{
			return raw.removeDegenerates();
		}
	}

	private static String manifoldError(int status)
	{
		// manifold::Manifold::Error, in declaration order
		String[] names = {"NoError", "NonFiniteVertex", "NotManifold: the polyhedron is not a closed manifold",
				"VertexOutOfBounds", "PropertiesWrongLength", "MissingPositionProperties",
				"MergeVectorsDifferentLengths", "MergeIndexOutOfBounds", "TransformWrongLength",
				"RunIndexWrongLength", "FaceIDWrongLength", "InvalidConstruction", "ResultTooLarge",
				"InvalidTangents", "Cancelled"};
		return status >= 0 && status < names.length ? names[status] : "error code " + status;
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 2D to 3D Operations
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry3D linearExtrude(double height, Angle twist, double scale, int slices, boolean centerZ, Geometry2D geometry)
	{
		CrossSection cs = ((Geometry2DImpl) geometry).getCrossSection();
		// As OpenSCAD's linear_extrude: a positive twist is clockwise seen from +z, and
		// slices counts the segments along z. Manifold twists counter-clockwise and counts
		// the cross-sections inserted between bottom and top. Mirroring the profile in y,
		// twisting counter-clockwise and mirroring back gives the clockwise twist while
		// keeping the diagonal Manifold splits each twisted side face along: negating the
		// twist instead flips that diagonal, so the side faces cave in (a 90 degree twist
		// of a 4x2 rectangle in 4 slices loses 18 % of its volume that way).
		int nDivisions = Math.max(slices, 1) - 1;
		Manifold extruded;
		if (twist.asDegrees() == 0)
		{
			try (Polygons polys = cs.toPolygons())
			{
				extruded = clean(Manifold.extrude(polys, height, nDivisions, 0, scale, scale));
			}
		}
		else
		{
			try (CrossSection mirrored = cs.mirror(0, 1);
			     Polygons polys = mirrored.toPolygons();
			     Manifold ccw = Manifold.extrude(polys, height, nDivisions, twist.asDegrees(), scale, scale))
			{
				extruded = clean(ccw.mirror(0, 1, 0));
			}
		}
		if (centerZ)
		{
			extruded = extruded.translate(0, 0, -height / 2.0);
		}
		return new Geometry3DImpl(extruded);
	}

	@Override
	public Geometry3D linearExtrude(double height, boolean centerZ, Geometry2D geometry)
	{
		CrossSection cs = ((Geometry2DImpl) geometry).getCrossSection();
		Manifold extruded;
		try (Polygons polys = cs.toPolygons())
		{
			extruded = clean(Manifold.extrude(polys, height, 1, 0.0, 1.0, 1.0));
		}
		if (centerZ)
		{
			extruded = extruded.translate(0, 0, -height / 2.0);
		}
		return new Geometry3DImpl(extruded);
	}

	@Override
	public Geometry3D rotateExtrude(Angle angle, int angularResolution, Geometry2D geometry)
	{
		CrossSection cs = ((Geometry2DImpl) geometry).getCrossSection();
		try (Polygons polys = cs.toPolygons())
		{
			// As OpenSCAD's rotate_extrude(angle=a, $fn=n): max(n, 3) segments per full
			// circle, a partial angle gets ceil(n * a / 360) of them (Manifold 4 does the
			// scaling; below 3 it would pick a count from the size instead).
			int segments = Math.max(angularResolution, 3);
			return new Geometry3DImpl(clean(Manifold.revolve(polys, segments, angle.asDegrees())));
		}
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 3D to 2D Operations
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry2D project(boolean cutAtZeroZ, Geometry3D geometry)
	{
		Manifold m = ((Geometry3DImpl) geometry).getManifold();
		if (m.isEmpty())
		{
			// Manifold's native slice() throws "Vec out of range" on an empty solid
			return new Geometry2DImpl(CrossSection.empty());
		}
		try (Polygons polys = cutAtZeroZ ? m.slice(0) : m.project())
		{
			if (cutAtZeroZ)
			{
				return new Geometry2DImpl(CrossSection.evenOdd(polys));
			}
			// Manifold 4's project() no longer simplifies; 1e-6 gives the 3.x outline.
			try (CrossSection outline = CrossSection.evenOdd(polys))
			{
				return new Geometry2DImpl(outline.simplify(1e-6));
			}
		}
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 3D Transformations
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Transform3D identity3D()
	{
		return Transform3DIdentity.INSTANCE;
	}

	@Override
	public Transform3D compose3D(List<Transform3D> transforms)
	{
		return new Transform3DComposed(transforms);
	}

	@Override
	public Transform3D translate3D(double x, double y, double z)
	{
		return new Transform3DTranslate(x, y, z);
	}

	@Override
	public Transform3D rotate3DX(Angle angle)
	{
		return new Transform3DRotateX(angle.asRadians());
	}

	@Override
	public Transform3D rotate3DY(Angle angle)
	{
		return new Transform3DRotateY(angle.asRadians());
	}

	@Override
	public Transform3D rotate3DZ(Angle angle)
	{
		return new Transform3DRotateZ(angle.asRadians());
	}

	@Override
	public Transform3D scale3D(double x, double y, double z)
	{
		return new Transform3DScale(x, y, z);
	}

	@Override
	public Transform3D mirror3D(double normX, double normY, double normZ)
	{
		return new Transform3DMirror(normX, normY, normZ);
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 3D Operations
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry3D union3D(Iterable<Geometry3D> geometries)
	{
		List<Manifold> manifolds = new ArrayList<>();
		for (Geometry3D g : geometries)
		{
			manifolds.add(((Geometry3DImpl) g).getManifold());
		}
		if (manifolds.isEmpty())
		{
			return new Geometry3DImpl(Manifold.empty());
		}
		if (manifolds.size() == 1)
		{
			return new Geometry3DImpl(manifolds.get(0));
		}
		return new Geometry3DImpl(Manifold.batchBoolean(manifolds, OpType.ADD));
	}

	@Override
	public Geometry3D intersection3D(Iterable<Geometry3D> geometries)
	{
		List<Manifold> manifolds = new ArrayList<>();
		for (Geometry3D g : geometries)
		{
			manifolds.add(((Geometry3DImpl) g).getManifold());
		}
		if (manifolds.isEmpty())
		{
			return new Geometry3DImpl(Manifold.empty());
		}
		if (manifolds.size() == 1)
		{
			return new Geometry3DImpl(manifolds.get(0));
		}
		return new Geometry3DImpl(Manifold.batchBoolean(manifolds, OpType.INTERSECT));
	}

	@Override
	public Geometry3D difference3D(Geometry3D solid, Iterable<Geometry3D> cutouts)
	{
		Manifold filledM = ((Geometry3DImpl) solid).getManifold();
		List<Manifold> cutoutList = new ArrayList<>();
		for (Geometry3D g : cutouts)
		{
			cutoutList.add(((Geometry3DImpl) g).getManifold());
		}
		if (cutoutList.isEmpty())
		{
			return new Geometry3DImpl(filledM);
		}
		// solid minus all cutouts in one batch boolean (the first minus the rest)
		List<Manifold> all = new ArrayList<>(cutoutList.size() + 1);
		all.add(filledM);
		all.addAll(cutoutList);
		return new Geometry3DImpl(Manifold.batchBoolean(all, OpType.SUBTRACT));
	}

	@Override
	public Geometry3D hull3D(Iterable<Geometry3D> geometries)
	{
		List<Manifold> manifolds = new ArrayList<>();
		for (Geometry3D g : geometries)
		{
			manifolds.add(((Geometry3DImpl) g).getManifold());
		}
		return new Geometry3DImpl(Manifold.batchHull(manifolds));
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// Color
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	/**
	 * Colours a solid. The solid becomes a new Manifold "original" (asOriginal), and its
	 * original ID is mapped to the colour. Manifold keeps each original's ID on its
	 * triangles through transforms and booleans, so on output every triangle can be
	 * given its source's colour: a union keeps each part's colour, the faces a
	 * difference cuts get the cutter's colour, and an outer colour replaces the
	 * colours inside it (as in OpenSCAD).
	 */
	@Override
	public Geometry3D color3D(Color color, Geometry3D geometry)
	{
		Manifold m = ((Geometry3DImpl) geometry).getManifold();
		if (m.isEmpty())
		{
			return geometry;
		}
		Manifold colored = m.asOriginal();
		COLORS.put(colored.originalID(), new double[]{color.r(), color.g(), color.b(), color.a()});
		return new Geometry3DImpl(colored);
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// View
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public void view(Geometry2D geometry)
	{
		view(geometry, 0);
	}

	@Override
	public void view(Geometry3D geometry)
	{
		view(geometry, 0);
	}

	@Override
	public void view(Geometry2D geometry, int windowID)
	{
		// Extrude 2D to thin 3D shape for visualization
		CrossSection cs = ((Geometry2DImpl) geometry).getCrossSection();
		Manifold extruded;
		try (Polygons polys = cs.toPolygons())
		{
			extruded = Manifold.extrude(polys, 1.0, 1, 0.0, 1.0, 1.0);
		}
		try
		{
			STLWriter.write("STL/View" + windowID + ".stl", extruded);
		}
		catch (IOException e)
		{
			throw new RuntimeException("Could not view geometry!", e);
		}
	}

	@Override
	public void view(Geometry3D geometry, int windowID)
	{
		Manifold m = ((Geometry3DImpl) geometry).getManifold();
		try
		{
			STLWriter.write("STL/View" + windowID + ".stl", m);
		}
		catch (IOException e)
		{
			throw new RuntimeException("Could not view geometry!", e);
		}
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// Cache
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry2D cache(Geometry2D geometry)
	{
		// Manifold operates in-memory; no external caching needed
		return geometry;
	}

	@Override
	public Geometry3D cache(Geometry3D geometry)
	{
		// Manifold operates in-memory; no external caching needed
		return geometry;
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// STL I/O
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry3D loadSTL(String fileName) throws IOException
	{
		try (MeshGL mesh = STLWriter.read(fileName))
		{
			return new Geometry3DImpl(solidOf(mesh));
		}
	}

	@Override
	public void saveSTL(String fileName, Geometry3D geometry) throws IOException
	{
		Manifold m = ((Geometry3DImpl) geometry).getManifold();
		STLWriter.write(fileName, m);
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// 3MF I/O
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	@Override
	public Geometry3D load3MF(String fileName) throws IOException
	{
		return new Geometry3DImpl(ThreeMF.read(fileName));
	}

	@Override
	public void save3MF(String fileName, Geometry3D geometry) throws IOException
	{
		if (!fileName.endsWith(".3mf"))
		{
			throw new IllegalArgumentException("File name must end with .3mf");
		}
		Manifold m = ((Geometry3DImpl) geometry).getManifold();
		ThreeMF.write(fileName, toMesh(m));
	}

	private static ThreeMF.Mesh toMesh(Manifold manifold)
	{
		int numProp;
		int numVert;
		float[] props;
		int[] tris;
		int[] runIndex;
		int[] runOriginalID;
		try (MeshGL mesh = manifold.getMesh())
		{
			numProp = mesh.numProp();
			numVert = mesh.numVert();
			props = mesh.vertProperties();
			tris = mesh.triVerts();
			runIndex = mesh.runIndex();
			runOriginalID = mesh.runOriginalID();
		}
		float[] xyz = new float[numVert * 3];
		for (int i = 0; i < numVert; i++)
		{
			xyz[i * 3] = props[i * numProp];
			xyz[i * 3 + 1] = props[i * numProp + 1];
			xyz[i * 3 + 2] = props[i * numProp + 2];
		}

		// Per-triangle colour from the triangle runs: run r covers triVerts[runIndex[r], runIndex[r+1])
		// and comes from the original with ID runOriginalID[r].
		int numTri = tris.length / 3;
		List<double[]> colors = new ArrayList<>();
		int[] triangleColor = null;
		Map<String, Integer> colorIndex = new LinkedHashMap<>();
		for (int r = 0; r < runOriginalID.length && r + 1 < runIndex.length; r++)
		{
			double[] rgba = COLORS.get(runOriginalID[r]);
			if (rgba == null)
			{
				continue;
			}
			if (triangleColor == null)
			{
				triangleColor = new int[numTri];
				java.util.Arrays.fill(triangleColor, -1);
			}
			String key = ThreeMF.hexColor(rgba);
			Integer index = colorIndex.get(key);
			if (index == null)
			{
				index = colors.size();
				colorIndex.put(key, index);
				colors.add(rgba);
			}
			for (int t = runIndex[r] / 3; t < runIndex[r + 1] / 3; t++)
			{
				triangleColor[t] = index;
			}
		}
		return new ThreeMF.Mesh(xyz, tris, colors, triangleColor);
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// Inner Geometry Wrapper Classes
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	public static class Geometry2DImpl implements Geometry2D
	{
		private final CrossSection crossSection;
		private Vector2D min;
		private Vector2D max;

		public Geometry2DImpl(CrossSection crossSection)
		{
			this.crossSection = crossSection;
			this.min = null;
			this.max = null;
		}

		public CrossSection getCrossSection()
		{
			return crossSection;
		}

		@Override
		public void debugMark()
		{
			// No-op for Manifold backend
		}

		@Override
		public void disable()
		{
			// No-op for Manifold backend
		}

		@Override
		public Vector2D getMin()
		{
			if (min == null)
			{
				calculateMinMax();
			}
			return min;
		}

		@Override
		public Vector2D getMax()
		{
			if (max == null)
			{
				calculateMinMax();
			}
			return max;
		}

		private void calculateMinMax()
		{
			if (crossSection.isEmpty())
			{
				throw new IllegalStateException(EMPTY_BOUNDS_MESSAGE);
			}
			double[] b = crossSection.bounds();
			min = new Vector2DImpl(b[0], b[1]);
			max = new Vector2DImpl(b[2], b[3]);
		}
	}

	public static class Geometry3DImpl implements Geometry3D
	{
		private final Manifold manifold;
		private Vector3D min;
		private Vector3D max;

		public Geometry3DImpl(Manifold manifold)
		{
			this.manifold = manifold;
			this.min = null;
			this.max = null;
		}

		public Manifold getManifold()
		{
			return manifold;
		}

		@Override
		public void debugMark()
		{
			// No-op for Manifold backend
		}

		@Override
		public void disable()
		{
			// No-op for Manifold backend
		}

		@Override
		public Vector3D getMin()
		{
			if (min == null)
			{
				calculateMinMax();
			}
			return min;
		}

		@Override
		public Vector3D getMax()
		{
			if (max == null)
			{
				calculateMinMax();
			}
			return max;
		}

		private void calculateMinMax()
		{
			if (manifold.isEmpty())
			{
				throw new IllegalStateException(EMPTY_BOUNDS_MESSAGE);
			}
			double[] b = manifold.boundingBox();
			min = new Vector3DImpl(b[0], b[1], b[2]);
			max = new Vector3DImpl(b[3], b[4], b[5]);
		}
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// Inner Transform2D Classes
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	private static class Transform2DIdentity implements Transform2D
	{
		public static final Transform2DIdentity INSTANCE = new Transform2DIdentity();

		private Transform2DIdentity() {}

		@Override
		public Transform2D inverse()
		{
			return this;
		}

		@Override
		public Vector2D transformPoint(Vector2D vector)
		{
			return vector;
		}

		@Override
		public Vector2D transformDirection(Vector2D vector)
		{
			return vector;
		}

		@Override
		public Geometry2D transform(Geometry2D geometry)
		{
			return geometry;
		}

		@Override
		public Transform3D asTransform3D()
		{
			return Transform3DIdentity.INSTANCE;
		}
	}

	private static class Transform2DComposed implements Transform2D
	{
		private List<Transform2D> list;

		public Transform2DComposed(List<Transform2D> children)
		{
			for (Transform2D child : children)
			{
				if (child instanceof Transform2DIdentity)
				{
					continue;
				}
				if (child instanceof Transform2DComposed composed)
				{
					if (composed.list == null)
					{
						continue;
					}
					if (list == null)
					{
						list = new ArrayList<>(composed.list);
					}
					else
					{
						list.addAll(composed.list);
					}
				}
				else
				{
					if (list == null)
					{
						list = new ArrayList<>();
					}
					list.add(child);
				}
			}
		}

		@Override
		public Transform2D inverse()
		{
			if (list == null)
			{
				return this;
			}
			List<Transform2D> inverseList = new ArrayList<>(list.size());
			for (Transform2D t : list.reversed())
			{
				inverseList.add(t.inverse());
			}
			return new Transform2DComposed(inverseList);
		}

		@Override
		public Vector2D transformPoint(Vector2D vector)
		{
			if (list == null)
			{
				return vector;
			}
			for (Transform2D transform : list.reversed())
			{
				vector = transform.transformPoint(vector);
			}
			return vector;
		}

		@Override
		public Vector2D transformDirection(Vector2D vector)
		{
			if (list == null)
			{
				return vector;
			}
			for (Transform2D transform : list.reversed())
			{
				vector = transform.transformDirection(vector);
			}
			return vector;
		}

		@Override
		public Geometry2D transform(Geometry2D geometry)
		{
			if (list == null)
			{
				return geometry;
			}
			for (Transform2D transform : list.reversed())
			{
				geometry = transform.transform(geometry);
			}
			return geometry;
		}

		@Override
		public Transform3D asTransform3D()
		{
			List<Transform3D> transform3DList = new ArrayList<>();
			if (list != null)
			{
				for (Transform2D transform2D : list)
				{
					transform3DList.add(transform2D.asTransform3D());
				}
			}
			return new Transform3DComposed(transform3DList);
		}
	}

	private static class Transform2DTranslate implements Transform2D
	{
		private final double x;
		private final double y;

		public Transform2DTranslate(double x, double y)
		{
			this.x = x;
			this.y = y;
		}

		@Override
		public Transform2D inverse()
		{
			return new Transform2DTranslate(-x, -y);
		}

		@Override
		public Vector2D transformPoint(Vector2D vector)
		{
			return new Vector2DImpl(vector.x() + x, vector.y() + y);
		}

		@Override
		public Vector2D transformDirection(Vector2D vector)
		{
			return vector;
		}

		@Override
		public Geometry2D transform(Geometry2D geometry)
		{
			CrossSection cs = ((Geometry2DImpl) geometry).getCrossSection();
			return new Geometry2DImpl(cs.translate(x, y));
		}

		@Override
		public Transform3D asTransform3D()
		{
			return new Transform3DTranslate(x, y, 0);
		}
	}

	private static class Transform2DRotate implements Transform2D
	{
		private final double rad;
		private final double cos;
		private final double sin;

		public Transform2DRotate(double rad)
		{
			this.rad = rad;
			cos = Math.cos(rad);
			sin = Math.sin(rad);
		}

		public Transform2DRotate(Angle angle)
		{
			this(angle.asRadians());
		}

		@Override
		public Transform2D inverse()
		{
			return new Transform2DRotate(-rad);
		}

		@Override
		public Vector2D transformPoint(Vector2D vector)
		{
			double vx = vector.x();
			double vy = vector.y();
			return new Vector2DImpl(vx * cos - vy * sin, vx * sin + vy * cos);
		}

		@Override
		public Vector2D transformDirection(Vector2D vector)
		{
			return transformPoint(vector);
		}

		@Override
		public Geometry2D transform(Geometry2D geometry)
		{
			CrossSection cs = ((Geometry2DImpl) geometry).getCrossSection();
			return new Geometry2DImpl(cs.rotate(rad * RAD_TO_DEG));
		}

		@Override
		public Transform3D asTransform3D()
		{
			return new Transform3DRotateZ(rad);
		}
	}

	private static class Transform2DScale implements Transform2D
	{
		private final double sx;
		private final double sy;

		public Transform2DScale(double sx, double sy)
		{
			this.sx = sx;
			this.sy = sy;
		}

		@Override
		public Transform2D inverse()
		{
			return new Transform2DScale(1.0 / sx, 1.0 / sy);
		}

		@Override
		public Vector2D transformPoint(Vector2D vector)
		{
			return new Vector2DImpl(vector.x() * sx, vector.y() * sy);
		}

		@Override
		public Vector2D transformDirection(Vector2D vector)
		{
			return new Vector2DImpl(vector.x() * sx, vector.y() * sy);
		}

		@Override
		public Geometry2D transform(Geometry2D geometry)
		{
			CrossSection cs = ((Geometry2DImpl) geometry).getCrossSection();
			return new Geometry2DImpl(cs.scale(sx, sy));
		}

		@Override
		public Transform3D asTransform3D()
		{
			return new Transform3DScale(sx, sy, 1.0);
		}
	}

	private static class Transform2DMirror implements Transform2D
	{
		private final double normX;
		private final double normY;

		public Transform2DMirror(double normX, double normY)
		{
			this.normX = normX;
			this.normY = normY;
		}

		@Override
		public Transform2D inverse()
		{
			return this;
		}

		@Override
		public Vector2D transformPoint(Vector2D vector)
		{
			double vx = vector.x();
			double vy = vector.y();
			double d = vx * normX + vy * normY;
			return new Vector2DImpl(vx - 2 * d * normX, vy - 2 * d * normY);
		}

		@Override
		public Vector2D transformDirection(Vector2D vector)
		{
			return transformPoint(vector);
		}

		@Override
		public Geometry2D transform(Geometry2D geometry)
		{
			CrossSection cs = ((Geometry2DImpl) geometry).getCrossSection();
			return new Geometry2DImpl(cs.mirror(normX, normY));
		}

		@Override
		public Transform3D asTransform3D()
		{
			return new Transform3DMirror(normX, normY, 0);
		}
	}

	/////////////////////////////////////////////////////////////////////////////////////////////////////////
	/// Inner Transform3D Classes
	/////////////////////////////////////////////////////////////////////////////////////////////////////////

	private static class Transform3DIdentity implements Transform3D
	{
		public static final Transform3DIdentity INSTANCE = new Transform3DIdentity();

		private Transform3DIdentity() {}

		@Override
		public Transform3D inverse()
		{
			return this;
		}

		@Override
		public Vector3D transformPoint(Vector3D vector)
		{
			return vector;
		}

		@Override
		public Vector3D transformDirection(Vector3D vector)
		{
			return vector;
		}

		@Override
		public Geometry3D transform(Geometry3D geometry)
		{
			return geometry;
		}
	}

	private static class Transform3DComposed implements Transform3D
	{
		private List<Transform3D> list;

		public Transform3DComposed(List<Transform3D> children)
		{
			for (Transform3D child : children)
			{
				if (child instanceof Transform3DIdentity)
				{
					continue;
				}
				if (child instanceof Transform3DComposed composed)
				{
					if (composed.list == null)
					{
						continue;
					}
					if (list == null)
					{
						list = new ArrayList<>(composed.list);
					}
					else
					{
						list.addAll(composed.list);
					}
				}
				else
				{
					if (list == null)
					{
						list = new ArrayList<>();
					}
					list.add(child);
				}
			}
		}

		@Override
		public Transform3D inverse()
		{
			if (list == null)
			{
				return this;
			}
			List<Transform3D> inverseList = new ArrayList<>(list.size());
			for (Transform3D t : list.reversed())
			{
				inverseList.add(t.inverse());
			}
			return new Transform3DComposed(inverseList);
		}

		@Override
		public Vector3D transformPoint(Vector3D vector)
		{
			if (list == null)
			{
				return vector;
			}
			for (Transform3D transform : list.reversed())
			{
				vector = transform.transformPoint(vector);
			}
			return vector;
		}

		@Override
		public Vector3D transformDirection(Vector3D vector)
		{
			if (list == null)
			{
				return vector;
			}
			for (Transform3D transform : list.reversed())
			{
				vector = transform.transformDirection(vector);
			}
			return vector;
		}

		@Override
		public Geometry3D transform(Geometry3D geometry)
		{
			if (list == null)
			{
				return geometry;
			}
			for (Transform3D transform : list.reversed())
			{
				geometry = transform.transform(geometry);
			}
			return geometry;
		}
	}

	private static class Transform3DTranslate implements Transform3D
	{
		private final double x;
		private final double y;
		private final double z;

		public Transform3DTranslate(double x, double y, double z)
		{
			this.x = x;
			this.y = y;
			this.z = z;
		}

		@Override
		public Transform3D inverse()
		{
			return new Transform3DTranslate(-x, -y, -z);
		}

		@Override
		public Vector3D transformPoint(Vector3D vector)
		{
			return new Vector3DImpl(vector.x() + x, vector.y() + y, vector.z() + z);
		}

		@Override
		public Vector3D transformDirection(Vector3D vector)
		{
			return vector;
		}

		@Override
		public Geometry3D transform(Geometry3D geometry)
		{
			Manifold m = ((Geometry3DImpl) geometry).getManifold();
			return new Geometry3DImpl(m.translate(x, y, z));
		}
	}

	private static class Transform3DRotateX implements Transform3D
	{
		private final double rad;
		private final double sin;
		private final double cos;

		public Transform3DRotateX(double rad)
		{
			this.rad = rad;
			this.sin = Math.sin(rad);
			this.cos = Math.cos(rad);
		}

		@Override
		public Transform3D inverse()
		{
			return new Transform3DRotateX(-rad);
		}

		@Override
		public Vector3D transformPoint(Vector3D vector)
		{
			double vy = vector.y();
			double vz = vector.z();
			return new Vector3DImpl(vector.x(), vy * cos - vz * sin, vy * sin + vz * cos);
		}

		@Override
		public Vector3D transformDirection(Vector3D vector)
		{
			return transformPoint(vector);
		}

		@Override
		public Geometry3D transform(Geometry3D geometry)
		{
			Manifold m = ((Geometry3DImpl) geometry).getManifold();
			return new Geometry3DImpl(m.rotate(rad * RAD_TO_DEG, 0, 0));
		}
	}

	private static class Transform3DRotateY implements Transform3D
	{
		private final double rad;
		private final double sin;
		private final double cos;

		public Transform3DRotateY(double rad)
		{
			this.rad = rad;
			this.sin = Math.sin(rad);
			this.cos = Math.cos(rad);
		}

		@Override
		public Transform3D inverse()
		{
			return new Transform3DRotateY(-rad);
		}

		@Override
		public Vector3D transformPoint(Vector3D vector)
		{
			double vx = vector.x();
			double vz = vector.z();
			return new Vector3DImpl(vx * cos + vz * sin, vector.y(), -vx * sin + vz * cos);
		}

		@Override
		public Vector3D transformDirection(Vector3D vector)
		{
			return transformPoint(vector);
		}

		@Override
		public Geometry3D transform(Geometry3D geometry)
		{
			Manifold m = ((Geometry3DImpl) geometry).getManifold();
			return new Geometry3DImpl(m.rotate(0, rad * RAD_TO_DEG, 0));
		}
	}

	private static class Transform3DRotateZ implements Transform3D
	{
		private final double rad;
		private final double sin;
		private final double cos;

		public Transform3DRotateZ(double rad)
		{
			this.rad = rad;
			this.sin = Math.sin(rad);
			this.cos = Math.cos(rad);
		}

		@Override
		public Transform3D inverse()
		{
			return new Transform3DRotateZ(-rad);
		}

		@Override
		public Vector3D transformPoint(Vector3D vector)
		{
			double vx = vector.x();
			double vy = vector.y();
			return new Vector3DImpl(vx * cos - vy * sin, vx * sin + vy * cos, vector.z());
		}

		@Override
		public Vector3D transformDirection(Vector3D vector)
		{
			return transformPoint(vector);
		}

		@Override
		public Geometry3D transform(Geometry3D geometry)
		{
			Manifold m = ((Geometry3DImpl) geometry).getManifold();
			return new Geometry3DImpl(m.rotate(0, 0, rad * RAD_TO_DEG));
		}
	}

	private static class Transform3DScale implements Transform3D
	{
		private final double sx;
		private final double sy;
		private final double sz;

		public Transform3DScale(double sx, double sy, double sz)
		{
			this.sx = sx;
			this.sy = sy;
			this.sz = sz;
		}

		@Override
		public Transform3D inverse()
		{
			return new Transform3DScale(1.0 / sx, 1.0 / sy, 1.0 / sz);
		}

		@Override
		public Vector3D transformPoint(Vector3D vector)
		{
			return new Vector3DImpl(vector.x() * sx, vector.y() * sy, vector.z() * sz);
		}

		@Override
		public Vector3D transformDirection(Vector3D vector)
		{
			return new Vector3DImpl(vector.x() * sx, vector.y() * sy, vector.z() * sz);
		}

		@Override
		public Geometry3D transform(Geometry3D geometry)
		{
			Manifold m = ((Geometry3DImpl) geometry).getManifold();
			return new Geometry3DImpl(m.scale(sx, sy, sz));
		}
	}

	private static class Transform3DMirror implements Transform3D
	{
		private final double normX;
		private final double normY;
		private final double normZ;

		public Transform3DMirror(double normX, double normY, double normZ)
		{
			this.normX = normX;
			this.normY = normY;
			this.normZ = normZ;
		}

		@Override
		public Transform3D inverse()
		{
			return this;
		}

		@Override
		public Vector3D transformPoint(Vector3D vector)
		{
			double vx = vector.x();
			double vy = vector.y();
			double vz = vector.z();
			double d = vx * normX + vy * normY + vz * normZ;
			return new Vector3DImpl(vx - 2 * d * normX, vy - 2 * d * normY, vz - 2 * d * normZ);
		}

		@Override
		public Vector3D transformDirection(Vector3D vector)
		{
			return transformPoint(vector);
		}

		@Override
		public Geometry3D transform(Geometry3D geometry)
		{
			Manifold m = ((Geometry3DImpl) geometry).getManifold();
			return new Geometry3DImpl(m.mirror(normX, normY, normZ));
		}
	}
}

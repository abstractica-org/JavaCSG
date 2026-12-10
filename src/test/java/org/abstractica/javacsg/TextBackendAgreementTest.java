package org.abstractica.javacsg;

import org.abstractica.javacsg.impl.baseimpl.manifold.JavaCSGBaseManifoldImpl;
import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.CrossSection;
import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.Manifold;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Both backends draw text in the bundled JetBrains Mono Bold and flatten its curves into
 * the same number of segments, so the same text gives the same 2D shape in each.
 * The OpenSCAD side is extruded 1 high, rendered to STL and measured with Manifold
 * (volume = area). Needs OpenSCAD on the PATH; skipped where it is missing.
 * <p>
 * Tolerances: area within 0.05% relative, every bounding-box side within 0.0005 per unit
 * of letter width. The leftover difference is STL's single-precision coordinates and
 * OpenSCAD's own numerics, not the font.
 */
class TextBackendAgreementTest
{
	private static final double AREA_REL_TOL = 5e-4;
	private static final double BOUNDS_TOL_PER_WIDTH = 5e-4;

	@TempDir
	Path dir;

	static boolean openscadOnPath()
	{
		String path = System.getenv("PATH");
		if (path == null) return false;
		for (String d : path.split(File.pathSeparator))
		{
			if (new File(d, "openscad").canExecute() || new File(d, "openscad.exe").canExecute()) return true;
		}
		return false;
	}

	private record Measure(double area, double[] bounds) // bounds: minX, minY, maxX, maxY
	{
	}

	private static Measure manifold(Geometry2D g)
	{
		CrossSection cs = assertInstanceOf(JavaCSGBaseManifoldImpl.Geometry2DImpl.class, g).getCrossSection();
		return new Measure(cs.area(), cs.bounds());
	}

	private Measure openscad(JavaCSG os, JavaCSG mf, Geometry2D g, String name) throws Exception
	{
		String stl = dir.resolve(name + ".stl").toString();
		os.saveSTL(stl, os.linearExtrude(1, false, g));
		Manifold m = assertInstanceOf(JavaCSGBaseManifoldImpl.Geometry3DImpl.class, mf.loadSTL(stl)).getManifold();
		double[] bb = m.boundingBox(); // minX, minY, minZ, maxX, maxY, maxZ
		return new Measure(m.volume(), new double[]{bb[0], bb[1], bb[3], bb[4]});
	}

	private void agree(String name, double width, Function<JavaCSG, Geometry2D> shape) throws Exception
	{
		JavaCSG mf = JavaCSGFactory.createManifold();
		JavaCSG os = JavaCSGFactory.createOpenSCAD();
		Measure a = manifold(shape.apply(mf));
		Measure b = openscad(os, mf, shape.apply(os), name);
		double maxSide = 0;
		for (int i = 0; i < 4; i++) maxSide = Math.max(maxSide, Math.abs(a.bounds[i] - b.bounds[i]));
		System.out.printf("%-10s area manifold %.5f openscad %.5f (rel %.2e); bounds max diff %.5f (%.2e per width)%n",
				name, a.area, b.area, Math.abs(a.area - b.area) / a.area, maxSide, maxSide / width);
		assertEquals(a.area, b.area, AREA_REL_TOL * a.area, name + ": area");
		for (int i = 0; i < 4; i++)
		{
			assertEquals(a.bounds[i], b.bounds[i], BOUNDS_TOL_PER_WIDTH * width, name + ": bounds[" + i + "]");
		}
	}

	@Test
	void text2DAgrees() throws Exception
	{
		assumeTrue(openscadOnPath(), "openscad is not on the PATH");
		agree("text", 5, csg -> csg.text2D("Hello, JavaCSG 0123 @&%!", 5, 64));
	}

	@Test
	void text2DWithHeightAgrees() throws Exception
	{
		assumeTrue(openscadOnPath(), "openscad is not on the PATH");
		agree("textWH", 3, csg -> csg.text2D("Rg8Q?", 3, 9, 32));
	}

	@Test
	void char2DAgrees() throws Exception
	{
		assumeTrue(openscadOnPath(), "openscad is not on the PATH");
		agree("charO", 10, csg -> csg.char2D('O', 10, 16));
		agree("charG", 10, csg -> csg.char2D('g', 10, 128));
		agree("char8WH", 4, csg -> csg.char2D('8', 4, 12, 64));
	}

	@Test
	void aCharacterAdvancesByItsWidthInBothBackends() throws Exception
	{
		assumeTrue(openscadOnPath(), "openscad is not on the PATH");
		// "MM" is one 'M' wide plus the letter width: the sizing callers rely on.
		JavaCSG mf = JavaCSGFactory.createManifold();
		JavaCSG os = JavaCSGFactory.createOpenSCAD();
		double w = 7;
		Measure m1 = manifold(mf.text2D("M", w, 32));
		Measure m2 = manifold(mf.text2D("MM", w, 32));
		assertEquals(w, (m2.bounds[2] - m2.bounds[0]) - (m1.bounds[2] - m1.bounds[0]), 1e-9);
		Measure o1 = openscad(os, mf, os.text2D("M", w, 32), "M1");
		Measure o2 = openscad(os, mf, os.text2D("MM", w, 32), "M2");
		assertEquals(w, (o2.bounds[2] - o2.bounds[0]) - (o1.bounds[2] - o1.bounds[0]), 1e-3);
	}
}

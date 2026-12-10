package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.impl.baseimpl.BundledFont;
import org.junit.jupiter.api.Test;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.geom.PathIterator;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Manifold backend draws text in the bundled JetBrains Mono Bold, read from the jar,
 * and never looks a font up on the system (where it would get whatever is installed:
 * before 2026-12-10 it asked for "Consolas" and fell back to Java's MONOSPACED).
 * Glyph outlines identical to the jar's font file for all of printable ASCII rule out a
 * system font of the same name too, unless it were byte-identical.
 */
class ManifoldBundledFontTest
{
	private static final FontRenderContext FRC = new FontRenderContext(null, true, true);

	private static List<Double> outline(Font f, char ch)
	{
		PathIterator pi = f.createGlyphVector(FRC, new char[]{ch}).getOutline().getPathIterator(null);
		List<Double> out = new ArrayList<>();
		double[] c = new double[6];
		while (!pi.isDone())
		{
			int type = pi.currentSegment(c);
			out.add((double) type);
			for (double v : c) out.add(v);
			Arrays.fill(c, 0);
			pi.next();
		}
		return out;
	}

	@Test
	void textFontIsTheBundledJetBrainsMonoBold() throws Exception
	{
		Font used = new JavaCSGBaseManifoldImpl().textFont();
		assertEquals("JetBrains Mono", used.getFamily());
		assertEquals("JetBrains Mono Bold", used.getFontName());

		// Same glyph outlines as the font file in the jar, for every printable ASCII character
		Font fromJar;
		try (InputStream in = getClass().getResourceAsStream(BundledFont.RESOURCE))
		{
			assertNotNull(in, "bundled font on the class path");
			fromJar = Font.createFont(Font.TRUETYPE_FONT, in).deriveFont(used.getSize2D());
		}
		for (char ch = 32; ch < 127; ch++)
		{
			assertEquals(outline(fromJar, ch), outline(used, ch), "glyph '" + ch + "'");
		}
	}

	@Test
	void theFontFileForOpenSCADIsAnExactCopyAndLicensed() throws Exception
	{
		Path file = BundledFont.file();
		assertTrue(file.isAbsolute());
		assertArrayEquals(BundledFont.bytes(), Files.readAllBytes(file));
		assertEquals(file, BundledFont.file(), "extracted once");
		try (InputStream ofl = getClass().getResourceAsStream("/fonts/OFL.txt"))
		{
			assertNotNull(ofl, "the SIL OFL ships beside the font");
			assertTrue(new String(ofl.readAllBytes()).contains("SIL OPEN FONT LICENSE Version 1.1"));
		}
	}
}

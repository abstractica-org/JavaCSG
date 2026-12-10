package org.abstractica.javacsg.impl.baseimpl;

import org.abstractica.javacsg.impl.baseimpl.manifold.ffm.NativeLoader;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.font.FontRenderContext;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The one font JavaCSG draws text in: JetBrains Mono Bold (v2.304), bundled in the jar at
 * {@code /fonts/JetBrainsMono-Bold.ttf} with its licence, the SIL Open Font License 1.1
 * ({@code /fonts/OFL.txt}). Both backends use this file, never a system font, so text
 * looks the same on every machine and in both backends.
 * <p>
 * The Manifold backend reads it with {@link Font#createFont}; OpenSCAD needs a file on
 * disk, so {@link #file()} copies it to a cache directory the way {@link NativeLoader}
 * copies the native library: a directory named after the file's SHA-256, written through
 * a temporary file and an atomic rename, so concurrent JVMs are safe. Directories tried,
 * in order: the system property {@code javacsg.font.dir}, if set;
 * {@code <java.io.tmpdir>/javacsg-fonts-<user.name>}; {@code <user.home>/.cache/javacsg/fonts}.
 */
public final class BundledFont
{
	/** The font's family name, as OpenSCAD's {@code text(font=...)} selects it. */
	public static final String FAMILY = "JetBrains Mono";
	/** The font's style name. */
	public static final String STYLE = "Bold";
	/** The font's resource path in the jar. */
	public static final String RESOURCE = "/fonts/JetBrainsMono-Bold.ttf";
	private static final String FILE_NAME = "JetBrainsMono-Bold.ttf";

	private static byte[] bytes;
	private static Font font;
	private static Path file;

	private BundledFont()
	{
	}

	/** The font's bytes, read once from the jar. */
	public static synchronized byte[] bytes()
	{
		if (bytes == null)
		{
			try (InputStream in = BundledFont.class.getResourceAsStream(RESOURCE))
			{
				if (in == null)
				{
					throw new IllegalStateException("JavaCSG's font " + RESOURCE + " is not on the class path");
				}
				bytes = in.readAllBytes();
			}
			catch (IOException e)
			{
				throw new IllegalStateException("could not read JavaCSG's font " + RESOURCE, e);
			}
		}
		return bytes;
	}

	/** The bundled font at size 1 (derive other sizes from it); never a system font. */
	public static synchronized Font awtFont()
	{
		if (font == null)
		{
			try (InputStream in = new java.io.ByteArrayInputStream(bytes()))
			{
				font = Font.createFont(Font.TRUETYPE_FONT, in);
			}
			catch (IOException | FontFormatException e)
			{
				throw new IllegalStateException("could not load JavaCSG's font " + RESOURCE, e);
			}
		}
		return font;
	}

	/** The advance width of 'M' in ems (0.6 for JetBrains Mono: every glyph has it). */
	public static double advanceEm()
	{
		Font f = awtFont().deriveFont(1000f);
		return f.createGlyphVector(new FontRenderContext(null, true, true), "M")
				.getGlyphMetrics(0).getAdvance() / 1000.0;
	}

	/** The font as a file on disk (extracted on first call), for OpenSCAD. */
	public static synchronized Path file()
	{
		if (file != null)
		{
			return file;
		}
		byte[] b = bytes();
		String hash = NativeLoader.sha256(b);
		List<String> failures = new ArrayList<>();
		for (Path base : cacheCandidates())
		{
			Path f = base.resolve(hash.substring(0, 16)).resolve(FILE_NAME);
			try
			{
				NativeLoader.extract(b, hash, f);
				file = f.toAbsolutePath();
				return file;
			}
			catch (IOException | RuntimeException e)
			{
				failures.add(f + ": " + e);
			}
		}
		throw new IllegalStateException("JavaCSG could not extract its font for OpenSCAD. Tried:\n  " +
				String.join("\n  ", failures) +
				"\nSet -Djavacsg.font.dir=<writable directory> to choose where it is extracted.");
	}

	private static List<Path> cacheCandidates()
	{
		List<Path> list = new ArrayList<>();
		String configured = System.getProperty("javacsg.font.dir");
		if (configured != null && !configured.isBlank())
		{
			list.add(Path.of(configured));
		}
		String tmp = System.getProperty("java.io.tmpdir");
		if (tmp != null && !tmp.isBlank())
		{
			String user = System.getProperty("user.name", "user").replaceAll("[^A-Za-z0-9._-]", "_");
			list.add(Path.of(tmp, "javacsg-fonts-" + user));
		}
		String home = System.getProperty("user.home");
		if (home != null && !home.isBlank())
		{
			list.add(Path.of(home, ".cache", "javacsg", "fonts"));
		}
		return list;
	}
}

package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;

/** The loaded Manifold native library as a whole. */
public final class ManifoldLibrary
{
	private ManifoldLibrary()
	{
	}

	/** Loads the native library (if not yet loaded) and returns Manifold's version {major, minor, patch}. */
	public static int[] version()
	{
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment v = arena.allocate(ValueLayout.JAVA_INT, 3);
			ManifoldC.version(v);
			return v.toArray(ValueLayout.JAVA_INT);
		}
	}
}

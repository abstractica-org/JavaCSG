package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.ref.Reference;

/**
 * ManifoldMeshGL: a triangle mesh with float vertex properties (x, y, z first) and
 * uint32 triangle indices, plus the triangle runs that tell which original each
 * triangle came from. Short-lived: read it into Java arrays and close it.
 * <p>
 * The array getters copy out of buffers the mesh owns; the copies stay valid after
 * the mesh is closed.
 */
public final class MeshGL extends NativeObject
{
	MeshGL(MemorySegment ptr)
	{
		super(ptr, ManifoldC.DELETE_MESHGL);
	}

	/**
	 * Copies a mesh into native memory.
	 *
	 * @param vertProperties numVert * numProp floats; the first three of each vertex are x, y, z
	 * @param numProp        properties per vertex (at least 3)
	 * @param triVerts       three vertex indices per triangle, counter-clockwise seen from outside
	 */
	public static MeshGL of(float[] vertProperties, int numProp, int[] triVerts)
	{
		if (numProp < 3 || vertProperties.length % numProp != 0 || triVerts.length % 3 != 0)
		{
			throw new IllegalArgumentException("mesh arrays have the wrong length");
		}
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment props = arena.allocateFrom(ValueLayout.JAVA_FLOAT, vertProperties);
			MemorySegment tris = arena.allocateFrom(ValueLayout.JAVA_INT, triVerts);
			return new MeshGL(ManifoldC.meshgl(props, vertProperties.length / numProp, numProp,
					tris, triVerts.length / 3));
		}
	}

	/**
	 * A copy in which vertices along open edges that lie at the same position (within
	 * Manifold's default tolerance) are welded, so a mesh with duplicated vertices can
	 * become a manifold.
	 */
	public MeshGL merge()
	{
		try
		{
			return new MeshGL(ManifoldC.meshglMerge(ptr(), 0f));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public int numProp()
	{
		try
		{
			return Math.toIntExact(ManifoldC.meshglNumProp(ptr()));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public int numVert()
	{
		try
		{
			return Math.toIntExact(ManifoldC.meshglNumVert(ptr()));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public int numTri()
	{
		try
		{
			return Math.toIntExact(ManifoldC.meshglNumTri(ptr()));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** numVert * numProp floats. */
	public float[] vertProperties()
	{
		try
		{
			MemorySegment p = ptr();
			long n = ManifoldC.meshglVertPropertiesLength(p);
			return n == 0 ? new float[0] : borrowed(ManifoldC.meshglVertProperties(p), n * 4).toArray(ValueLayout.JAVA_FLOAT);
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** numTri * 3 vertex indices. */
	public int[] triVerts()
	{
		try
		{
			MemorySegment p = ptr();
			long n = ManifoldC.meshglTriLength(p);
			return n == 0 ? new int[0] : borrowed(ManifoldC.meshglTriVerts(p), n * 4).toArray(ValueLayout.JAVA_INT);
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** Run r covers triVerts[runIndex[r], runIndex[r+1]); one longer than {@link #runOriginalID()}. */
	public int[] runIndex()
	{
		try
		{
			MemorySegment p = ptr();
			long n = ManifoldC.meshglRunIndexLength(p);
			return n == 0 ? new int[0] : borrowed(ManifoldC.meshglRunIndex(p), n * 4).toArray(ValueLayout.JAVA_INT);
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** The original ID of each run's source (see {@link Manifold#asOriginal()}). */
	public int[] runOriginalID()
	{
		try
		{
			MemorySegment p = ptr();
			long n = ManifoldC.meshglRunOriginalIdLength(p);
			return n == 0 ? new int[0] : borrowed(ManifoldC.meshglRunOriginalId(p), n * 4).toArray(ValueLayout.JAVA_INT);
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** A buffer the mesh lends out; copied before the mesh can be freed. */
	private static MemorySegment borrowed(MemorySegment address, long bytes)
	{
		if (address.equals(MemorySegment.NULL))
		{
			throw new IllegalStateException("Manifold returned a null buffer for a non-empty array");
		}
		return address.reinterpret(bytes);
	}
}

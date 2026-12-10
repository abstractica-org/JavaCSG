package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.ref.Reference;
import java.util.List;
import java.util.function.Function;

/**
 * ManifoldManifold: an immutable solid. Every operation returns a new Manifold;
 * booleans are evaluated lazily by Manifold when a result is first inspected.
 * Freed by {@link #close()} or, when unreachable, by the cleaner (see {@link NativeObject}).
 */
public final class Manifold extends NativeObject
{
	Manifold(MemorySegment ptr)
	{
		super(ptr, ManifoldC.DELETE_MANIFOLD);
	}

	/** An empty solid. */
	public static Manifold empty()
	{
		return new Manifold(ManifoldC.empty());
	}

	/** A solid from a mesh; check {@link #status()}, a mesh that is not a closed manifold gives an empty solid with an error status. */
	public static Manifold of(MeshGL mesh)
	{
		try
		{
			return new Manifold(ManifoldC.ofMeshgl(mesh.ptr()));
		}
		finally
		{
			Reference.reachabilityFence(mesh);
		}
	}

	/** The union, intersection or (first minus the rest) difference of all solids. */
	public static Manifold batchBoolean(List<Manifold> solids, OpType op)
	{
		return withVec(solids, vec -> new Manifold(ManifoldC.batchBoolean(vec, op.c())));
	}

	/** The convex hull of all solids. */
	public static Manifold batchHull(List<Manifold> solids)
	{
		return withVec(solids, vec -> new Manifold(ManifoldC.batchHull(vec)));
	}

	private static Manifold withVec(List<Manifold> solids, Function<MemorySegment, Manifold> op)
	{
		MemorySegment vec = ManifoldC.manifoldEmptyVec();
		try
		{
			for (Manifold m : solids)
			{
				ManifoldC.manifoldVecPushBack(vec, m.ptr());
			}
			return op.apply(vec);
		}
		finally
		{
			ManifoldC.deleteManifoldVec(vec);
			Reference.reachabilityFence(solids);
		}
	}

	/**
	 * Extrudes polygons along +z.
	 *
	 * @param nDivisions extra copies of the cross-section inserted between bottom and top
	 */
	public static Manifold extrude(Polygons polygons, double height, int nDivisions, double twistDegrees,
	                               double scaleX, double scaleY)
	{
		try
		{
			return new Manifold(ManifoldC.extrude(polygons.ptr(), height, nDivisions, twistDegrees, scaleX, scaleY));
		}
		finally
		{
			Reference.reachabilityFence(polygons);
		}
	}

	/**
	 * Revolves polygons (in the xz half-plane x &ge; 0, given as x, y) about the z axis.
	 *
	 * @param circularSegments segments in a full circle; below 3 Manifold picks a number from the size
	 */
	public static Manifold revolve(Polygons polygons, int circularSegments, double revolveDegrees)
	{
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment quality = circularQuality(arena, circularSegments);
			return new Manifold(ManifoldC.revolve(polygons.ptr(), quality, revolveDegrees));
		}
		finally
		{
			Reference.reachabilityFence(polygons);
		}
	}

	/** ManifoldCircularQuality {segments, Manifold's default min_angle 10 and min_edge_length 1}. */
	static MemorySegment circularQuality(Arena arena, int segments)
	{
		MemorySegment q = arena.allocate(ManifoldC.CIRCULAR_QUALITY);
		q.set(ValueLayout.JAVA_INT, 0, segments);
		q.set(ValueLayout.JAVA_DOUBLE, 8, 10.0);
		q.set(ValueLayout.JAVA_DOUBLE, 16, 1.0);
		return q;
	}

	public Manifold booleanOp(Manifold other, OpType op)
	{
		try
		{
			return new Manifold(ManifoldC.booleanOp(ptr(), other.ptr(), op.c()));
		}
		finally
		{
			Reference.reachabilityFence(this);
			Reference.reachabilityFence(other);
		}
	}

	public Manifold subtract(Manifold other)
	{
		return booleanOp(other, OpType.SUBTRACT);
	}

	public Manifold translate(double x, double y, double z)
	{
		try
		{
			return new Manifold(ManifoldC.translate(ptr(), x, y, z));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** Rotates by the given degrees about x, then y, then z. */
	public Manifold rotate(double xDegrees, double yDegrees, double zDegrees)
	{
		try
		{
			return new Manifold(ManifoldC.rotate(ptr(), xDegrees, yDegrees, zDegrees));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public Manifold scale(double x, double y, double z)
	{
		try
		{
			return new Manifold(ManifoldC.scale(ptr(), x, y, z));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** Mirrors in the plane through the origin with the given normal. */
	public Manifold mirror(double nx, double ny, double nz)
	{
		try
		{
			return new Manifold(ManifoldC.mirror(ptr(), nx, ny, nz));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** The cross-section at z = height. Must not be called on an empty solid. */
	public Polygons slice(double height)
	{
		try
		{
			return new Polygons(ManifoldC.slice(ptr(), height));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** The outline of the solid's projection onto the xy plane. Must not be called on an empty solid. */
	public Polygons project()
	{
		try
		{
			return new Polygons(ManifoldC.project(ptr()));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/**
	 * A copy without degenerate (zero-area) triangles, with coplanar edges collapsed.
	 * Manifold 4 keeps the degenerate triangles of a mesh it is built from (3.x
	 * removed them), so solids built from meshes are cleaned with this.
	 */
	public Manifold removeDegenerates()
	{
		try
		{
			return new Manifold(ManifoldC.removeDegenerates(ptr()));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/**
	 * This solid as a new original, with a fresh original ID. Manifold keeps an
	 * original's ID on its triangles through transforms and booleans (see
	 * {@link MeshGL#runOriginalID()}).
	 */
	public Manifold asOriginal()
	{
		try
		{
			return new Manifold(ManifoldC.asOriginal(ptr(), -1));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** The original ID if this solid is an original, else -1. */
	public int originalID()
	{
		try
		{
			return ManifoldC.originalId(ptr());
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** ManifoldError: 0 is no error. */
	public int status()
	{
		try
		{
			return ManifoldC.status(ptr());
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public boolean isEmpty()
	{
		try
		{
			return ManifoldC.isEmpty(ptr());
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public double volume()
	{
		try
		{
			return ManifoldC.volume(ptr());
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public double surfaceArea()
	{
		try
		{
			return ManifoldC.surfaceArea(ptr());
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
			return Math.toIntExact(ManifoldC.numVert(ptr()));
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
			return Math.toIntExact(ManifoldC.numTri(ptr()));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** {minX, minY, minZ, maxX, maxY, maxZ}; not finite for an empty solid. */
	public double[] boundingBox()
	{
		MemorySegment box = MemorySegment.NULL;
		try (Arena arena = Arena.ofConfined())
		{
			box = ManifoldC.boundingBox(ptr());
			MemorySegment min = ManifoldC.boxMin(arena, box);
			MemorySegment max = ManifoldC.boxMax(arena, box);
			return new double[]{
					min.get(ValueLayout.JAVA_DOUBLE, 0), min.get(ValueLayout.JAVA_DOUBLE, 8), min.get(ValueLayout.JAVA_DOUBLE, 16),
					max.get(ValueLayout.JAVA_DOUBLE, 0), max.get(ValueLayout.JAVA_DOUBLE, 8), max.get(ValueLayout.JAVA_DOUBLE, 16)};
		}
		finally
		{
			if (!box.equals(MemorySegment.NULL))
			{
				ManifoldC.deleteBox(box);
			}
			Reference.reachabilityFence(this);
		}
	}

	/** The solid's triangle mesh (x, y, z per vertex), with its triangle runs. Close it after use. */
	public MeshGL getMesh()
	{
		try
		{
			return new MeshGL(ManifoldC.getMeshgl(ptr()));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}
}

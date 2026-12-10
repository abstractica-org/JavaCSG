package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.ref.Reference;
import java.util.List;
import java.util.function.Function;

/**
 * ManifoldCrossSection: an immutable 2D region. Every operation returns a new one.
 * Freed by {@link #close()} or, when unreachable, by the cleaner (see {@link NativeObject}).
 */
public final class CrossSection extends NativeObject
{
	CrossSection(MemorySegment ptr)
	{
		super(ptr, ManifoldC.DELETE_CROSS_SECTION);
	}

	/** An empty region. */
	public static CrossSection empty()
	{
		return new CrossSection(ManifoldC.csEmpty());
	}

	/** The region the contours enclose under the even-odd fill rule (as OpenSCAD's polygon()). */
	public static CrossSection evenOdd(Polygons polygons)
	{
		try
		{
			return new CrossSection(ManifoldC.csEvenOddPolygons(polygons.ptr()));
		}
		finally
		{
			Reference.reachabilityFence(polygons);
		}
	}

	/** The union, intersection or (first minus the rest) difference of all regions. */
	public static CrossSection batchBoolean(List<CrossSection> sections, OpType op)
	{
		return withVec(sections, vec -> new CrossSection(ManifoldC.csBatchBoolean(vec, op.c())));
	}

	/** The convex hull of all regions. */
	public static CrossSection batchHull(List<CrossSection> sections)
	{
		return withVec(sections, vec -> new CrossSection(ManifoldC.csBatchHull(vec)));
	}

	private static CrossSection withVec(List<CrossSection> sections, Function<MemorySegment, CrossSection> op)
	{
		MemorySegment vec = ManifoldC.csEmptyVec();
		try
		{
			for (CrossSection cs : sections)
			{
				ManifoldC.csVecPushBack(vec, cs.ptr());
			}
			return op.apply(vec);
		}
		finally
		{
			ManifoldC.deleteCsVec(vec);
			Reference.reachabilityFence(sections);
		}
	}

	public CrossSection booleanOp(CrossSection other, OpType op)
	{
		try
		{
			return new CrossSection(ManifoldC.csBoolean(ptr(), other.ptr(), op.c()));
		}
		finally
		{
			Reference.reachabilityFence(this);
			Reference.reachabilityFence(other);
		}
	}

	public CrossSection subtract(CrossSection other)
	{
		return booleanOp(other, OpType.SUBTRACT);
	}

	public CrossSection translate(double x, double y)
	{
		try
		{
			return new CrossSection(ManifoldC.csTranslate(ptr(), x, y));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public CrossSection rotate(double degrees)
	{
		try
		{
			return new CrossSection(ManifoldC.csRotate(ptr(), degrees));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public CrossSection scale(double x, double y)
	{
		try
		{
			return new CrossSection(ManifoldC.csScale(ptr(), x, y));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** Mirrors in the line through the origin with the given normal. */
	public CrossSection mirror(double nx, double ny)
	{
		try
		{
			return new CrossSection(ManifoldC.csMirror(ptr(), nx, ny));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** A copy with vertices removed where that moves the outline by less than {@code tolerance}. */
	public CrossSection simplify(double tolerance)
	{
		try
		{
			return new CrossSection(ManifoldC.csSimplify(ptr(), tolerance));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/**
	 * Grows (delta &gt; 0) or shrinks the region.
	 *
	 * @param circularSegments segments in a full circle for round joins; below 3 Manifold picks a number
	 */
	public CrossSection offset(double delta, JoinType joinType, double miterLimit, int circularSegments)
	{
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment quality = Manifold.circularQuality(arena, circularSegments);
			return new CrossSection(ManifoldC.csOffset(ptr(), delta, joinType.c(), miterLimit, quality));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	public double area()
	{
		try
		{
			return ManifoldC.csArea(ptr());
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
			return ManifoldC.csIsEmpty(ptr());
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}

	/** {minX, minY, maxX, maxY}; not finite for an empty region. */
	public double[] bounds()
	{
		MemorySegment rect = MemorySegment.NULL;
		try (Arena arena = Arena.ofConfined())
		{
			rect = ManifoldC.csBounds(ptr());
			MemorySegment min = ManifoldC.rectMin(arena, rect);
			MemorySegment max = ManifoldC.rectMax(arena, rect);
			return new double[]{
					min.get(ValueLayout.JAVA_DOUBLE, 0), min.get(ValueLayout.JAVA_DOUBLE, 8),
					max.get(ValueLayout.JAVA_DOUBLE, 0), max.get(ValueLayout.JAVA_DOUBLE, 8)};
		}
		finally
		{
			if (!rect.equals(MemorySegment.NULL))
			{
				ManifoldC.deleteRect(rect);
			}
			Reference.reachabilityFence(this);
		}
	}

	/** The region's contours. Close them after use. */
	public Polygons toPolygons()
	{
		try
		{
			return new Polygons(ManifoldC.csToPolygons(ptr()));
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}
}

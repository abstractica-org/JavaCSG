package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.ref.Reference;
import java.util.List;

/**
 * ManifoldPolygons: a set of closed contours (std::vector of SimplePolygon). Used
 * only as a short-lived argument: build it, pass it, close it.
 */
public final class Polygons extends NativeObject
{
	Polygons(MemorySegment ptr)
	{
		super(ptr, ManifoldC.DELETE_POLYGONS);
	}

	/**
	 * Copies contours into a new native polygon set.
	 *
	 * @param contours each contour as interleaved coordinates {x0, y0, x1, y1, ...}
	 */
	public static Polygons of(List<double[]> contours)
	{
		try (Arena arena = Arena.ofConfined())
		{
			MemorySegment simples = arena.allocate(ValueLayout.ADDRESS, Math.max(1, contours.size()));
			int made = 0;
			try
			{
				for (double[] xy : contours)
				{
					if (xy.length % 2 != 0)
					{
						throw new IllegalArgumentException("a contour needs an even number of coordinates");
					}
					MemorySegment points = arena.allocateFrom(ValueLayout.JAVA_DOUBLE, xy);
					simples.setAtIndex(ValueLayout.ADDRESS, made, ManifoldC.simplePolygon(points, xy.length / 2));
					made++;
				}
				return new Polygons(ManifoldC.polygons(simples, made));
			}
			finally
			{
				// manifold_polygons copied them.
				for (int i = 0; i < made; i++)
				{
					ManifoldC.deleteSimplePolygon(simples.getAtIndex(ValueLayout.ADDRESS, i));
				}
			}
		}
	}

	/** The number of contours. */
	public long size()
	{
		try
		{
			return ManifoldC.polygonsLength(ptr());
		}
		finally
		{
			Reference.reachabilityFence(this);
		}
	}
}

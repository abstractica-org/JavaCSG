package org.abstractica.javacsg.impl.baseimpl.manifold;

import org.abstractica.javacsg.Vector3D;

import java.util.ArrayList;
import java.util.List;

/**
 * Triangulates one (possibly concave, roughly planar) polyhedron face by ear
 * clipping in the plane the face projects onto best. The triangles keep the
 * face's winding, so a consistently wound polyhedron stays consistently wound.
 */
final class PolygonTriangulator
{
	private static final double EPS = 1e-12;

	private PolygonTriangulator()
	{
	}

	static void triangulate(List<Vector3D> vertices, List<Integer> face, List<int[]> out)
	{
		int n = face.size();
		if (n == 3)
		{
			out.add(new int[]{face.get(0), face.get(1), face.get(2)});
			return;
		}

		// Newell normal; project along its dominant axis.
		double nx = 0, ny = 0, nz = 0;
		for (int i = 0; i < n; i++)
		{
			Vector3D a = vertices.get(face.get(i));
			Vector3D b = vertices.get(face.get((i + 1) % n));
			nx += (a.y() - b.y()) * (a.z() + b.z());
			ny += (a.z() - b.z()) * (a.x() + b.x());
			nz += (a.x() - b.x()) * (a.y() + b.y());
		}
		double ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
		double[] xs = new double[n];
		double[] ys = new double[n];
		for (int i = 0; i < n; i++)
		{
			Vector3D v = vertices.get(face.get(i));
			if (az >= ax && az >= ay)
			{
				xs[i] = v.x();
				ys[i] = v.y();
			}
			else if (ax >= ay)
			{
				xs[i] = v.y();
				ys[i] = v.z();
			}
			else
			{
				xs[i] = v.z();
				ys[i] = v.x();
			}
		}

		// Orientation of the projected polygon; ears are convex in that orientation.
		double area2 = 0;
		for (int i = 0; i < n; i++)
		{
			int j = (i + 1) % n;
			area2 += xs[i] * ys[j] - xs[j] * ys[i];
		}
		double orientation = area2 >= 0 ? 1 : -1;

		List<Integer> remaining = new ArrayList<>(n);
		for (int i = 0; i < n; i++)
		{
			remaining.add(i);
		}
		List<int[]> result = new ArrayList<>(n - 2);
		int guard = 0;
		int i = 0;
		while (remaining.size() > 3)
		{
			int m = remaining.size();
			int prev = remaining.get((i + m - 1) % m);
			int cur = remaining.get(i % m);
			int next = remaining.get((i + 1) % m);
			if (isEar(xs, ys, orientation, remaining, prev, cur, next))
			{
				result.add(new int[]{face.get(prev), face.get(cur), face.get(next)});
				remaining.remove(i % m);
				guard = 0;
				if (i >= remaining.size())
				{
					i = 0;
				}
			}
			else
			{
				i = (i + 1) % m;
				if (++guard > m)
				{
					// Degenerate or self-intersecting outline: no ear found. Fall back to a fan.
					fan(face, out);
					return;
				}
			}
		}
		result.add(new int[]{face.get(remaining.get(0)), face.get(remaining.get(1)), face.get(remaining.get(2))});
		out.addAll(result);
	}

	private static void fan(List<Integer> face, List<int[]> out)
	{
		for (int k = 1; k < face.size() - 1; k++)
		{
			out.add(new int[]{face.get(0), face.get(k), face.get(k + 1)});
		}
	}

	private static boolean isEar(double[] xs, double[] ys, double orientation, List<Integer> remaining,
	                             int prev, int cur, int next)
	{
		double cross = cross(xs, ys, prev, cur, next) * orientation;
		if (cross <= EPS)
		{
			return false; // reflex or collinear
		}
		for (int k : remaining)
		{
			if (k == prev || k == cur || k == next)
			{
				continue;
			}
			if (xs[k] == xs[prev] && ys[k] == ys[prev] || xs[k] == xs[cur] && ys[k] == ys[cur]
					|| xs[k] == xs[next] && ys[k] == ys[next])
			{
				continue;
			}
			if (inside(xs, ys, orientation, prev, cur, next, k))
			{
				return false;
			}
		}
		return true;
	}

	private static boolean inside(double[] xs, double[] ys, double orientation, int a, int b, int c, int p)
	{
		return cross(xs, ys, a, b, p) * orientation >= 0
				&& cross(xs, ys, b, c, p) * orientation >= 0
				&& cross(xs, ys, c, a, p) * orientation >= 0;
	}

	private static double cross(double[] xs, double[] ys, int a, int b, int c)
	{
		return (xs[b] - xs[a]) * (ys[c] - ys[a]) - (ys[b] - ys[a]) * (xs[c] - xs[a]);
	}
}

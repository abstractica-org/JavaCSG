package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import org.abstractica.javacsg.Geometry3D;
import org.abstractica.javacsg.JavaCSG;
import org.abstractica.javacsg.JavaCSGFactory;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Every native object the binding creates is freed: explicitly by close(), or by the
 * cleaner once the geometry holding it is unreachable.
 */
class NativeMemoryTest
{
	private final JavaCSG csg = JavaCSGFactory.createManifold();

	private Geometry3D work(int i)
	{
		Geometry3D box = csg.box3D(20, 20, 20, true);
		Geometry3D sphere = csg.translate3D(i % 7, 0, 0).transform(csg.sphere3D(24, 32, true));
		Geometry3D cut = csg.difference3D(box, sphere);
		Geometry3D both = csg.union3D(cut, csg.translate3D(30, 0, 0).transform(sphere));
		Geometry3D hull = csg.hull3D(both, csg.box3D(1, 1, 1, false));
		Geometry3D colored = csg.color3D(csg.colorRGB(1, 0, 0), hull);
		colored.getMin(); // forces Manifold to evaluate the lazy booleans
		return colored;
	}

	private static boolean gcUntil(BooleanSupplier condition) throws InterruptedException
	{
		for (int i = 0; i < 200; i++)
		{
			if (condition.getAsBoolean())
			{
				return true;
			}
			System.gc();
			Thread.sleep(25);
		}
		return condition.getAsBoolean();
	}

	@Test
	void unreachableGeometryIsFreed() throws Exception
	{
		work(0);
		gcUntil(() -> false);
		long baseline = NativeObject.liveObjects();
		for (int i = 0; i < 500; i++)
		{
			work(i);
		}
		// Each iteration creates dozens of native objects; all of them must go.
		assertTrue(gcUntil(() -> NativeObject.liveObjects() <= baseline + 20),
				"native objects still alive: " + NativeObject.liveObjects() + ", baseline " + baseline);
	}

	/**
	 * Native memory, not just handles: after a warm-up the resident set must stop
	 * growing. (The allocator keeps freed memory for reuse, so the first rounds raise
	 * it to a plateau; a leak keeps raising it, by tens of MB per round here.)
	 */
	@Test
	void residentMemoryStaysFlat() throws Exception
	{
		Path status = Path.of("/proc/self/status");
		assumeTrue(Files.isReadable(status), "needs Linux /proc to read the resident set size");
		long[] rss = new long[6];
		for (int round = 0; round < rss.length; round++)
		{
			for (int i = 0; i < 200; i++)
			{
				work(i);
			}
			gcUntil(() -> NativeObject.liveObjects() <= 20);
			rss[round] = rssKb(status);
		}
		System.out.println("RSS kB per round: " + java.util.Arrays.toString(rss));
		long growth = rss[5] - rss[2];
		assertTrue(growth < 20_000, "resident set kept growing (kB per round): " + java.util.Arrays.toString(rss));
	}

	private static long rssKb(Path status) throws Exception
	{
		for (String line : Files.readAllLines(status))
		{
			if (line.startsWith("VmRSS:"))
			{
				return Long.parseLong(line.replaceAll("[^0-9]", ""));
			}
		}
		throw new IllegalStateException("no VmRSS in " + status);
	}

	@Test
	void closeFreesAtOnceAndOnlyOnce()
	{
		Manifold m;
		try (Polygons square = Polygons.of(List.of(new double[]{0, 0, 1, 0, 1, 1, 0, 1})))
		{
			m = Manifold.extrude(square, 1, 0, 0, 1, 1);
		}
		assertEquals(1.0, m.volume(), 1e-9);
		MeshGL mesh = m.getMesh();
		assertEquals(m.numTri(), mesh.numTri());
		float[] verts = mesh.vertProperties();
		mesh.close();
		mesh.close();
		assertEquals(m.numVert() * 3, verts.length, "copies outlive the mesh");
		assertThrows(IllegalStateException.class, mesh::numTri);
		m.close();
		assertThrows(IllegalStateException.class, m::volume);
	}
}

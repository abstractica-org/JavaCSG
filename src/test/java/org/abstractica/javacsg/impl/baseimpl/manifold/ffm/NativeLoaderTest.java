package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The bundled native library is found and loaded for this platform, and the loader's
 * extraction is safe when JVMs race or the cache directory is not writable.
 */
class NativeLoaderTest
{
	@TempDir
	Path dir;

	@Test
	void loadsTheBundledLibraryForThisPlatform()
	{
		assertArrayEquals(new int[]{4, 0, 0}, ManifoldLibrary.version());
		String platform = NativeLoader.platform();
		assertNotNull(platform, "this test platform has no JavaCSG name");
		assertTrue(NativeLoader.SUPPORTED_PLATFORMS.contains(platform), platform);
		Path from = NativeLoader.loadedFrom();
		assertNotNull(from);
		if (System.getProperty("javacsg.manifold.library") == null)
		{
			assertEquals(NativeLoader.libraryFileName(platform), from.getFileName().toString());
			assertTrue(from.getParent().getFileName().toString().startsWith(platform + "-"), from.toString());
		}
	}

	@Test
	void platformNames()
	{
		assertEquals("linux-x86_64", NativeLoader.platform("Linux", "amd64"));
		assertEquals("linux-aarch64", NativeLoader.platform("Linux", "aarch64"));
		assertEquals("macos-aarch64", NativeLoader.platform("Mac OS X", "aarch64"));
		assertEquals("macos-x86_64", NativeLoader.platform("Mac OS X", "x86_64"));
		assertEquals("windows-x86_64", NativeLoader.platform("Windows 11", "amd64"));
		assertNull(NativeLoader.platform("Windows 11", "aarch64".replace("aarch64", "arm")));
		assertNull(NativeLoader.platform("SunOS", "sparcv9"));
		assertNull(NativeLoader.platform("Linux", "riscv64"));
		assertEquals("/natives/windows-x86_64/manifoldc.dll", NativeLoader.resourcePath("windows-x86_64"));
		assertEquals("/natives/macos-aarch64/libmanifoldc.dylib", NativeLoader.resourcePath("macos-aarch64"));
		assertEquals("/natives/linux-aarch64/libmanifoldc.so", NativeLoader.resourcePath("linux-aarch64"));
	}

	@Test
	void missingLibraryErrorNamesThePlatform()
	{
		UnsatisfiedLinkError e = NativeLoader.noLibraryError("linux-riscv64", "os.name=Linux, os.arch=riscv64");
		assertTrue(e.getMessage().contains("linux-riscv64"), e.getMessage());
		assertTrue(e.getMessage().contains("os.arch=riscv64"), e.getMessage());
		assertTrue(e.getMessage().contains("javacsg.manifold.library"), e.getMessage());
	}

	@Test
	void extractionIsIdempotentAndRepairsABrokenCopy() throws Exception
	{
		byte[] lib = "pretend this is a shared library".getBytes();
		String hash = NativeLoader.sha256(lib);
		Path file = dir.resolve("x").resolve("libmanifoldc.so");
		NativeLoader.extract(lib, hash, file);
		assertArrayEquals(lib, Files.readAllBytes(file));
		NativeLoader.extract(lib, hash, file);
		assertArrayEquals(lib, Files.readAllBytes(file));

		Files.write(file, "truncated".getBytes());
		NativeLoader.extract(lib, hash, file);
		assertArrayEquals(lib, Files.readAllBytes(file));
		try (var files = Files.list(file.getParent()))
		{
			assertEquals(List.of(file), files.toList(), "no temporary files left behind");
		}
	}

	@Test
	void concurrentExtractionsAllSeeACompleteFile() throws Exception
	{
		byte[] lib = new byte[3 << 20];
		new java.util.Random(42).nextBytes(lib);
		String hash = NativeLoader.sha256(lib);
		Path file = dir.resolve("race").resolve("libmanifoldc.so");
		ExecutorService pool = Executors.newFixedThreadPool(8);
		try
		{
			List<Callable<Boolean>> jobs = new ArrayList<>();
			for (int i = 0; i < 16; i++)
			{
				jobs.add(() ->
				{
					NativeLoader.extract(lib, hash, file);
					return NativeLoader.sha256(Files.readAllBytes(file)).equals(hash);
				});
			}
			for (Future<Boolean> f : pool.invokeAll(jobs))
			{
				assertTrue(f.get());
			}
		}
		finally
		{
			pool.shutdownNow();
		}
	}

	@Test
	void readOnlyCacheDirectoryFailsCleanly() throws Exception
	{
		Path ro = Files.createDirectory(dir.resolve("ro"));
		assumeTrue(ro.toFile().setWritable(false, false), "cannot make a read-only directory here");
		try
		{
			assumeTrue(!Files.isWritable(ro), "running as a user who can write anywhere");
			byte[] lib = "lib".getBytes();
			assertThrows(java.io.IOException.class,
					() -> NativeLoader.extract(lib, NativeLoader.sha256(lib), ro.resolve("sub").resolve("libmanifoldc.so")));
		}
		finally
		{
			ro.toFile().setWritable(true, false);
		}
	}
}

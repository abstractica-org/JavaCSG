package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import java.io.IOException;
import java.io.InputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.SymbolLookup;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Finds and loads the Manifold native library that ships inside the JavaCSG jar.
 * <p>
 * The jar holds one library per platform under {@code /natives/<os>-<arch>/}
 * ({@code linux-x86_64/libmanifoldc.so}, {@code macos-aarch64/libmanifoldc.dylib},
 * {@code windows-x86_64/manifoldc.dll}, ...). A library cannot be loaded from inside a
 * jar, so it is copied to a cache directory first. The copy's directory is named
 * after the SHA-256 of the library, so JVMs (and JavaCSG versions) that ship the same
 * library share one copy, and a different library never overwrites it. The copy is
 * written to a temporary file and renamed into place atomically, so a JVM that starts
 * while another is extracting sees either no file or a complete one; an existing copy
 * is used only if its hash matches.
 * <p>
 * Cache directories tried, in order, until one works (a read-only or {@code noexec}
 * temp directory just moves on to the next):
 * <ol>
 * <li>the system property {@code javacsg.native.dir}, if set;</li>
 * <li>{@code <java.io.tmpdir>/javacsg-natives-<user.name>};</li>
 * <li>{@code <user.home>/.cache/javacsg/natives}.</li>
 * </ol>
 * The system property {@code javacsg.manifold.library} names a library file to load
 * instead of the bundled one (for development or an unsupported platform).
 */
public final class NativeLoader
{
	/** Platforms the jar carries a library for (as built by native/build.sh and CI). */
	public static final List<String> SUPPORTED_PLATFORMS = List.of(
			"linux-x86_64", "linux-aarch64", "macos-x86_64", "macos-aarch64", "windows-x86_64");

	private static volatile Path loadedFrom;

	private NativeLoader()
	{
	}

	/**
	 * The platform key of this JVM, e.g. {@code linux-x86_64}, or {@code null} for an
	 * OS or architecture JavaCSG has no name for.
	 */
	public static String platform()
	{
		return platform(System.getProperty("os.name", ""), System.getProperty("os.arch", ""));
	}

	static String platform(String osName, String osArch)
	{
		String os = osName.toLowerCase(Locale.ROOT);
		String osKey;
		if (os.startsWith("windows"))
		{
			osKey = "windows";
		}
		else if (os.startsWith("mac") || os.startsWith("darwin"))
		{
			osKey = "macos";
		}
		else if (os.startsWith("linux"))
		{
			osKey = "linux";
		}
		else
		{
			return null;
		}
		String arch = osArch.toLowerCase(Locale.ROOT);
		String archKey = switch (arch)
		{
			case "amd64", "x86_64", "x64" -> "x86_64";
			case "aarch64", "arm64" -> "aarch64";
			default -> null;
		};
		return archKey == null ? null : osKey + "-" + archKey;
	}

	/** The library's file name on a platform: libmanifoldc.so, libmanifoldc.dylib or manifoldc.dll. */
	static String libraryFileName(String platform)
	{
		if (platform.startsWith("windows"))
		{
			return "manifoldc.dll";
		}
		if (platform.startsWith("macos"))
		{
			return "libmanifoldc.dylib";
		}
		return "libmanifoldc.so";
	}

	/** The resource path of the bundled library for a platform. */
	static String resourcePath(String platform)
	{
		return "/natives/" + platform + "/" + libraryFileName(platform);
	}

	/** The file the library was loaded from, or {@code null} before it is loaded. */
	public static Path loadedFrom()
	{
		return loadedFrom;
	}

	/**
	 * Extracts (if needed) and loads the library. The library stays loaded for the
	 * life of the JVM. Called once, by {@link ManifoldC}'s static initializer.
	 *
	 * @throws UnsatisfiedLinkError if there is no library for this platform or it cannot be loaded
	 */
	static SymbolLookup load()
	{
		String override = System.getProperty("javacsg.manifold.library");
		if (override != null && !override.isBlank())
		{
			Path p = Path.of(override).toAbsolutePath();
			SymbolLookup lookup = open(p);
			loadedFrom = p;
			return lookup;
		}

		String platform = platform();
		String osDesc = "os.name=" + System.getProperty("os.name") + ", os.arch=" + System.getProperty("os.arch");
		if (platform == null)
		{
			throw new UnsatisfiedLinkError("JavaCSG's Manifold backend does not support this platform (" +
					osDesc + "). Bundled native libraries: " + SUPPORTED_PLATFORMS +
					". Build one with native/build.sh and point -Djavacsg.manifold.library=<file> at it.");
		}
		String resource = resourcePath(platform);
		byte[] bytes;
		try (InputStream in = NativeLoader.class.getResourceAsStream(resource))
		{
			if (in == null)
			{
				throw noLibraryError(platform, osDesc);
			}
			bytes = in.readAllBytes();
		}
		catch (IOException e)
		{
			throw linkError("could not read " + resource, e);
		}
		String hash = sha256(bytes);
		String fileName = libraryFileName(platform);

		List<String> failures = new ArrayList<>();
		for (Path base : cacheCandidates())
		{
			Path file = base.resolve(platform + "-" + hash.substring(0, 16)).resolve(fileName);
			try
			{
				extract(bytes, hash, file);
				SymbolLookup lookup = open(file);
				loadedFrom = file;
				return lookup;
			}
			catch (IOException | RuntimeException | UnsatisfiedLinkError e)
			{
				failures.add(file + ": " + e);
			}
		}
		throw new UnsatisfiedLinkError("JavaCSG could not extract and load its Manifold native library for " +
				platform + ". Tried:\n  " + String.join("\n  ", failures) +
				"\nSet -Djavacsg.native.dir=<writable directory> to choose where it is extracted.");
	}

	static UnsatisfiedLinkError noLibraryError(String platform, String osDesc)
	{
		return new UnsatisfiedLinkError("JavaCSG's Manifold backend has no native library for " + platform +
				" (" + osDesc + "): " + resourcePath(platform) + " is not on the class path. Bundled platforms: " +
				SUPPORTED_PLATFORMS + ". Build one with native/build.sh and point " +
				"-Djavacsg.manifold.library=<file> at it.");
	}

	private static List<Path> cacheCandidates()
	{
		List<Path> list = new ArrayList<>();
		String configured = System.getProperty("javacsg.native.dir");
		if (configured != null && !configured.isBlank())
		{
			list.add(Path.of(configured));
		}
		String tmp = System.getProperty("java.io.tmpdir");
		if (tmp != null && !tmp.isBlank())
		{
			// Per user: a directory another user created in a shared /tmp is not writable for us.
			String user = System.getProperty("user.name", "user").replaceAll("[^A-Za-z0-9._-]", "_");
			list.add(Path.of(tmp, "javacsg-natives-" + user));
		}
		String home = System.getProperty("user.home");
		if (home != null && !home.isBlank())
		{
			list.add(Path.of(home, ".cache", "javacsg", "natives"));
		}
		return list;
	}

	/** Makes {@code file} a complete copy of {@code bytes}, safely against concurrent JVMs. */
	public static void extract(byte[] bytes, String hash, Path file) throws IOException
	{
		if (matches(file, bytes.length, hash))
		{
			return;
		}
		Path dir = file.getParent();
		Files.createDirectories(dir);
		Path tmp = Files.createTempFile(dir, file.getFileName().toString(), ".tmp");
		try
		{
			Files.write(tmp, bytes);
			try
			{
				Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			}
			catch (FileAlreadyExistsException | AccessDeniedException e)
			{
				// Windows: another JVM has the library loaded, so it cannot be replaced.
				// Fine if it is the right library.
				if (!matches(file, bytes.length, hash))
				{
					throw e;
				}
			}
		}
		finally
		{
			Files.deleteIfExists(tmp);
		}
		if (!matches(file, bytes.length, hash))
		{
			throw new IOException("extracted library does not match the bundled one: " + file);
		}
	}

	private static boolean matches(Path file, long size, String hash)
	{
		try
		{
			return Files.isRegularFile(file) && Files.size(file) == size && sha256(Files.readAllBytes(file)).equals(hash);
		}
		catch (IOException e)
		{
			return false;
		}
	}

	private static SymbolLookup open(Path file)
	{
		// libraryLookup throws IllegalArgumentException when the OS loader refuses the file.
		try
		{
			return SymbolLookup.libraryLookup(file, Arena.global());
		}
		catch (IllegalArgumentException e)
		{
			throw linkError("could not load " + file, e);
		}
	}

	public static String sha256(byte[] bytes)
	{
		try
		{
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException(e);
		}
	}

	private static UnsatisfiedLinkError linkError(String message, Throwable cause)
	{
		UnsatisfiedLinkError e = new UnsatisfiedLinkError("JavaCSG Manifold backend: " + message + " (" + cause + ")");
		e.initCause(cause);
		return e;
	}
}

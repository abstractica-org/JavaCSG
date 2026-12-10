package org.abstractica.javacsg;

import org.abstractica.javacsg.impl.baseimpl.JavaCSGBase;
import org.abstractica.javacsg.impl.JavaCSGImpl;
import org.abstractica.javacsg.impl.baseimpl.javaopenscad.JavaCSGBaseOpenSCADImpl;
import org.abstractica.javacsg.impl.baseimpl.manifold.JavaCSGBaseManifoldImpl;

/**
 * A factory class for creating {@link JavaCSG} instances.
 * <p>
 * JavaCSG has two backends, the engines that compute the geometry:
 * <ul>
 *   <li><b>Manifold</b> (the default, {@link #createDefault()} or {@link #createManifold()}):
 *   needs nothing installed. The Manifold library for Windows (x64), macOS (Apple silicon
 *   and Intel) and Linux (x64 and arm64) is bundled in the JavaCSG jar.</li>
 *   <li><b>OpenSCAD</b> ({@link #createOpenSCAD()} or {@link #createCached(String)}):
 *   needs the OpenSCAD executable on the system path. Use it for text in OpenSCAD's
 *   fonts, for {@code view()} as a live OpenSCAD preview, or to compare the two
 *   backends.</li>
 * </ul>
 */
public class JavaCSGFactory
{
	private JavaCSGFactory()
	{
	}

	/**
	 * Creates a {@link JavaCSG} instance with the default backend, which is Manifold.
	 * <p>
	 * Same as {@link #createManifold()}: nothing needs to be installed. Run the program
	 * with {@code --enable-native-access=ALL-UNNAMED} (or, for an executable jar,
	 * {@code Enable-Native-Access: ALL-UNNAMED} in its manifest); without it Java prints a
	 * warning when the native library loads (Java 22–25 warn and continue).
	 * <p>
	 * Before 2026-12 this method returned the OpenSCAD backend; that backend is now
	 * {@link #createOpenSCAD()}.
	 *
	 * @return a newly created {@link JavaCSG} instance using the Manifold backend
	 */
	public static JavaCSG createDefault()
	{
		return createManifold();
	}

	/**
	 * Creates a {@link JavaCSG} instance backed by the Manifold CSG engine.
	 * <p>
	 * Manifold is called in-process through Java's foreign function API; its native
	 * library ships inside the JavaCSG jar for the five supported platforms (Windows x64,
	 * macOS Apple silicon and Intel, Linux x64 and arm64), so no installation is needed.
	 * Run with {@code --enable-native-access=ALL-UNNAMED} to avoid the JVM's native-access
	 * warning. This is the backend {@link #createDefault()} returns.
	 *
	 * @return a newly created {@link JavaCSG} instance using the Manifold backend
	 */
	public static JavaCSG createManifold()
	{
		JavaCSGBase base = new JavaCSGBaseManifoldImpl();
		return new JavaCSGImpl(base);
	}

	/**
	 * Creates a {@link JavaCSG} instance backed by OpenSCAD, without a cache.
	 * <p>
	 * Requires the OpenSCAD executable (a development snapshot with the manifold engine)
	 * to be installed and on the system path. Every render runs OpenSCAD as a separate
	 * process. {@code view(g)} writes {@code OpenSCAD/view<n>.scad} for a live preview in
	 * OpenSCAD, and text uses OpenSCAD's fonts. This is what {@link #createDefault()}
	 * returned before 2026-12.
	 *
	 * @return a newly created {@link JavaCSG} instance using the OpenSCAD backend
	 */
	public static JavaCSG createOpenSCAD()
	{
		JavaCSGBase base = new JavaCSGBaseOpenSCADImpl(false);
		return new JavaCSGImpl(base);
	}

	/**
	 * Creates a {@link JavaCSG} instance backed by OpenSCAD, with a cache on disk.
	 * <p>
	 * Like {@link #createOpenSCAD()} (OpenSCAD must be on the system path), but geometry
	 * passed through {@link JavaCSG#cache(Geometry3D)} is rendered by OpenSCAD once and
	 * stored in {@code cacheDirectory}, so later runs reuse it instead of rendering again.
	 *
	 * @param cacheDirectory the directory where cached geometries are stored
	 * @return a newly created {@link JavaCSG} instance using the OpenSCAD backend with caching
	 */
	public static JavaCSG createCached(String cacheDirectory)
	{
		JavaCSGBase base = new JavaCSGBaseOpenSCADImpl(cacheDirectory);
		return new JavaCSGImpl(base);
	}
}

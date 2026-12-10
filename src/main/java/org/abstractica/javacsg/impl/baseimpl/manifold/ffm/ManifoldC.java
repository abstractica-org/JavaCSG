package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SegmentAllocator;
import java.lang.foreign.StructLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_DOUBLE;
import static java.lang.foreign.ValueLayout.JAVA_FLOAT;
import static java.lang.foreign.ValueLayout.JAVA_INT;
import static java.lang.foreign.ValueLayout.JAVA_LONG;

/**
 * Raw downcalls into Manifold's C API (bindings/c/include/manifold/manifoldc.h,
 * Manifold v4.0.0): only the functions JavaCSG uses. Pointers are plain
 * {@link MemorySegment}s here; ownership is handled one level up, by the
 * {@link NativeObject} subclasses, which are the only callers.
 * <p>
 * The C API's rule: a function returning {@code T*} hands the caller a new object
 * that must be freed with the matching {@code manifold_delete_*}; a function
 * returning {@code const T*} lends a buffer owned by its argument.
 * <p>
 * C types: {@code size_t} is {@link java.lang.foreign.ValueLayout#JAVA_LONG} (all
 * supported platforms are 64-bit), enums and {@code int} are {@code JAVA_INT}.
 */
final class ManifoldC
{
	private static final Linker LINKER = Linker.nativeLinker();
	private static final SymbolLookup LIB = NativeLoader.load();

	/** ManifoldVec2 {double x, y}. */
	static final StructLayout VEC2 = MemoryLayout.structLayout(JAVA_DOUBLE.withName("x"), JAVA_DOUBLE.withName("y"));
	/** ManifoldVec3 {double x, y, z}. */
	static final StructLayout VEC3 = MemoryLayout.structLayout(
			JAVA_DOUBLE.withName("x"), JAVA_DOUBLE.withName("y"), JAVA_DOUBLE.withName("z"));
	/** ManifoldCircularQuality {int segments; double min_angle; double min_edge_length}. */
	static final StructLayout CIRCULAR_QUALITY = MemoryLayout.structLayout(
			JAVA_INT.withName("segments"), MemoryLayout.paddingLayout(4),
			JAVA_DOUBLE.withName("min_angle"), JAVA_DOUBLE.withName("min_edge_length"));

	// ManifoldOpType
	static final int OP_ADD = 0;
	static final int OP_SUBTRACT = 1;
	static final int OP_INTERSECT = 2;

	private ManifoldC()
	{
	}

	private static MethodHandle fn(String name, MemoryLayout result, MemoryLayout... args)
	{
		MemorySegment symbol = LIB.find(name).orElseThrow(() -> new UnsatisfiedLinkError(
				"Manifold native library has no function " + name + " (loaded from " + NativeLoader.loadedFrom() + ")"));
		FunctionDescriptor fd = result == null ? FunctionDescriptor.ofVoid(args) : FunctionDescriptor.of(result, args);
		return LINKER.downcallHandle(symbol, fd);
	}

	private static RuntimeException rethrow(Throwable t)
	{
		if (t instanceof RuntimeException r)
		{
			return r;
		}
		if (t instanceof Error e)
		{
			throw e;
		}
		return new IllegalStateException(t);
	}

	private static final MemoryLayout A = ADDRESS;
	private static final MemoryLayout I = JAVA_INT;
	private static final MemoryLayout J = JAVA_LONG;
	private static final MemoryLayout D = JAVA_DOUBLE;
	private static final MemoryLayout F = JAVA_FLOAT;

	/////////////////////////////////////////////////////////////////////////////////////////////
	// Library
	/////////////////////////////////////////////////////////////////////////////////////////////

	private static final MethodHandle VERSION = fn("manifold_version", null, A);

	/** {@code void manifold_version(int version[3])} */
	static void version(MemorySegment out3)
	{
		try { VERSION.invokeExact(out3); } catch (Throwable t) { throw rethrow(t); }
	}

	/////////////////////////////////////////////////////////////////////////////////////////////
	// Polygons
	/////////////////////////////////////////////////////////////////////////////////////////////

	private static final MethodHandle SIMPLE_POLYGON = fn("manifold_simple_polygon", A, A, J);
	private static final MethodHandle POLYGONS = fn("manifold_polygons", A, A, J);
	private static final MethodHandle POLYGONS_LENGTH = fn("manifold_polygons_length", J, A);
	private static final MethodHandle DELETE_SIMPLE_POLYGON = fn("manifold_delete_simple_polygon", null, A);
	static final MethodHandle DELETE_POLYGONS = fn("manifold_delete_polygons", null, A);

	/** {@code ManifoldSimplePolygon* manifold_simple_polygon(const ManifoldVec2* ps, size_t length)} (copies ps) */
	static MemorySegment simplePolygon(MemorySegment points, long length)
	{
		try { return (MemorySegment) SIMPLE_POLYGON.invokeExact(points, length); } catch (Throwable t) { throw rethrow(t); }
	}

	/** {@code ManifoldPolygons* manifold_polygons(const ManifoldSimplePolygon* const* ps, size_t length)} (copies) */
	static MemorySegment polygons(MemorySegment simplePolygons, long length)
	{
		try { return (MemorySegment) POLYGONS.invokeExact(simplePolygons, length); } catch (Throwable t) { throw rethrow(t); }
	}

	static long polygonsLength(MemorySegment ps)
	{
		try { return (long) POLYGONS_LENGTH.invokeExact(ps); } catch (Throwable t) { throw rethrow(t); }
	}

	static void deleteSimplePolygon(MemorySegment p)
	{
		try { DELETE_SIMPLE_POLYGON.invokeExact(p); } catch (Throwable t) { throw rethrow(t); }
	}

	/////////////////////////////////////////////////////////////////////////////////////////////
	// MeshGL
	/////////////////////////////////////////////////////////////////////////////////////////////

	private static final MethodHandle MESHGL = fn("manifold_meshgl", A, A, J, J, A, J);
	private static final MethodHandle MESHGL_MERGE = fn("manifold_meshgl_merge", A, A, F);
	private static final MethodHandle GET_MESHGL = fn("manifold_get_meshgl", A, A);
	private static final MethodHandle MESHGL_NUM_PROP = fn("manifold_meshgl_num_prop", J, A);
	private static final MethodHandle MESHGL_NUM_VERT = fn("manifold_meshgl_num_vert", J, A);
	private static final MethodHandle MESHGL_NUM_TRI = fn("manifold_meshgl_num_tri", J, A);
	private static final MethodHandle MESHGL_VERT_PROPERTIES_LENGTH = fn("manifold_meshgl_vert_properties_length", J, A);
	private static final MethodHandle MESHGL_VERT_PROPERTIES = fn("manifold_meshgl_vert_properties", A, A);
	private static final MethodHandle MESHGL_TRI_LENGTH = fn("manifold_meshgl_tri_length", J, A);
	private static final MethodHandle MESHGL_TRI_VERTS = fn("manifold_meshgl_tri_verts", A, A);
	private static final MethodHandle MESHGL_RUN_INDEX_LENGTH = fn("manifold_meshgl_run_index_length", J, A);
	private static final MethodHandle MESHGL_RUN_INDEX = fn("manifold_meshgl_run_index", A, A);
	private static final MethodHandle MESHGL_RUN_ORIGINAL_ID_LENGTH = fn("manifold_meshgl_run_original_id_length", J, A);
	private static final MethodHandle MESHGL_RUN_ORIGINAL_ID = fn("manifold_meshgl_run_original_id", A, A);
	static final MethodHandle DELETE_MESHGL = fn("manifold_delete_meshgl", null, A);

	/** {@code ManifoldMeshGL* manifold_meshgl(const float* vert_props, size_t n_verts, size_t n_props, const uint32_t* tri_verts, size_t n_tris)} (copies) */
	static MemorySegment meshgl(MemorySegment vertProps, long nVerts, long nProps, MemorySegment triVerts, long nTris)
	{
		try { return (MemorySegment) MESHGL.invokeExact(vertProps, nVerts, nProps, triVerts, nTris); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment meshglMerge(MemorySegment m, float tolerance)
	{
		try { return (MemorySegment) MESHGL_MERGE.invokeExact(m, tolerance); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment getMeshgl(MemorySegment manifold)
	{
		try { return (MemorySegment) GET_MESHGL.invokeExact(manifold); } catch (Throwable t) { throw rethrow(t); }
	}

	static long meshglNumProp(MemorySegment m)
	{
		try { return (long) MESHGL_NUM_PROP.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static long meshglNumVert(MemorySegment m)
	{
		try { return (long) MESHGL_NUM_VERT.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static long meshglNumTri(MemorySegment m)
	{
		try { return (long) MESHGL_NUM_TRI.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static long meshglVertPropertiesLength(MemorySegment m)
	{
		try { return (long) MESHGL_VERT_PROPERTIES_LENGTH.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	/** Borrowed from m: valid while m lives. */
	static MemorySegment meshglVertProperties(MemorySegment m)
	{
		try { return (MemorySegment) MESHGL_VERT_PROPERTIES.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static long meshglTriLength(MemorySegment m)
	{
		try { return (long) MESHGL_TRI_LENGTH.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	/** Borrowed from m: valid while m lives. */
	static MemorySegment meshglTriVerts(MemorySegment m)
	{
		try { return (MemorySegment) MESHGL_TRI_VERTS.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static long meshglRunIndexLength(MemorySegment m)
	{
		try { return (long) MESHGL_RUN_INDEX_LENGTH.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	/** Borrowed from m: valid while m lives. */
	static MemorySegment meshglRunIndex(MemorySegment m)
	{
		try { return (MemorySegment) MESHGL_RUN_INDEX.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static long meshglRunOriginalIdLength(MemorySegment m)
	{
		try { return (long) MESHGL_RUN_ORIGINAL_ID_LENGTH.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	/** Borrowed from m: valid while m lives. */
	static MemorySegment meshglRunOriginalId(MemorySegment m)
	{
		try { return (MemorySegment) MESHGL_RUN_ORIGINAL_ID.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	/////////////////////////////////////////////////////////////////////////////////////////////
	// Manifold
	/////////////////////////////////////////////////////////////////////////////////////////////

	private static final MethodHandle EMPTY = fn("manifold_empty", A);
	private static final MethodHandle OF_MESHGL = fn("manifold_of_meshgl", A, A);
	private static final MethodHandle STATUS = fn("manifold_status", I, A);
	private static final MethodHandle IS_EMPTY = fn("manifold_is_empty", I, A);
	private static final MethodHandle BOOLEAN = fn("manifold_boolean", A, A, A, I);
	private static final MethodHandle BATCH_BOOLEAN = fn("manifold_batch_boolean", A, A, I);
	private static final MethodHandle BATCH_HULL = fn("manifold_batch_hull", A, A);
	private static final MethodHandle TRANSLATE = fn("manifold_translate", A, A, D, D, D);
	private static final MethodHandle ROTATE = fn("manifold_rotate", A, A, D, D, D);
	private static final MethodHandle SCALE = fn("manifold_scale", A, A, D, D, D);
	private static final MethodHandle MIRROR = fn("manifold_mirror", A, A, D, D, D);
	private static final MethodHandle EXTRUDE = fn("manifold_extrude", A, A, D, I, D, D, D);
	private static final MethodHandle REVOLVE = fn("manifold_revolve", A, A, A, D);
	private static final MethodHandle SLICE = fn("manifold_slice", A, A, D);
	private static final MethodHandle PROJECT = fn("manifold_project", A, A);
	private static final MethodHandle REMOVE_DEGENERATES = fn("manifold_remove_degenerates", A, A);
	private static final MethodHandle AS_ORIGINAL = fn("manifold_as_original", A, A, I);
	private static final MethodHandle ORIGINAL_ID = fn("manifold_original_id", I, A);
	private static final MethodHandle VOLUME = fn("manifold_volume", D, A);
	private static final MethodHandle SURFACE_AREA = fn("manifold_surface_area", D, A);
	private static final MethodHandle NUM_VERT = fn("manifold_num_vert", J, A);
	private static final MethodHandle NUM_TRI = fn("manifold_num_tri", J, A);
	private static final MethodHandle BOUNDING_BOX = fn("manifold_bounding_box", A, A);
	private static final MethodHandle BOX_MIN = fn("manifold_box_min", VEC3, A);
	private static final MethodHandle BOX_MAX = fn("manifold_box_max", VEC3, A);
	private static final MethodHandle DELETE_BOX = fn("manifold_delete_box", null, A);
	private static final MethodHandle MANIFOLD_EMPTY_VEC = fn("manifold_manifold_empty_vec", A);
	private static final MethodHandle MANIFOLD_VEC_PUSH_BACK = fn("manifold_manifold_vec_push_back", null, A, A);
	private static final MethodHandle DELETE_MANIFOLD_VEC = fn("manifold_delete_manifold_vec", null, A);
	static final MethodHandle DELETE_MANIFOLD = fn("manifold_delete_manifold", null, A);

	static MemorySegment empty()
	{
		try { return (MemorySegment) EMPTY.invokeExact(); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment ofMeshgl(MemorySegment mesh)
	{
		try { return (MemorySegment) OF_MESHGL.invokeExact(mesh); } catch (Throwable t) { throw rethrow(t); }
	}

	static int status(MemorySegment m)
	{
		try { return (int) STATUS.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static boolean isEmpty(MemorySegment m)
	{
		try { return (int) IS_EMPTY.invokeExact(m) != 0; } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment booleanOp(MemorySegment a, MemorySegment b, int op)
	{
		try { return (MemorySegment) BOOLEAN.invokeExact(a, b, op); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment batchBoolean(MemorySegment vec, int op)
	{
		try { return (MemorySegment) BATCH_BOOLEAN.invokeExact(vec, op); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment batchHull(MemorySegment vec)
	{
		try { return (MemorySegment) BATCH_HULL.invokeExact(vec); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment translate(MemorySegment m, double x, double y, double z)
	{
		try { return (MemorySegment) TRANSLATE.invokeExact(m, x, y, z); } catch (Throwable t) { throw rethrow(t); }
	}

	/** Degrees about x, then y, then z. */
	static MemorySegment rotate(MemorySegment m, double x, double y, double z)
	{
		try { return (MemorySegment) ROTATE.invokeExact(m, x, y, z); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment scale(MemorySegment m, double x, double y, double z)
	{
		try { return (MemorySegment) SCALE.invokeExact(m, x, y, z); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment mirror(MemorySegment m, double nx, double ny, double nz)
	{
		try { return (MemorySegment) MIRROR.invokeExact(m, nx, ny, nz); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment extrude(MemorySegment polygons, double height, int slices, double twistDegrees, double scaleX, double scaleY)
	{
		try { return (MemorySegment) EXTRUDE.invokeExact(polygons, height, slices, twistDegrees, scaleX, scaleY); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment revolve(MemorySegment polygons, MemorySegment quality, double revolveDegrees)
	{
		try { return (MemorySegment) REVOLVE.invokeExact(polygons, quality, revolveDegrees); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment slice(MemorySegment m, double height)
	{
		try { return (MemorySegment) SLICE.invokeExact(m, height); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment project(MemorySegment m)
	{
		try { return (MemorySegment) PROJECT.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment removeDegenerates(MemorySegment m)
	{
		try { return (MemorySegment) REMOVE_DEGENERATES.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment asOriginal(MemorySegment m, int id)
	{
		try { return (MemorySegment) AS_ORIGINAL.invokeExact(m, id); } catch (Throwable t) { throw rethrow(t); }
	}

	static int originalId(MemorySegment m)
	{
		try { return (int) ORIGINAL_ID.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static double volume(MemorySegment m)
	{
		try { return (double) VOLUME.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static double surfaceArea(MemorySegment m)
	{
		try { return (double) SURFACE_AREA.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static long numVert(MemorySegment m)
	{
		try { return (long) NUM_VERT.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static long numTri(MemorySegment m)
	{
		try { return (long) NUM_TRI.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment boundingBox(MemorySegment m)
	{
		try { return (MemorySegment) BOUNDING_BOX.invokeExact(m); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment boxMin(SegmentAllocator out, MemorySegment box)
	{
		try { return (MemorySegment) BOX_MIN.invokeExact(out, box); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment boxMax(SegmentAllocator out, MemorySegment box)
	{
		try { return (MemorySegment) BOX_MAX.invokeExact(out, box); } catch (Throwable t) { throw rethrow(t); }
	}

	static void deleteBox(MemorySegment box)
	{
		try { DELETE_BOX.invokeExact(box); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment manifoldEmptyVec()
	{
		try { return (MemorySegment) MANIFOLD_EMPTY_VEC.invokeExact(); } catch (Throwable t) { throw rethrow(t); }
	}

	/** Copies the Manifold (a cheap shared reference) into the vector. */
	static void manifoldVecPushBack(MemorySegment vec, MemorySegment m)
	{
		try { MANIFOLD_VEC_PUSH_BACK.invokeExact(vec, m); } catch (Throwable t) { throw rethrow(t); }
	}

	static void deleteManifoldVec(MemorySegment vec)
	{
		try { DELETE_MANIFOLD_VEC.invokeExact(vec); } catch (Throwable t) { throw rethrow(t); }
	}

	/////////////////////////////////////////////////////////////////////////////////////////////
	// CrossSection
	/////////////////////////////////////////////////////////////////////////////////////////////

	private static final MethodHandle CS_EMPTY = fn("manifold_cross_section_empty", A);
	private static final MethodHandle CS_EVEN_ODD_POLYGONS = fn("manifold_cross_section_even_odd_polygons", A, A);
	private static final MethodHandle CS_BOOLEAN = fn("manifold_cross_section_boolean", A, A, A, I);
	private static final MethodHandle CS_BATCH_BOOLEAN = fn("manifold_cross_section_batch_boolean", A, A, I);
	private static final MethodHandle CS_BATCH_HULL = fn("manifold_cross_section_batch_hull", A, A);
	private static final MethodHandle CS_TRANSLATE = fn("manifold_cross_section_translate", A, A, D, D);
	private static final MethodHandle CS_ROTATE = fn("manifold_cross_section_rotate", A, A, D);
	private static final MethodHandle CS_SCALE = fn("manifold_cross_section_scale", A, A, D, D);
	private static final MethodHandle CS_MIRROR = fn("manifold_cross_section_mirror", A, A, D, D);
	private static final MethodHandle CS_SIMPLIFY = fn("manifold_cross_section_simplify", A, A, D);
	private static final MethodHandle CS_OFFSET = fn("manifold_cross_section_offset", A, A, D, I, D, A);
	private static final MethodHandle CS_AREA = fn("manifold_cross_section_area", D, A);
	private static final MethodHandle CS_IS_EMPTY = fn("manifold_cross_section_is_empty", I, A);
	private static final MethodHandle CS_BOUNDS = fn("manifold_cross_section_bounds", A, A);
	private static final MethodHandle CS_TO_POLYGONS = fn("manifold_cross_section_to_polygons", A, A);
	private static final MethodHandle RECT_MIN = fn("manifold_rect_min", VEC2, A);
	private static final MethodHandle RECT_MAX = fn("manifold_rect_max", VEC2, A);
	private static final MethodHandle DELETE_RECT = fn("manifold_delete_rect", null, A);
	private static final MethodHandle CS_EMPTY_VEC = fn("manifold_cross_section_empty_vec", A);
	private static final MethodHandle CS_VEC_PUSH_BACK = fn("manifold_cross_section_vec_push_back", null, A, A);
	private static final MethodHandle DELETE_CS_VEC = fn("manifold_delete_cross_section_vec", null, A);
	static final MethodHandle DELETE_CROSS_SECTION = fn("manifold_delete_cross_section", null, A);

	static MemorySegment csEmpty()
	{
		try { return (MemorySegment) CS_EMPTY.invokeExact(); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csEvenOddPolygons(MemorySegment polygons)
	{
		try { return (MemorySegment) CS_EVEN_ODD_POLYGONS.invokeExact(polygons); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csBoolean(MemorySegment a, MemorySegment b, int op)
	{
		try { return (MemorySegment) CS_BOOLEAN.invokeExact(a, b, op); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csBatchBoolean(MemorySegment vec, int op)
	{
		try { return (MemorySegment) CS_BATCH_BOOLEAN.invokeExact(vec, op); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csBatchHull(MemorySegment vec)
	{
		try { return (MemorySegment) CS_BATCH_HULL.invokeExact(vec); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csTranslate(MemorySegment cs, double x, double y)
	{
		try { return (MemorySegment) CS_TRANSLATE.invokeExact(cs, x, y); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csRotate(MemorySegment cs, double degrees)
	{
		try { return (MemorySegment) CS_ROTATE.invokeExact(cs, degrees); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csScale(MemorySegment cs, double x, double y)
	{
		try { return (MemorySegment) CS_SCALE.invokeExact(cs, x, y); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csMirror(MemorySegment cs, double axX, double axY)
	{
		try { return (MemorySegment) CS_MIRROR.invokeExact(cs, axX, axY); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csSimplify(MemorySegment cs, double tolerance)
	{
		try { return (MemorySegment) CS_SIMPLIFY.invokeExact(cs, tolerance); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csOffset(MemorySegment cs, double delta, int joinType, double miterLimit, MemorySegment quality)
	{
		try { return (MemorySegment) CS_OFFSET.invokeExact(cs, delta, joinType, miterLimit, quality); } catch (Throwable t) { throw rethrow(t); }
	}

	static double csArea(MemorySegment cs)
	{
		try { return (double) CS_AREA.invokeExact(cs); } catch (Throwable t) { throw rethrow(t); }
	}

	static boolean csIsEmpty(MemorySegment cs)
	{
		try { return (int) CS_IS_EMPTY.invokeExact(cs) != 0; } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csBounds(MemorySegment cs)
	{
		try { return (MemorySegment) CS_BOUNDS.invokeExact(cs); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csToPolygons(MemorySegment cs)
	{
		try { return (MemorySegment) CS_TO_POLYGONS.invokeExact(cs); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment rectMin(SegmentAllocator out, MemorySegment rect)
	{
		try { return (MemorySegment) RECT_MIN.invokeExact(out, rect); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment rectMax(SegmentAllocator out, MemorySegment rect)
	{
		try { return (MemorySegment) RECT_MAX.invokeExact(out, rect); } catch (Throwable t) { throw rethrow(t); }
	}

	static void deleteRect(MemorySegment rect)
	{
		try { DELETE_RECT.invokeExact(rect); } catch (Throwable t) { throw rethrow(t); }
	}

	static MemorySegment csEmptyVec()
	{
		try { return (MemorySegment) CS_EMPTY_VEC.invokeExact(); } catch (Throwable t) { throw rethrow(t); }
	}

	/** Copies the cross-section (a cheap shared reference) into the vector. */
	static void csVecPushBack(MemorySegment vec, MemorySegment cs)
	{
		try { CS_VEC_PUSH_BACK.invokeExact(vec, cs); } catch (Throwable t) { throw rethrow(t); }
	}

	static void deleteCsVec(MemorySegment vec)
	{
		try { DELETE_CS_VEC.invokeExact(vec); } catch (Throwable t) { throw rethrow(t); }
	}
}

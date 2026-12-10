package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

import java.lang.foreign.MemorySegment;
import java.lang.invoke.MethodHandle;
import java.lang.ref.Cleaner;
import java.util.concurrent.atomic.AtomicLong;

/**
 * One owned Manifold C object: the pointer a {@code T*}-returning C function
 * returned, freed exactly once by its {@code manifold_delete_*} function.
 * <p>
 * Freeing happens on {@link #close()} or, if the object is never closed, when it
 * becomes unreachable (through a {@link Cleaner}). Geometry is immutable and shared
 * freely between JavaCSG geometries, so {@link Manifold} and {@link CrossSection}
 * are normally left to the cleaner; short-lived intermediates (meshes, polygon
 * sets) are closed explicitly with try-with-resources.
 * <p>
 * Manifold's C++ objects are thin handles on shared, reference-counted geometry, so
 * freeing one never invalidates another made from it (e.g. the inputs of a boolean
 * can be freed before the lazy result is evaluated).
 * <p>
 * Subclasses must keep {@code this} reachable while a native call uses its pointer
 * (see {@link #ptr()} and {@link java.lang.ref.Reference#reachabilityFence}), or
 * the cleaner could free it mid-call.
 */
public abstract class NativeObject implements AutoCloseable
{
	private static final Cleaner CLEANER = Cleaner.create(r ->
	{
		Thread t = new Thread(r, "JavaCSG-Manifold-cleaner");
		t.setDaemon(true);
		return t;
	});
	private static final AtomicLong LIVE = new AtomicLong();

	private final MemorySegment ptr;
	private final Cleaner.Cleanable cleanable;
	private volatile boolean closed;

	/**
	 * Takes ownership of {@code ptr}.
	 *
	 * @param ptr     a pointer returned by a C function returning {@code T*}
	 * @param deleter the matching {@code manifold_delete_*} handle, {@code (MemorySegment)void}
	 */
	NativeObject(MemorySegment ptr, MethodHandle deleter)
	{
		if (ptr == null || ptr.equals(MemorySegment.NULL))
		{
			throw new IllegalStateException("Manifold returned a null " + getClass().getSimpleName());
		}
		this.ptr = ptr;
		LIVE.incrementAndGet();
		// The action must not refer to this object, or it would never become unreachable.
		this.cleanable = CLEANER.register(this, new Deleter(ptr, deleter));
	}

	/** The native pointer. Callers keep {@code this} reachable until the call that uses it returns. */
	final MemorySegment ptr()
	{
		if (closed)
		{
			throw new IllegalStateException(getClass().getSimpleName() + " is closed");
		}
		return ptr;
	}

	/** Frees the native object now. Idempotent; the object cannot be used afterwards. */
	@Override
	public final void close()
	{
		closed = true;
		cleanable.clean();
	}

	/**
	 * The number of native objects created by this binding and not yet freed, over all
	 * types. For leak tests and diagnostics.
	 */
	public static long liveObjects()
	{
		return LIVE.get();
	}

	private record Deleter(MemorySegment ptr, MethodHandle deleter) implements Runnable
	{
		@Override
		public void run()
		{
			try
			{
				deleter.invokeExact(ptr);
			}
			catch (Throwable t)
			{
				throw new IllegalStateException("could not free a Manifold object", t);
			}
			finally
			{
				LIVE.decrementAndGet();
			}
		}
	}
}

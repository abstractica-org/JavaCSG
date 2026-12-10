package org.abstractica.javacsg;

import org.abstractica.javacsg.impl.baseimpl.JavaCSGBase;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Minkowski sums were removed from the library (2026-12-10): nobody used them
 * and the Manifold backend could not compute them.
 */
class ApiSurfaceTest
{
	private static List<String> minkowskiMethods(Class<?> type)
	{
		return Arrays.stream(type.getMethods())
				.map(Method::getName)
				.filter(name -> name.toLowerCase().contains("minkowsk"))
				.toList();
	}

	@Test
	void publicApiHasNoMinkowski()
	{
		assertEquals(List.of(), minkowskiMethods(JavaCSG.class));
	}

	@Test
	void backendInterfaceHasNoMinkowski()
	{
		assertEquals(List.of(), minkowskiMethods(JavaCSGBase.class));
	}
}

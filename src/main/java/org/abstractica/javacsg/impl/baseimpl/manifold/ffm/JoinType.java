package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

/** ManifoldJoinType: how {@link CrossSection#offset} joins edges, in the C enum's order. */
public enum JoinType
{
	SQUARE, ROUND, MITER, BEVEL;

	int c()
	{
		return ordinal();
	}
}

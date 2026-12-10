package org.abstractica.javacsg.impl.baseimpl.manifold.ffm;

/** ManifoldOpType: the boolean operations, in the C enum's order. */
public enum OpType
{
	ADD, SUBTRACT, INTERSECT;

	int c()
	{
		return ordinal();
	}
}

package org.sparklearts.multitarget.shadow;

/** A target's shadow workspace could not be prepared at all (as opposed to single elements failing). */
public class ShadowSyncException extends Exception {

	public ShadowSyncException(String message) {
		super(message);
	}

	public ShadowSyncException(String message, Throwable cause) {
		super(message, cause);
	}
}

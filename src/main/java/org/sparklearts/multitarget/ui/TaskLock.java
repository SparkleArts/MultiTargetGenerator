package org.sparklearts.multitarget.ui;

import java.util.concurrent.atomic.AtomicBoolean;

/** Generate, build and run all work in the same shadow folders, so only one of them may run at a time. */
final class TaskLock {

	private static final AtomicBoolean BUSY = new AtomicBoolean(false);

	private TaskLock() {
	}

	static boolean tryAcquire() {
		return BUSY.compareAndSet(false, true);
	}

	static void release() {
		BUSY.set(false);
	}
}

package com.xsoftwareforge.xforgesql.provider;

import java.util.concurrent.CountDownLatch;
import java.util.function.Consumer;

import com.xsoftwareforge.xforgesql.provider.thread.ProviderThreadPools;

public class ObjectPromise<N> {

	private final CountDownLatch settled = new CountDownLatch(1);
	private volatile N object;
	private volatile boolean provided = false;
	private volatile boolean cancelled = false;

	public void subscribe(Consumer<N> consumer) {
		ProviderThreadPools.asyncService().submit(() -> {
			try {
				settled.await();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return;
			}

			// Fire only on a real result, not on cancellation. `provided` lets a
			// legitimately null result still trigger the callback (the old code
			// waited on object == null and hung forever on null).
			if (provided && !cancelled) {
				consumer.accept(object);
			}
		});
	}

	public void provide(N object) {
		this.object = object;
		this.provided = true;
		settled.countDown();
	}

	public boolean isCancelled() {
		return cancelled;
	}

	public void cancel() {
		this.cancelled = true;
		settled.countDown();
	}

}

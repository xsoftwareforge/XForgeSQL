package com.xsoftwareforge.xforgesql.provider.thread;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ProviderThreadPools {

	private ProviderThreadPools() {
	}

	private static ExecutorService asyncService;

	public static synchronized ExecutorService asyncService() {
		if (asyncService == null) {
			asyncService = Executors.newCachedThreadPool();
		}
		return asyncService;
	}

}

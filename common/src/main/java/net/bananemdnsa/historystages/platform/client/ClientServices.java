package net.bananemdnsa.historystages.platform.client;

import java.util.ServiceLoader;

/** Holds the loader's {@link ClientLoaderPlatform}. Client code only. */
public final class ClientServices {

    public static final ClientLoaderPlatform PLATFORM = ServiceLoader.load(ClientLoaderPlatform.class, ClientServices.class.getClassLoader())
            .findFirst()
            .orElseThrow(() -> new IllegalStateException("No ClientLoaderPlatform for this loader"));

    private ClientServices() {}
}

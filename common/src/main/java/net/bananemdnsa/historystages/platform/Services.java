package net.bananemdnsa.historystages.platform;

import net.minecraft.server.MinecraftServer;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.ServiceLoader;

/**
 * The questions about the running loader that common code asks: which side this is, whether a mod
 * is present, where the config and game folders are. Stands in for NeoForge's
 * {@code FMLEnvironment}, {@code ModList} and {@code FMLPaths}.
 */
public final class Services {

    /** The running loader's implementation, from its {@code META-INF/services}. */
    public static final LoaderPlatform PLATFORM = load(LoaderPlatform.class);

    private Services() {}

    static <T> T load(Class<T> type) {
        return ServiceLoader.load(type, Services.class.getClassLoader()).findFirst()
                .orElseThrow(() -> new IllegalStateException("No " + type.getName()
                        + " implementation: the loader module's META-INF/services is missing"));
    }

    /** True on the physical client, including the integrated server running inside it. */
    public static boolean isClient() {
        return PLATFORM.isPhysicalClient();
    }

    public static Dist dist() {
        return isClient() ? Dist.CLIENT : Dist.DEDICATED_SERVER;
    }

    public static boolean isModLoaded(String modId) {
        return PLATFORM.isModLoaded(modId);
    }

    public static boolean isDevelopment() {
        return PLATFORM.isDevelopment();
    }

    public static Path configDir() {
        return PLATFORM.configDir();
    }

    public static Path gameDir() {
        return PLATFORM.gameDir();
    }

    /** The running server, or null. Stands in for NeoForge's {@code ServerLifecycleHooks.getCurrentServer()}. */
    public static @Nullable MinecraftServer currentServer() {
        return PLATFORM.currentServer();
    }
}

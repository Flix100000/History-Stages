package net.bananemdnsa.historystages.util;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Questions about an entity type that the editor used to answer by building one.
 *
 * <p>Building an entity runs its constructor, and with it every mod that hooks that constructor.
 * The editor did this for every registered type just to fill its list, so one broken mixin
 * anywhere in a pack took the editor down the moment the list opened (#149: a piglin, whose AI
 * another mod patches, failing to load inside our picker). Telling living from not-living needs
 * no instance at all, and the previews that do need one go through {@link #tryCreate}.
 */
public final class EntityTypeProbe {

    private static final Logger LOGGER = LogUtils.getLogger();

    /** Types that already failed once. Their class is usually broken for the rest of the session. */
    private static final Set<EntityType<?>> FAILED = ConcurrentHashMap.newKeySet();

    private EntityTypeProbe() {}

    /**
     * Whether the type is a living entity, without making one.
     *
     * <p>Every living entity needs its base attributes registered or its own constructor fails,
     * so having them is the same answer {@code instanceof LivingEntity} gave, for modded types
     * too: both loaders fold their attribute registration into this lookup. The player is left out
     * because it cannot be created from its type, which is why the old check never listed it.
     */
    public static boolean isLiving(EntityType<?> type, FeatureFlagSet enabled) {
        if (type == null || type == net.minecraft.world.entity.EntityTypes.PLAYER) return false;
        if (!type.isEnabled(enabled)) return false;
        return DefaultAttributes.hasSupplier(type);
    }

    /**
     * Makes an entity of the type, or returns null when any mod involved refuses.
     *
     * <p>Catches errors and not only exceptions, on purpose. A mixin that fails to apply surfaces
     * as an {@code Error} while the entity's classes load, and that is exactly the failure this
     * exists for: a preview that cannot be drawn is fine, a game that closes is not. Running out
     * of memory or stack still goes through.
     */
    @Nullable
    public static Entity tryCreate(EntityType<?> type, Level level) {
        if (type == null || level == null || FAILED.contains(type)) return null;
        Entity entity = attempt(() -> type.create(level, new EntitySpawnRequest(EntitySpawnReason.LOAD, true)), failure -> {
            if (FAILED.add(type)) {
                LOGGER.warn("[HistoryStages] Could not create '{}' for an editor preview, skipping it: {}",
                        BuiltInRegistries.ENTITY_TYPE.getKey(type), failure.toString());
            }
        });
        return entity;
    }

    /**
     * The guard on its own, so a test can hand it a failure. A broken entity type cannot be made
     * for one: the registry is frozen long before any test runs.
     */
    @Nullable
    public static <T> T attempt(Supplier<T> create, Consumer<Throwable> onFailure) {
        try {
            return create.get();
        } catch (VirtualMachineError e) {
            throw e;
        } catch (Throwable t) {
            onFailure.accept(t);
            return null;
        }
    }
}

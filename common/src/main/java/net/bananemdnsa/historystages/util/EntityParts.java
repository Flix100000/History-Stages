package net.bananemdnsa.historystages.util;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Finds the entity a hitbox part belongs to.
 *
 * <p>Large mod entities are often clicked through helper entities. Small Ships, for one, covers its
 * hulls with {@code smallships:ship_part}, which hands the click to the ship by calling it directly,
 * so no second event is raised. Anything that compares entity ids has to ask for the owner first.
 *
 * <p>There is no shared type to test for: NeoForge has {@code PartEntity}, Fabric has nothing, and
 * Small Ships uses a plain entity. What they have in common is a public {@code getParent()} that
 * returns an entity.
 */
public final class EntityParts {

    /** The parent getter per class, null for the ordinary entities that have none. */
    private static final ClassValue<Method> PARENT_GETTER = new ClassValue<>() {
        @Override
        protected Method computeValue(Class<?> type) {
            return findParentGetter(type);
        }
    };

    private EntityParts() {}

    /** The entity {@code target} is a part of, or {@code target} itself when it stands alone. */
    public static Entity ownerOf(Entity target) {
        if (target instanceof EnderDragonPart part) return part.parentMob;
        // On a mob, a parent would be its mother rather than the body it is a piece of.
        if (target instanceof LivingEntity) return target;
        Method getter = PARENT_GETTER.get(target.getClass());
        if (getter == null) return target;
        try {
            // Null when the owner is not loaded, which on the client can happen for a moment.
            return getter.invoke(target) instanceof Entity owner ? owner : target;
        } catch (ReflectiveOperationException e) {
            return target;
        }
    }

    private static Method findParentGetter(Class<?> type) {
        try {
            Method getter = type.getMethod("getParent");
            if (Modifier.isStatic(getter.getModifiers())
                    || !Entity.class.isAssignableFrom(getter.getReturnType())) return null;
            getter.setAccessible(true);
            return getter;
        } catch (NoSuchMethodException | LinkageError | RuntimeException e) {
            return null;
        }
    }
}

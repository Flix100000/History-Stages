package net.bananemdnsa.historystages.neoforge.mixin.gametest;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The other half of {@link GameTestHooksMixin}: NeoForge puts the namespace in front of the
 * template itself, so a namespaced template hands over only its path.
 */
@Mixin(GameTestRegistry.class)
public abstract class GameTestRegistryMixin {

    @WrapOperation(method = "turnMethodIntoTestFunction", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/gametest/framework/GameTest;template()Ljava/lang/String;"))
    private static String historystages$templatePath(GameTest test, Operation<String> original) {
        String template = original.call(test);
        int colon = template.indexOf(':');
        return colon > 0 ? template.substring(colon + 1) : template;
    }
}

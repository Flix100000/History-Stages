package net.bananemdnsa.historystages.neoforge.mixin.gametest;

import net.minecraft.gametest.framework.GameTest;
import net.neoforged.neoforge.gametest.GameTestHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Method;

/**
 * Lets the shared GameTests name their template the vanilla way, {@code historystages:empty}.
 *
 * <p>Common is compiled against vanilla and cannot carry NeoForge's {@code @GameTestHolder}, so
 * NeoForge would file every shared test under "minecraft" (and skip it, as only this mod's
 * namespace is enabled) and prefix the class name onto the template. For a template that already
 * names its namespace, the namespace is taken from it and nothing is prefixed.
 */
@Mixin(value = GameTestHooks.class, remap = false)
public abstract class GameTestHooksMixin {

    @Inject(method = "getTemplateNamespace", at = @At("HEAD"), cancellable = true)
    private static void historystages$namespaceFromTemplate(Method method, CallbackInfoReturnable<String> cir) {
        GameTest test = method.getAnnotation(GameTest.class);
        if (test != null && test.template().indexOf(':') > 0) {
            cir.setReturnValue(test.template().substring(0, test.template().indexOf(':')));
        }
    }

    @Inject(method = "prefixGameTestTemplate", at = @At("HEAD"), cancellable = true)
    private static void historystages$noPrefixForNamespaced(Method method, CallbackInfoReturnable<Boolean> cir) {
        GameTest test = method.getAnnotation(GameTest.class);
        if (test != null && test.template().indexOf(':') > 0) {
            cir.setReturnValue(false);
        }
    }
}

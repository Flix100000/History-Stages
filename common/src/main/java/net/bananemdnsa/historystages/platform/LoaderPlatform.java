package net.bananemdnsa.historystages.platform;

import net.bananemdnsa.historystages.api.HistoryStagesClientPlugin;
import net.bananemdnsa.historystages.api.HistoryStagesPlugin;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Everything common code needs from the loader it runs on, in one place. Each loader module has
 * exactly one implementation, listed in its {@code META-INF/services}, and {@link Services} loads
 * it once. Common code does not call this directly: it goes through the small facades next to it
 * ({@link Services}, {@link LoaderContext}, {@link Fluids}, {@link Network} and so on), which keep
 * the names the code had on NeoForge.
 */
public interface LoaderPlatform {

    // ---- the loader and its mods ----

    /** "NeoForge" or "Fabric", for logs and the debug report. */
    String loaderName();

    boolean isPhysicalClient();

    boolean isDevelopment();

    boolean isModLoaded(String modId);

    /** Every loaded mod, in the loader's order. */
    List<ModInfo> mods();

    default Optional<ModInfo> mod(String modId) {
        return mods().stream().filter(m -> m.id().equals(modId)).findFirst();
    }

    Path configDir();

    Path gameDir();

    @Nullable MinecraftServer currentServer();

    /** One loaded mod as the loader describes it. */
    record ModInfo(String id, String name, String version) {}

    // ---- addons ----

    void discoverSubscribers();

    void forEachPlugin(BiConsumer<String, HistoryStagesPlugin> body);

    void forEachClientPlugin(BiConsumer<String, HistoryStagesClientPlugin> body);

    // ---- networking ----

    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    void sendToServer(CustomPacketPayload payload);

    boolean isFluidItemContainer(ItemStack stack);

    @Nullable Fluid firstItemFluid(ItemStack stack);

    boolean isFluidCauldron(Block block);

    @Nullable Fluid cauldronFluid(BlockState state);

    boolean hasFluidBlockContainer(Level level, BlockPos pos);

    Component fluidName(Fluid fluid);

    @Nullable Fluid fluidOfLoaderStack(Object subject);

    // ---- reloads ----

    void beginReplay(MinecraftServer server, List<PreparableReloadListener> listeners);

    void endReplay(List<PreparableReloadListener> listeners);

    void tagsReloaded(MinecraftServer server);

    // ------------------------------------------------------------------ menus

    /** Builds the client half of a menu from the block position the server sent along. */
    @FunctionalInterface
    interface PosMenuFactory<T extends net.minecraft.world.inventory.AbstractContainerMenu> {
        T create(int containerId, net.minecraft.world.entity.player.Inventory inventory, BlockPos pos);
    }

    /** A menu type whose opening packet carries one block position. */
    <T extends net.minecraft.world.inventory.AbstractContainerMenu> net.minecraft.world.inventory.MenuType<T>
            posMenuType(PosMenuFactory<T> factory);

    /** Opens a menu made by {@link #posMenuType}, sending {@code pos} along. */
    void openPosMenu(ServerPlayer player, net.minecraft.world.MenuProvider provider, BlockPos pos);

    /**
     * A throwaway client menu of this type for the slot-lock preview, or null when the type needs
     * opening data that is not there.
     */
    @Nullable net.minecraft.world.inventory.AbstractContainerMenu previewMenu(
            net.minecraft.world.inventory.MenuType<?> type, int containerId,
            net.minecraft.world.entity.player.Inventory inventory);

    // ------------------------------------------------------------------ registries

    /** Runs {@code action} once {@code registry} takes new entries: at once, or in the loader's registration event. */
    void whenRegistryOpen(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<?>> registry,
                          Runnable action);
}

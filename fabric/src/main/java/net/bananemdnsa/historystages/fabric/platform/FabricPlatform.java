package net.bananemdnsa.historystages.fabric.platform;

import com.mojang.logging.LogUtils;
import net.bananemdnsa.historystages.api.HistoryStagesClientPlugin;
import net.bananemdnsa.historystages.api.HistoryStagesPlugin;
import net.bananemdnsa.historystages.platform.LoaderPlatform;
import net.bananemdnsa.historystages.util.ServerHolder;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.CommonLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.fluid.CauldronFluidContent;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.nio.file.Path;
import java.util.List;
import java.util.function.BiConsumer;

/** {@link LoaderPlatform} on Fabric Loader and Fabric API. */
public final class FabricPlatform implements LoaderPlatform {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String TEST_PACKAGE = "net.bananemdnsa.historystages.gametest.";

    @Override
    public String loaderName() {
        return "fabric";
    }

    @Override
    public boolean isPhysicalClient() {
        return FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
    }

    @Override
    public boolean isDevelopment() {
        return FabricLoader.getInstance().isDevelopmentEnvironment();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public List<ModInfo> mods() {
        return FabricLoader.getInstance().getAllMods().stream()
                .map(mod -> new ModInfo(mod.getMetadata().getId(), mod.getMetadata().getName(),
                        mod.getMetadata().getVersion().getFriendlyString()))
                .toList();
    }

    @Override
    public Path configDir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public Path gameDir() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public @Nullable MinecraftServer currentServer() {
        return ServerHolder.get();
    }

    // ---- addons ----

    @Override
    public void discoverSubscribers() {
        // Fabric has no annotation scan; addons declare entrypoints instead.
    }

    @Override
    public void forEachPlugin(BiConsumer<String, HistoryStagesPlugin> body) {
        each("historystages", HistoryStagesPlugin.class, body);
    }

    @Override
    public void forEachClientPlugin(BiConsumer<String, HistoryStagesClientPlugin> body) {
        each("historystages:client", HistoryStagesClientPlugin.class, body);
    }

    private static <T> void each(String key, Class<T> type, BiConsumer<String, T> body) {
        for (EntrypointContainer<T> container : FabricLoader.getInstance().getEntrypointContainers(key, type)) {
            String modId = container.getProvider().getMetadata().getId();
            // One broken addon must not cost the others their registration; creating the
            // entrypoint is where a missing class shows up.
            try {
                body.accept(modId, container.getEntrypoint());
            } catch (RuntimeException | LinkageError e) {
                LOGGER.error("[HistoryStages] {} entrypoint of {} failed", key, modId, e);
            }
        }
    }

    // ---- networking ----

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        ClientPlayNetworking.send(payload);
    }

    // ---- fluids ----

    private static @Nullable Storage<FluidVariant> itemStorage(ItemStack stack) {
        if (stack.isEmpty()) return null;
        // A constant context, because this only ever reads.
        return FluidStorage.ITEM.find(stack, ContainerItemContext.withConstant(stack));
    }

    @Override
    public boolean isFluidItemContainer(ItemStack stack) {
        return itemStorage(stack) != null;
    }

    @Override
    public @Nullable Fluid firstItemFluid(ItemStack stack) {
        Storage<FluidVariant> storage = itemStorage(stack);
        if (storage == null) return null;
        for (StorageView<FluidVariant> tank : storage) {
            // The first one and no further: what the item is showing.
            if (tank.isResourceBlank() || tank.getAmount() <= 0) return null;
            return tank.getResource().getFluid();
        }
        return null;
    }

    @Override
    public boolean isFluidCauldron(Block block) {
        return CauldronFluidContent.getForBlock(block) != null;
    }

    @Override
    public @Nullable Fluid cauldronFluid(BlockState state) {
        CauldronFluidContent content = CauldronFluidContent.getForBlock(state.getBlock());
        if (content == null || content.currentLevel(state) <= 0) return null;
        return content.fluid;
    }

    @Override
    public boolean hasFluidBlockContainer(Level level, BlockPos pos) {
        return FluidStorage.SIDED.find(level, pos, null) != null;
    }

    @Override
    public Component fluidName(Fluid fluid) {
        return FluidVariantAttributes.getName(FluidVariant.of(source(fluid)));
    }

    /** FluidVariant refuses flowing fluids; their source looks and reads the same. */
    public static Fluid source(Fluid fluid) {
        return fluid instanceof net.minecraft.world.level.material.FlowingFluid flowing ? flowing.getSource() : fluid;
    }

    @Override
    public @Nullable Fluid fluidOfLoaderStack(Object subject) {
        return subject instanceof FluidVariant variant ? variant.getFluid() : null;
    }

    // ---- reloads ----

    @Override
    public void beginReplay(MinecraftServer server, List<net.minecraft.server.packs.resources.PreparableReloadListener> listeners) {
    }

    @Override
    public void endReplay(List<net.minecraft.server.packs.resources.PreparableReloadListener> listeners) {
    }

    @Override
    public void tagsReloaded(MinecraftServer server) {
        // Some mods build their recipe caches when tags arrive rather than in a listener of
        // their own, since that is the first moment both recipes and tags are ready.
        CommonLifecycleEvents.TAGS_LOADED.invoker().onTagsLoaded(server.registryAccess(), false);
    }

    // ---- menus ----

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> posMenuType(PosMenuFactory<T> factory) {
        return new ExtendedScreenHandlerType<>(factory::create, BlockPos.STREAM_CODEC);
    }

    @Override
    public void openPosMenu(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        player.openMenu(new ExtendedScreenHandlerFactory<BlockPos>() {
            @Override
            public BlockPos getScreenOpeningData(ServerPlayer opener) {
                return pos;
            }

            @Override
            public Component getDisplayName() {
                return provider.getDisplayName();
            }

            @Override
            public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player opener) {
                return provider.createMenu(id, inventory, opener);
            }
        });
    }

    @Override
    public @Nullable AbstractContainerMenu previewMenu(MenuType<?> type, int containerId, Inventory inventory) {
        // A menu that needs opening data has nothing to build from here; the in-world pick covers it.
        if (type instanceof ExtendedScreenHandlerType<?, ?>) return null;
        return type.create(containerId, inventory);
    }

    // ---- registries ----

    @Override
    public void whenRegistryOpen(net.minecraft.resources.ResourceKey<? extends net.minecraft.core.Registry<?>> registry,
                                 Runnable action) {
        action.run();
    }
}

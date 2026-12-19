package net.bananemdnsa.historystages.neoforge.platform;

import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import net.bananemdnsa.historystages.HistoryStages;
import net.bananemdnsa.historystages.api.HistoryStagesClientPlugin;
import net.bananemdnsa.historystages.api.HistoryStagesPlugin;
import net.bananemdnsa.historystages.platform.LoaderPlatform;
import net.bananemdnsa.historystages.platform.bus.EventBus;
import net.bananemdnsa.historystages.platform.bus.EventBusSubscriber;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerResources;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.fluids.CauldronFluidContent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.RegisterEvent;
import net.neoforged.neoforge.resource.ContextAwareReloadListener;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.neoforged.neoforgespi.language.ModFileScanData;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Type;
import org.slf4j.Logger;

import java.lang.annotation.ElementType;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

/** {@link LoaderPlatform} on NeoForge. */
public final class NeoForgePlatform implements LoaderPlatform {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Type SUBSCRIBER = Type.getType(EventBusSubscriber.class);

    /** The mod bus, handed over by the mod constructor before anything is registered. */
    private static @Nullable IEventBus modBus;

    public static void setModBus(IEventBus bus) {
        modBus = bus;
    }

    @Override
    public String loaderName() {
        return "neoforge";
    }

    @Override
    public boolean isPhysicalClient() {
        return FMLEnvironment.dist.isClient();
    }

    @Override
    public boolean isDevelopment() {
        return !FMLEnvironment.production;
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public List<ModInfo> mods() {
        return ModList.get().getMods().stream()
                .map(mod -> new ModInfo(mod.getModId(), mod.getDisplayName(), mod.getVersion().toString()))
                .toList();
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public Path gameDir() {
        return FMLPaths.GAMEDIR.get();
    }

    @Override
    public @Nullable MinecraftServer currentServer() {
        return ServerLifecycleHooks.getCurrentServer();
    }

    // ---- addons ----

    /**
     * Puts every other mod's class carrying the platform {@code @EventBusSubscriber} on the bus.
     * History Stages' own handlers are listed in {@code Handlers} and registered on purpose, per
     * side, so its own jar is left out of the scan.
     */
    @Override
    public void discoverSubscribers() {
        for (ModFileScanData scan : ModList.get().getAllScanData()) {
            boolean own = scan.getIModInfoData().stream()
                    .flatMap(file -> file.getMods().stream())
                    .anyMatch(mod -> HistoryStages.MOD_ID.equals(mod.getModId()));
            if (own) continue;
            scan.getAnnotations().stream()
                    .filter(data -> SUBSCRIBER.equals(data.annotationType()) && data.targetType() == ElementType.TYPE)
                    .forEach(data -> register(data.clazz().getClassName()));
        }
    }

    private static void register(String className) {
        try {
            EventBus.register(Class.forName(className, true, NeoForgePlatform.class.getClassLoader()));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOGGER.error("[HistoryStages] Could not register event subscriber {}", className, e);
        }
    }

    @Override
    public void forEachPlugin(BiConsumer<String, HistoryStagesPlugin> body) {
        // NeoForge addons come in through discoverSubscribers.
    }

    @Override
    public void forEachClientPlugin(BiConsumer<String, HistoryStagesClientPlugin> body) {
    }

    // ---- networking ----

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }

    // ---- fluids ----

    private static @Nullable IFluidHandlerItem itemHandler(ItemStack stack) {
        if (stack.isEmpty()) return null;
        return stack.getCapability(Capabilities.FluidHandler.ITEM);
    }

    @Override
    public boolean isFluidItemContainer(ItemStack stack) {
        return itemHandler(stack) != null;
    }

    @Override
    public @Nullable Fluid firstItemFluid(ItemStack stack) {
        IFluidHandlerItem handler = itemHandler(stack);
        if (handler == null || handler.getTanks() == 0) return null;
        // The first tank and no further: what the item is showing.
        FluidStack contents = handler.getFluidInTank(0);
        return contents.isEmpty() ? null : contents.getFluid();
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
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null) != null;
    }

    @Override
    public Component fluidName(Fluid fluid) {
        return fluid.getFluidType().getDescription();
    }

    @Override
    public @Nullable Fluid fluidOfLoaderStack(Object subject) {
        return subject instanceof FluidStack stack ? stack.getFluid() : null;
    }

    // ---- reloads ----

    @Override
    public void beginReplay(MinecraftServer server, List<PreparableReloadListener> listeners) {
        ReloadableServerResources managers = server.getServerResources().managers();
        inject(listeners, managers.getConditionContext(), managers.getRegistryLookup());
    }

    @Override
    public void endReplay(List<PreparableReloadListener> listeners) {
        inject(listeners, ICondition.IContext.EMPTY, RegistryAccess.EMPTY);
    }

    private static void inject(List<PreparableReloadListener> listeners, ICondition.IContext context,
                               net.minecraft.core.HolderLookup.Provider lookup) {
        for (PreparableReloadListener listener : listeners) {
            if (listener instanceof ContextAwareReloadListener aware) aware.injectContext(context, lookup);
        }
    }

    @Override
    public void tagsReloaded(MinecraftServer server) {
        NeoForge.EVENT_BUS.post(new TagsUpdatedEvent(
                server.getServerResources().managers().fullRegistries().get(), false, false));
    }

    // ---- menus ----

    @Override
    public <T extends AbstractContainerMenu> MenuType<T> posMenuType(PosMenuFactory<T> factory) {
        return IMenuTypeExtension.create((id, inventory, buf) -> factory.create(id, inventory, buf.readBlockPos()));
    }

    @Override
    public void openPosMenu(ServerPlayer player, MenuProvider provider, BlockPos pos) {
        player.openMenu(provider, buf -> buf.writeBlockPos(pos));
    }

    @Override
    public @Nullable AbstractContainerMenu previewMenu(MenuType<?> type, int containerId, Inventory inventory) {
        // An empty buffer: a menu that reads opening data out of it fails, and the in-world pick
        // covers that one.
        RegistryFriendlyByteBuf empty = new RegistryFriendlyByteBuf(Unpooled.buffer(), inventory.player.registryAccess());
        try {
            return type.create(containerId, inventory, empty);
        } catch (RuntimeException e) {
            return null;
        }
    }

    // ---- registries ----

    @Override
    public void whenRegistryOpen(ResourceKey<? extends Registry<?>> registry, Runnable action) {
        Objects.requireNonNull(modBus, "NeoForgePlatform.setModBus was not called before registering")
                .addListener(RegisterEvent.class, event -> {
                    if (event.getRegistryKey().equals(registry)) action.run();
                });
    }
}

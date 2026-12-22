package net.bananemdnsa.historystages.client.scroll;

import net.bananemdnsa.historystages.block.entity.ScrollShelfBlockEntity;
import net.bananemdnsa.historystages.compat.ScrollVariants;
import net.bananemdnsa.historystages.data.StageEntry;
import net.bananemdnsa.historystages.data.StageManager;
import net.bananemdnsa.historystages.data.graph.GraphColors;
import net.bananemdnsa.historystages.init.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Tints the paper of the scroll models with the colour their stage sets.
 *
 * <p>Works from its own snapshot rather than from {@link StageManager}: shelves ask from the chunk
 * building threads, and in singleplayer the server shares the stage maps, so comparing against
 * them could not tell that a colour had changed.
 */
public final class ScrollPaperColors {
    private static final int UNTINTED = -1;

    private static volatile Map<String, Integer> colors = Map.of();

    private ScrollPaperColors() {}

    /** Call after new stage definitions arrive. Rebuilds the chunks only if a colour changed. */
    public static void refresh() {
        Map<String, Integer> next = new HashMap<>();
        // Global stages last, so they win an id that exists in both trees.
        collect(StageManager.getIndividualStages(), next);
        collect(StageManager.getStages(), next);
        if (next.equals(colors)) return;
        colors = Map.copyOf(next);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) mc.levelRenderer.allChanged();
    }

    private static void collect(Map<String, StageEntry> stages, Map<String, Integer> out) {
        stages.forEach((id, entry) -> {
            if (GraphColors.isValid(entry.getScrollColor())) {
                out.put(id, opaque(entry.getScrollColor()));
            } else {
                out.remove(id);
            }
        });
    }

    private static int opaque(String hex) {
        return 0xFF000000 | GraphColors.parse(hex, 0xFFFFFF);
    }

    /** Tint index 0 of the scroll item models is the paper; the gold handles have none. */
    public static int item(ItemStack stack, int tintIndex) {
        if (tintIndex != 0) return UNTINTED;
        // Only the editor's preview carries a dye; see preview().
        DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
        return dyed != null ? 0xFF000000 | dyed.rgb() : ofStage(stack);
    }

    /**
     * Tint indices 1 to 6 are the shelf's slots. 0 is left out because the game asks for it to
     * colour the particles of a block being broken, and those are wood.
     */
    public static int shelf(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int tintIndex) {
        if (level == null || pos == null || tintIndex < 1) return UNTINTED;
        if (!(level.getBlockEntity(pos) instanceof ScrollShelfBlockEntity shelf)) return UNTINTED;
        if (tintIndex > shelf.getContainerSize()) return UNTINTED;
        ItemStack stack = shelf.getItem(tintIndex - 1);
        return stack.is(ModItems.RESEARCH_SCROLL.get()) ? ofStage(stack) : UNTINTED;
    }

    // Runs per quad and frame, hence no copy of the tag: a scroll in research carries its deposits.
    @SuppressWarnings("deprecation")
    private static int ofStage(ItemStack stack) {
        Map<String, Integer> current = colors;
        if (current.isEmpty()) return UNTINTED;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return UNTINTED;
        return current.getOrDefault(data.getUnsafe().getString(ScrollVariants.STAGE_RESEARCH_KEY), UNTINTED);
    }

    /** A scroll in a colour that is not saved yet, for the stage editor. */
    public static ItemStack preview(String hex) {
        ItemStack stack = new ItemStack(ModItems.RESEARCH_SCROLL.get());
        if (GraphColors.isValid(hex)) {
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(GraphColors.parse(hex, 0xFFFFFF), false));
        }
        return stack;
    }
}

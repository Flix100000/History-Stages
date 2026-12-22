package net.bananemdnsa.historystages.data.lock.recipe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds recipe ids that a stage gates but the game does not have.
 *
 * <p>Until this existed, {@code StageManager} checked recipe ids for being well-formed
 * ResourceLocations and nothing else, so a lock on a recipe that is not loaded simply gated
 * nothing — silently, with no line anywhere saying so.
 *
 * <p>Generated recipes turn that from an odd case into the normal one. Ids such as
 * {@code somepack:crafting_shaped_7} are derived from the order the recipes were written in, so
 * reordering renumbers them and every lock pointing into them goes dead. Script mods are the worst
 * case for this and none of them build for fabric, but a data pack generator numbers the same way.
 *
 * <p>Minecraft-free by construction: the caller supplies both sets, so the comparison itself can
 * be tested on a classpath that has no game on it.
 */
public final class RecipeIdAudit {

    private RecipeIdAudit() {}

    /** One stage gating one recipe id that is not loaded. */
    public record MissingRecipe(String stageId, String recipeId) {
        /** The debug report's warning for it. */
        public String message() {
            return "Stage '" + stageId + "' gates recipe '" + recipeId + "', which is not loaded. "
                    + "The lock does nothing. Script-generated ids change when the script is reordered.";
        }
    }

    /**
     * @param recipesByStage stage id → the recipe ids that stage gates
     * @param loadedRecipeIds every recipe id the game currently knows
     * @return one entry per stage-and-recipe pair, ordered by stage then recipe so that two runs
     *         over the same data produce the same log
     */
    public static List<MissingRecipe> missing(Map<String, ? extends Collection<String>> recipesByStage,
                                              Set<String> loadedRecipeIds) {
        List<MissingRecipe> out = new ArrayList<>();

        recipesByStage.forEach((stageId, recipeIds) -> {
            if (recipeIds == null) return;
            for (String recipeId : recipeIds) {
                if (recipeId != null && !loadedRecipeIds.contains(recipeId)) {
                    out.add(new MissingRecipe(stageId, recipeId));
                }
            }
        });

        out.sort(Comparator.comparing(MissingRecipe::stageId).thenComparing(MissingRecipe::recipeId));
        return out;
    }
}

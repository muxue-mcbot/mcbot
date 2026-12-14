package com.mcbot.servercontrol;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;

/** Version shim for MC 1.20.1 Forge: reading recipes and brewing rules (see {@link Version}). */
final class VersionRecipes {
    private VersionRecipes() {}

    /** Every recipe of this type the server has loaded, with its id. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static <T extends Recipe<?>> List<IdRecipe<T>> all(MinecraftServer server, RecipeType<T> type) {
        List<IdRecipe<T>> recipes = new ArrayList<>();
        for (Object recipe : server.getRecipeManager().getAllRecipesFor((RecipeType) type)) {
            T r = (T) recipe;
            recipes.add(new IdRecipe<>(r.getId(), r));
        }
        return recipes;
    }

    /** The cooking recipe of this type that takes this one input, as the furnace itself would pick it. */
    static <T extends AbstractCookingRecipe> Optional<IdRecipe<T>> cookingFor(ServerPlayer player, RecipeType<T> type, ItemStack input) {
        return player.getServer().getRecipeManager().getRecipeFor(type, new SimpleContainer(input), player.level()).map(r -> new IdRecipe<>(r.getId(), r));
    }

    /** The recipes a stonecutter menu offers for its current input, in button order. */
    static List<IdRecipe<StonecutterRecipe>> stonecutterOptions(StonecutterMenu menu) {
        List<IdRecipe<StonecutterRecipe>> options = new ArrayList<>();
        for (StonecutterRecipe r : menu.getRecipes()) options.add(new IdRecipe<>(r.getId(), r));
        return options;
    }

    /** Whether the server's brewing rules (vanilla's and the ones mods add through Forge) take this stack as a reagent. */
    static boolean brewingIngredient(ServerLevel level, ItemStack stack) { return BrewingRecipeRegistry.isValidIngredient(stack); }

    /** What brewing this reagent into this bottle gives, or EMPTY when the rules have no such mix. */
    static ItemStack brewingMix(ServerLevel level, ItemStack subject, ItemStack ingredient) {
        if (subject.isEmpty()) return ItemStack.EMPTY;
        return BrewingRecipeRegistry.getOutput(subject.copy(), ingredient);
    }
}

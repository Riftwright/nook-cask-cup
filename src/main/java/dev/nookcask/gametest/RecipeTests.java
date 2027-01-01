package dev.nookcask.gametest;

import static dev.nookcask.gametest.DrinkGameTests.check;
import static dev.nookcask.gametest.DrinkGameTests.test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

import dev.nookcask.NookCask;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.TransmuteRecipe;

/**
 * The add-on's crafting recipes against everything else loaded - vanilla's, Nookworks', Nook Technology's, each other:
 * laid in a crafting grid, each of ours makes only what it is for. Two recipes on one grid leave one of them never
 * crafted, whichever the game finds first (the Beer Mug's and Whisky Glass's glass; the Stemware Rack, which was
 * Nookworks' Bench's grid, frozen since its 1.0).
 */
final class RecipeTests {
    private RecipeTests() {}

    static void register() {
        test("recipes_each_grid_makes_one_thing", RecipeTests::oneEach);
    }

    /**
     * Each of our shaped and shapeless recipes, laid out with the first item of each ingredient (a shaped one also
     * mirrored, as a player may lay it), is matched by itself and no other crafting recipe.
     */
    private static void oneEach(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<RecipeHolder<?>> crafting = level.getServer().getRecipeManager().getRecipes().stream()
                .filter(holder -> holder.value() instanceof CraftingRecipe).toList();
        List<String> clashes = new ArrayList<>();
        int ours = 0;
        for (RecipeHolder<?> holder : crafting) {
            String id = holder.id().identifier().toString();
            if (!holder.id().identifier().getNamespace().equals(NookCask.MODID)) {
                continue;
            }
            List<List<ItemStack>> grids = grids(holder.value());
            if (grids == null) {
                continue; // a special recipe of ours, if any: no grid of its own to lay out
            }
            ours++;
            if (grids.isEmpty()) {
                clashes.add(id + ": an ingredient with no item in it");
                continue;
            }
            for (List<ItemStack> grid : grids) {
                CraftingInput input = CraftingInput.ofPositioned(3, 3, grid).input();
                List<String> matches = new ArrayList<>();
                for (RecipeHolder<?> other : crafting) {
                    if (((CraftingRecipe) other.value()).matches(input, level)) {
                        matches.add(other.id().identifier().toString());
                    }
                }
                if (!matches.equals(List.of(id))) {
                    clashes.add(id + " " + describe(grid) + " -> " + matches);
                }
            }
        }
        check(helper, ours >= 50, "our crafting recipes are found (54 when this was written): " + ours);
        check(helper, clashes.isEmpty(), clashes.size() + " grids not ours alone: " + String.join("; ", clashes));
        helper.succeed();
    }

    /**
     * The 3x3 grids {@code recipe} is laid out in (row by row): a shaped one at the top left and mirrored, a shapeless
     * one its ingredients in order. Null for a recipe of neither kind; empty when an ingredient has no item.
     */
    private static @Nullable List<List<ItemStack>> grids(Object recipe) {
        if (recipe instanceof ShapedRecipe shaped) {
            ShapedRecipePattern pattern = shaped.pattern;
            List<ItemStack> grid = emptyGrid();
            List<ItemStack> mirrored = emptyGrid();
            for (int y = 0; y < pattern.height(); y++) {
                for (int x = 0; x < pattern.width(); x++) {
                    Optional<Ingredient> ingredient = pattern.ingredients().get(y * pattern.width() + x);
                    if (ingredient.isEmpty()) {
                        continue;
                    }
                    ItemStack first = first(ingredient.get());
                    if (first == null) {
                        return List.of();
                    }
                    grid.set(y * 3 + x, first);
                    mirrored.set(y * 3 + pattern.width() - 1 - x, first.copy());
                }
            }
            return List.of(grid, mirrored);
        }
        if (recipe instanceof ShapelessRecipe || recipe instanceof TransmuteRecipe) {
            List<ItemStack> grid = emptyGrid();
            List<Ingredient> ingredients = ((CraftingRecipe) recipe).placementInfo().ingredients();
            for (int i = 0; i < ingredients.size(); i++) {
                ItemStack first = first(ingredients.get(i));
                if (first == null) {
                    return List.of();
                }
                grid.set(i, first);
            }
            return List.of(grid);
        }
        return null;
    }

    private static List<ItemStack> emptyGrid() {
        return new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
    }

    private static @Nullable ItemStack first(Ingredient ingredient) {
        return ingredient.items().findFirst().map(Holder::value).map(ItemStack::new).orElse(null);
    }

    private static String describe(List<ItemStack> grid) {
        List<String> rows = new ArrayList<>();
        for (int y = 0; y < 3; y++) {
            List<String> row = new ArrayList<>();
            for (int x = 0; x < 3; x++) {
                ItemStack stack = grid.get(y * 3 + x);
                row.add(stack.isEmpty() ? "-" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
            }
            rows.add(String.join(" ", row));
        }
        return "[" + String.join(" / ", rows) + "]";
    }
}

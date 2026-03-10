package me.vital1ks.paintertable.recipe;

import me.vital1ks.paintertable.item.SketchBookData;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class AddSketchToBookRecipe extends CustomRecipe {
    public AddSketchToBookRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return findBookAndSketch(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Found found = findBookAndSketch(input);
        if (found == null) {
            return ItemStack.EMPTY;
        }
        ItemStack out = found.book().copyWithCount(1);
        if (!SketchBookData.appendSketch(out, found.sketch())) {
            return ItemStack.EMPTY;
        }
        return out;
    }

    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipes.ADD_SKETCH_TO_BOOK.get();
    }

    private static Found findBookAndSketch(CraftingInput input) {
        ItemStack book = ItemStack.EMPTY;
        ItemStack sketch = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModBlocks.SKETCH_BOOK.get())) {
                if (!book.isEmpty()) {
                    return null;
                }
                book = stack;
                continue;
            }
            if (stack.is(ModBlocks.SKETCH.get())) {
                if (!sketch.isEmpty()) {
                    return null;
                }
                sketch = stack;
                continue;
            }
            return null;
        }
        if (book.isEmpty() || sketch.isEmpty()) {
            return null;
        }
        if (SketchBookData.getStoredPageCount(book) >= SketchBookData.getMaxPages()) {
            return null;
        }
        return new Found(book, sketch);
    }

    private record Found(ItemStack book, ItemStack sketch) {
    }
}

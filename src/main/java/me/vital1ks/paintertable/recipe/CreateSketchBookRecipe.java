package me.vital1ks.paintertable.recipe;

import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class CreateSketchBookRecipe extends CustomRecipe {
    public CreateSketchBookRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return findIngredients(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        if (findIngredients(input) == null) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(ModBlocks.SKETCH_BOOK.get());
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.is(ModBlocks.PENCIL.get())) {
                continue;
            }
            ItemStack pencil = stack.copyWithCount(1);
            pencil.setDamageValue(pencil.getDamageValue() + 1);
            if (pencil.getDamageValue() < pencil.getMaxDamage()) {
                remaining.set(i, pencil);
            }
            break;
        }
        return remaining;
    }

    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 5;
    }

    @Override
    public RecipeSerializer<? extends CustomRecipe> getSerializer() {
        return ModRecipes.CREATE_SKETCH_BOOK.get();
    }

    private static Found findIngredients(CraftingInput input) {
        int densePaperCount = 0;
        int leatherCount = 0;
        int pencilCount = 0;
        int pencilSlot = -1;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(ModBlocks.DENSE_PAPER.get())) {
                densePaperCount++;
                continue;
            }
            if (stack.is(Items.LEATHER)) {
                leatherCount++;
                continue;
            }
            if (stack.is(ModBlocks.PENCIL.get())) {
                pencilCount++;
                pencilSlot = i;
                continue;
            }
            return null;
        }

        if (densePaperCount != 3 || leatherCount != 1 || pencilCount != 1) {
            return null;
        }
        return new Found(pencilSlot);
    }

    private record Found(int pencilSlot) {
    }
}

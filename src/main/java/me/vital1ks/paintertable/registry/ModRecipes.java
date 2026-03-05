package me.vital1ks.paintertable.registry;

import me.vital1ks.paintertable.PainterTable;
import me.vital1ks.paintertable.recipe.AddSketchToBookRecipe;
import me.vital1ks.paintertable.recipe.CreateSketchBookRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, PainterTable.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AddSketchToBookRecipe>> ADD_SKETCH_TO_BOOK = RECIPE_SERIALIZERS.register(
        "add_sketch_to_book",
        () -> new SimpleCraftingRecipeSerializer<>(AddSketchToBookRecipe::new)
    );

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CreateSketchBookRecipe>> CREATE_SKETCH_BOOK = RECIPE_SERIALIZERS.register(
        "create_sketch_book",
        () -> new SimpleCraftingRecipeSerializer<>(CreateSketchBookRecipe::new)
    );

    private ModRecipes() {
    }
}

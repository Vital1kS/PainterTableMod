package me.vital1ks.paintertable.registry;

import me.vital1ks.paintertable.PainterTable;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PainterTable.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = CREATIVE_MODE_TABS.register(
        "main",
        () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.paintertable.main"))
            .icon(() -> new ItemStack(ModBlocks.PAINTER_TABLE_ITEM.get()))
            .displayItems((params, output) -> {
                output.accept(ModBlocks.PAINTER_TABLE_ITEM.get());
                output.accept(ModBlocks.PENCIL.get());
                output.accept(ModBlocks.SKETCH.get());
                output.accept(ModBlocks.SKETCH_BOOK.get());
                output.accept(ModBlocks.DENSE_PAPER.get());
            })
            .build()
    );

    private ModCreativeTabs() {
    }
}

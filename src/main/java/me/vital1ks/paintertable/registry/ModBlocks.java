package me.vital1ks.paintertable.registry;

import me.vital1ks.paintertable.PainterTable;
import me.vital1ks.paintertable.block.PainterTableBlock;
import me.vital1ks.paintertable.item.PencilItem;
import me.vital1ks.paintertable.item.SketchBookItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(PainterTable.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PainterTable.MODID);

    public static final DeferredBlock<Block> PAINTER_TABLE = BLOCKS.register(
        "painter_table",
        () -> new PainterTableBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE))
    );

    public static final DeferredItem<Item> PAINTER_TABLE_ITEM = ITEMS.register(
        "painter_table",
        () -> new BlockItem(PAINTER_TABLE.get(), new Item.Properties())
    );

    public static final DeferredItem<Item> PENCIL = ITEMS.register(
        "pencil",
        () -> new PencilItem(new Item.Properties().durability(64))
    );

    public static final DeferredItem<Item> SKETCH = ITEMS.register(
        "sketch",
        () -> new Item(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> SKETCH_BOOK = ITEMS.register(
        "sketch_book",
        () -> new SketchBookItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> DENSE_PAPER = ITEMS.register(
        "dense_paper",
        () -> new Item(new Item.Properties())
    );

    private ModBlocks() {
    }
}

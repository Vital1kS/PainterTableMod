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

    public static final DeferredBlock<Block> PAINTER_TABLE = BLOCKS.registerBlock(
        "painter_table",
        PainterTableBlock::new,
        BlockBehaviour.Properties.ofFullCopy(Blocks.CRAFTING_TABLE)
    );

    public static final DeferredItem<BlockItem> PAINTER_TABLE_ITEM = ITEMS.registerSimpleBlockItem(PAINTER_TABLE);

    public static final DeferredItem<PencilItem> PENCIL = ITEMS.registerItem(
        "pencil",
        properties -> new PencilItem(properties.durability(64))
    );

    public static final DeferredItem<Item> SKETCH = ITEMS.registerItem(
        "sketch",
        properties -> new Item(properties.stacksTo(1))
    );

    public static final DeferredItem<SketchBookItem> SKETCH_BOOK = ITEMS.registerItem(
        "sketch_book",
        properties -> new SketchBookItem(properties.stacksTo(1))
    );

    public static final DeferredItem<Item> DENSE_PAPER = ITEMS.registerSimpleItem("dense_paper");

    private ModBlocks() {
    }
}

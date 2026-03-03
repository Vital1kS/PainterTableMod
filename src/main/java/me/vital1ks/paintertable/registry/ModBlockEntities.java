package me.vital1ks.paintertable.registry;

import me.vital1ks.paintertable.PainterTable;
import me.vital1ks.paintertable.block.entity.PainterTableBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, PainterTable.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PainterTableBlockEntity>> PAINTER_TABLE = BLOCK_ENTITIES.register(
        "painter_table",
        () -> BlockEntityType.Builder.of(PainterTableBlockEntity::new, ModBlocks.PAINTER_TABLE.get()).build(null)
    );

    private ModBlockEntities() {
    }
}

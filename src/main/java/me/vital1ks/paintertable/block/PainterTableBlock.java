package me.vital1ks.paintertable.block;

import com.mojang.serialization.MapCodec;
import me.vital1ks.paintertable.block.entity.PainterTableBlockEntity;
import me.vital1ks.paintertable.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

public class PainterTableBlock extends BaseEntityBlock {
    public static final MapCodec<PainterTableBlock> CODEC = simpleCodec(PainterTableBlock::new);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    public PainterTableBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide()) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof PainterTableBlockEntity tableBlockEntity && player instanceof ServerPlayer serverPlayer) {
                serverPlayer.openMenu(tableBlockEntity, buf -> buf.writeBlockPos(pos));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PainterTableBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide()) {
            return null;
        }
        return createTickerHelper(blockEntityType, ModBlockEntities.PAINTER_TABLE.get(), PainterTableBlockEntity::serverTick);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        if (!level.isClientSide() && level instanceof Level serverLevel) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof PainterTableBlockEntity tableBlockEntity) {
                for (int slot = 0; slot <= PainterTableBlockEntity.OUTPUT_SLOT; slot++) {
                    ItemStack stack = tableBlockEntity.getItem(slot);
                    if (!stack.isEmpty()) {
                        Containers.dropItemStack(serverLevel, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
                    }
                }
                dropStoredDye(serverLevel, pos, Items.CYAN_DYE, tableBlockEntity.getStoredDyeForSlot(PainterTableBlockEntity.CYAN_SLOT));
                dropStoredDye(serverLevel, pos, Items.MAGENTA_DYE, tableBlockEntity.getStoredDyeForSlot(PainterTableBlockEntity.MAGENTA_SLOT));
                dropStoredDye(serverLevel, pos, Items.YELLOW_DYE, tableBlockEntity.getStoredDyeForSlot(PainterTableBlockEntity.YELLOW_SLOT));
                dropStoredDye(serverLevel, pos, Items.BLACK_DYE, tableBlockEntity.getStoredDyeForSlot(PainterTableBlockEntity.BLACK_SLOT));
                tableBlockEntity.clearContent();
            }
        }
        super.destroy(level, pos, state);
    }

    private static void dropStoredDye(Level level, BlockPos pos, net.minecraft.world.item.Item item, int count) {
        int left = count;
        while (left > 0) {
            int drop = Math.min(left, 64);
            Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(item, drop));
            left -= drop;
        }
    }
}

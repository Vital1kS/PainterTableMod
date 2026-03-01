package me.vital1ks.block.entity;

import me.vital1ks.menu.PainterTableMenu;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.core.BlockPos;

public class PainterTableBlockEntity extends BaseContainerBlockEntity {
	public static final int CONTAINER_SIZE = 10;
	public static final int CYAN_SLOT = 0;
	public static final int MAGENTA_SLOT = 1;
	public static final int YELLOW_SLOT = 2;
	public static final int BLACK_SLOT = 3;
	public static final int EMPTY_MAP_SLOT = 4;
	public static final int URL_SLOT = 5;
	public static final int OUTPUT_SLOT = 6;
	public static final int WIDTH_BUTTON_SLOT = 7;
	public static final int HEIGHT_BUTTON_SLOT = 8;
	public static final int DRAW_BUTTON_SLOT = 9;

	private NonNullList<ItemStack> items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);

	public PainterTableBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.PAINTER_TABLE, pos, state);
	}

	@Override
	protected Component getDefaultName() {
		return Component.translatable("container.paintertable.painter_table");
	}

	@Override
	public int getContainerSize() {
		return CONTAINER_SIZE;
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		if (slot == EMPTY_MAP_SLOT) {
			return stack.is(Items.MAP);
		}
		if (slot == URL_SLOT) {
			return stack.is(Items.PAPER) || stack.is(Items.WRITABLE_BOOK) || stack.is(Items.WRITTEN_BOOK);
		}
		if (slot == OUTPUT_SLOT || slot == WIDTH_BUTTON_SLOT || slot == HEIGHT_BUTTON_SLOT || slot == DRAW_BUTTON_SLOT) {
			return false;
		}
		return isAllowedDyeForSlot(slot, stack);
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return this.items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> items) {
		this.items = items;
	}

	@Override
	protected AbstractContainerMenu createMenu(int syncId, Inventory playerInventory) {
		return new PainterTableMenu(syncId, playerInventory, this);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.items = NonNullList.withSize(CONTAINER_SIZE, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(input, this.items);
		clearButtonSlots();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		clearButtonSlots();
		super.saveAdditional(output);
		ContainerHelper.saveAllItems(output, this.items);
	}

	private void clearButtonSlots() {
		this.items.set(WIDTH_BUTTON_SLOT, ItemStack.EMPTY);
		this.items.set(HEIGHT_BUTTON_SLOT, ItemStack.EMPTY);
		this.items.set(DRAW_BUTTON_SLOT, ItemStack.EMPTY);
	}

	public static boolean isAllowedDyeForSlot(int slot, ItemStack stack) {
		return switch (slot) {
			case CYAN_SLOT -> stack.is(Items.CYAN_DYE);
			case MAGENTA_SLOT -> stack.is(Items.MAGENTA_DYE);
			case YELLOW_SLOT -> stack.is(Items.YELLOW_DYE);
			case BLACK_SLOT -> stack.is(Items.BLACK_DYE);
			default -> false;
		};
	}
}

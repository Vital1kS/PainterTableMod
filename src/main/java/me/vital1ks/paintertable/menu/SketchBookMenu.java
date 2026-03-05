package me.vital1ks.paintertable.menu;

import me.vital1ks.paintertable.item.SketchBookData;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;

public class SketchBookMenu extends AbstractContainerMenu {
    public static final int BUTTON_PREV_PAGE = 0;
    public static final int BUTTON_NEXT_PAGE = 1;
    private static final int BOOK_SLOT = 0;
    private static final int BOOK_SLOT_COUNT = 1;
    private static final int DATA_PAGE = 0;

    private final Player owner;
    private final InteractionHand hand;
    private final ContainerData data;
    private final Container pageContainer;

    public SketchBookMenu(int syncId, Inventory playerInventory, FriendlyByteBuf buffer) {
        this(syncId, playerInventory, buffer.readEnum(InteractionHand.class));
    }

    public SketchBookMenu(int syncId, Inventory playerInventory, InteractionHand hand) {
        this(syncId, playerInventory, hand, new SimpleContainerData(1));
    }

    private SketchBookMenu(int syncId, Inventory playerInventory, InteractionHand hand, ContainerData data) {
        super(ModMenus.SKETCH_BOOK.get(), syncId);
        this.owner = playerInventory.player;
        this.hand = hand;
        this.data = data;
        this.addDataSlots(this.data);
        this.data.set(DATA_PAGE, SketchBookData.getCurrentPage(getBookStack()));

        this.pageContainer = new SimpleContainer(1) {
            @Override
            public ItemStack getItem(int index) {
                return index == 0 ? getCurrentPageStack() : ItemStack.EMPTY;
            }

            @Override
            public ItemStack removeItem(int index, int count) {
                if (index != 0) {
                    return ItemStack.EMPTY;
                }
                ItemStack current = getCurrentPageStack();
                if (current.isEmpty()) {
                    return ItemStack.EMPTY;
                }
                ItemStack result = current.split(count);
                setCurrentPageStack(current.isEmpty() ? ItemStack.EMPTY : current);
                return result;
            }

            @Override
            public ItemStack removeItemNoUpdate(int index) {
                if (index != 0) {
                    return ItemStack.EMPTY;
                }
                ItemStack current = getCurrentPageStack();
                setCurrentPageStack(ItemStack.EMPTY);
                return current;
            }

            @Override
            public void setItem(int index, ItemStack stack) {
                if (index == 0) {
                    setCurrentPageStack(stack);
                }
            }

            @Override
            public void setChanged() {
                // Backed directly by the held item stack; no separate inventory sync needed here.
            }

            @Override
            public boolean stillValid(Player player) {
                return SketchBookMenu.this.stillValid(player);
            }
        };

        this.addSlot(new Slot(this.pageContainer, BOOK_SLOT, -1000, -1000) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) {
                return false;
            }
        });
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        int pageCount = Math.max(1, getPageCount());
        int maxPage = pageCount - 1;
        int page = Math.max(0, Math.min(maxPage, getCurrentPage()));
        int targetPage = page;
        if (id == BUTTON_PREV_PAGE) {
            if (page <= 0) {
                return false;
            }
            targetPage = page - 1;
        } else if (id == BUTTON_NEXT_PAGE) {
            if (page >= maxPage) {
                return false;
            }
            targetPage = page + 1;
        } else {
            return false;
        }
        if (targetPage == page) {
            return false;
        }
        this.data.set(DATA_PAGE, targetPage);
        persistCurrentPage();
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        ItemStack stack = player.getItemInHand(this.hand);
        return !stack.isEmpty() && stack.is(ModBlocks.SKETCH_BOOK.get());
    }

    public int getCurrentPage() {
        int page = this.data.get(DATA_PAGE);
        int max = getPageCount() - 1;
        if (page > max) {
            this.data.set(DATA_PAGE, max);
            persistCurrentPage();
            return max;
        }
        if (page < 0) {
            this.data.set(DATA_PAGE, 0);
            persistCurrentPage();
            return 0;
        }
        return page;
    }

    public void setClientPage(int page) {
        int max = Math.max(0, getPageCount() - 1);
        this.data.set(DATA_PAGE, Math.max(0, Math.min(max, page)));
    }

    public int getPageCount() {
        return SketchBookData.getVisiblePageCount(getBookStack());
    }

    public ItemStack getCurrentPageSketch() {
        return getCurrentPageStack();
    }

    public String getBookCustomTitle() {
        return SketchBookData.getCustomTitle(getBookStack());
    }

    public void renameBook(String title) {
        ItemStack book = getBookStack();
        if (book.isEmpty()) {
            return;
        }
        SketchBookData.setCustomTitle(book, title);
        this.owner.getInventory().setChanged();
    }

    public String getCurrentSketchCustomTitle() {
        ItemStack sketch = getCurrentPageStack();
        if (sketch.isEmpty()) {
            return "";
        }
        Component customName = sketch.get(DataComponents.CUSTOM_NAME);
        return customName == null ? "" : customName.getString().trim();
    }

    public void renameCurrentSketch(String title) {
        ItemStack sketch = getCurrentPageStack();
        if (sketch.isEmpty()) {
            return;
        }
        String normalized = title == null ? "" : title.trim();
        if (normalized.isEmpty()) {
            sketch.remove(DataComponents.CUSTOM_NAME);
        } else {
            sketch.set(DataComponents.CUSTOM_NAME, Component.literal(normalized));
        }
        setCurrentPageStack(sketch);
    }

    private ItemStack getCurrentPageStack() {
        ItemStack book = getBookStack();
        if (book.isEmpty()) {
            return ItemStack.EMPTY;
        }
        return SketchBookData.getPage(book, getCurrentPage());
    }

    private void setCurrentPageStack(ItemStack stack) {
        ItemStack book = getBookStack();
        if (book.isEmpty()) {
            return;
        }
        SketchBookData.setPage(book, getCurrentPage(), stack);
        int max = getPageCount() - 1;
        if (this.data.get(DATA_PAGE) > max) {
            this.data.set(DATA_PAGE, max);
        }
        persistCurrentPage();
        this.owner.getInventory().setChanged();
    }

    private ItemStack getBookStack() {
        ItemStack inHand = this.owner.getItemInHand(this.hand);
        return inHand.is(ModBlocks.SKETCH_BOOK.get()) ? inHand : ItemStack.EMPTY;
    }

    private void persistCurrentPage() {
        ItemStack book = getBookStack();
        if (book.isEmpty()) {
            return;
        }
        SketchBookData.setCurrentPage(book, this.data.get(DATA_PAGE));
    }

    @Override
    public void removed(Player player) {
        persistCurrentPage();
        super.removed(player);
    }

}

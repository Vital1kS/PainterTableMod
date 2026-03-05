package me.vital1ks.paintertable.item;

import me.vital1ks.paintertable.config.PainterTableConfig;
import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModDataComponents;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.ArrayList;
import java.util.List;

public final class SketchBookData {
    private SketchBookData() {
    }

    public static int getMaxPages() {
        return PainterTableConfig.getMaxSketchBookPages();
    }

    public static List<ItemStack> readPages(ItemStack book) {
        if (book.isEmpty() || !book.is(ModBlocks.SKETCH_BOOK.get())) {
            return List.of();
        }
        ItemContainerContents contents = book.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        List<ItemStack> pages = new ArrayList<>();
        int slots = Math.min(getMaxPages(), contents.getSlots());
        for (int i = 0; i < slots; i++) {
            ItemStack stack = contents.getStackInSlot(i);
            if (stack.is(ModBlocks.SKETCH.get()) && !stack.isEmpty()) {
                pages.add(stack.copyWithCount(1));
            }
        }
        return pages;
    }

    public static int getStoredPageCount(ItemStack book) {
        return readPages(book).size();
    }

    public static int getVisiblePageCount(ItemStack book) {
        return Math.max(1, getStoredPageCount(book));
    }

    public static int getCurrentPage(ItemStack book) {
        if (book.isEmpty() || !book.is(ModBlocks.SKETCH_BOOK.get())) {
            return 0;
        }
        Integer page = book.get(ModDataComponents.SKETCH_BOOK_PAGE);
        int max = Math.max(0, getVisiblePageCount(book) - 1);
        if (page == null) {
            return 0;
        }
        return Math.max(0, Math.min(max, page));
    }

    public static String getCustomTitle(ItemStack book) {
        if (book.isEmpty() || !book.is(ModBlocks.SKETCH_BOOK.get())) {
            return "";
        }
        String value = book.get(ModDataComponents.SKETCH_BOOK_TITLE);
        return value == null ? "" : value.trim();
    }

    public static void setCustomTitle(ItemStack book, String title) {
        if (book.isEmpty() || !book.is(ModBlocks.SKETCH_BOOK.get())) {
            return;
        }
        String normalized = title == null ? "" : title.trim();
        if (normalized.isEmpty()) {
            book.remove(ModDataComponents.SKETCH_BOOK_TITLE);
        } else {
            book.set(ModDataComponents.SKETCH_BOOK_TITLE, normalized);
        }
        updateDisplayName(book);
    }

    public static void setCurrentPage(ItemStack book, int page) {
        if (book.isEmpty() || !book.is(ModBlocks.SKETCH_BOOK.get())) {
            return;
        }
        int max = Math.max(0, getVisiblePageCount(book) - 1);
        int clamped = Math.max(0, Math.min(max, page));
        book.set(ModDataComponents.SKETCH_BOOK_PAGE, clamped);
        updateDisplayName(book);
    }

    public static ItemStack getPage(ItemStack book, int pageIndex) {
        List<ItemStack> pages = readPages(book);
        if (pageIndex < 0 || pageIndex >= pages.size()) {
            return ItemStack.EMPTY;
        }
        return pages.get(pageIndex).copy();
    }

    public static boolean appendSketch(ItemStack book, ItemStack sketch) {
        if (book.isEmpty() || !book.is(ModBlocks.SKETCH_BOOK.get())) {
            return false;
        }
        if (sketch.isEmpty() || !sketch.is(ModBlocks.SKETCH.get())) {
            return false;
        }
        List<ItemStack> pages = readPages(book);
        if (pages.size() >= getMaxPages()) {
            return false;
        }
        pages.add(sketch.copyWithCount(1));
        writePages(book, pages);
        return true;
    }

    public static void setPage(ItemStack book, int pageIndex, ItemStack sketchOrEmpty) {
        if (book.isEmpty() || !book.is(ModBlocks.SKETCH_BOOK.get())) {
            return;
        }
        List<ItemStack> pages = new ArrayList<>(readPages(book));
        boolean hasSketch = !sketchOrEmpty.isEmpty() && sketchOrEmpty.is(ModBlocks.SKETCH.get());
        if (!hasSketch) {
            if (pageIndex >= 0 && pageIndex < pages.size()) {
                pages.remove(pageIndex);
            }
            writePages(book, pages);
            return;
        }

        if (pageIndex < 0) {
            return;
        }
        if (pageIndex >= pages.size()) {
            if (pages.size() >= getMaxPages()) {
                return;
            }
            pages.add(sketchOrEmpty.copyWithCount(1));
        } else {
            pages.set(pageIndex, sketchOrEmpty.copyWithCount(1));
        }
        writePages(book, pages);
    }

    private static void writePages(ItemStack book, List<ItemStack> pages) {
        if (pages.isEmpty()) {
            book.remove(DataComponents.CONTAINER);
            updateDisplayName(book);
            return;
        }
        NonNullList<ItemStack> out = NonNullList.withSize(Math.min(getMaxPages(), pages.size()), ItemStack.EMPTY);
        for (int i = 0; i < out.size(); i++) {
            ItemStack stack = pages.get(i);
            out.set(i, stack.is(ModBlocks.SKETCH.get()) ? stack.copyWithCount(1) : ItemStack.EMPTY);
        }
        ItemContainerContents contents = ItemContainerContents.fromItems(out);
        if (contents.equals(ItemContainerContents.EMPTY)) {
            book.remove(DataComponents.CONTAINER);
        } else {
            book.set(DataComponents.CONTAINER, contents);
        }
        updateDisplayName(book);
    }

    private static void updateDisplayName(ItemStack book) {
        if (book.isEmpty() || !book.is(ModBlocks.SKETCH_BOOK.get())) {
            return;
        }
        int current = getCurrentPage(book) + 1;
        int total = getVisiblePageCount(book);
        String customTitle = getCustomTitle(book);
        MutableComponent baseName = customTitle.isEmpty() ? Component.translatable("item.paintertable.sketch_book") : Component.literal(customTitle);
        Component name = baseName
            .append(Component.literal(" [" + current + "/" + total + "]"));
        book.set(DataComponents.CUSTOM_NAME, name);
    }
}

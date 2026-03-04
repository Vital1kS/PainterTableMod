package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.registry.ModBlocks;
import me.vital1ks.paintertable.registry.ModDataComponents;
import me.vital1ks.paintertable.image.MapArtImageService;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class SketchPayloadHandler {
    private SketchPayloadHandler() {
    }

    public static void handleSubmitSketchUrl(SubmitSketchUrlPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player == null) {
                return;
            }
            if (!(player instanceof ServerPlayer serverPlayer)) {
                return;
            }

            InteractionHand hand = payload.hand();
            InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack pencilStack = player.getItemInHand(hand);
            ItemStack paperStack = player.getItemInHand(otherHand);
            if (!pencilStack.is(ModBlocks.PENCIL.get()) || !paperStack.is(ModBlocks.DENSE_PAPER.get())) {
                sendProgress(serverPlayer, payload.requestId(), 0, true, false, "Need pencil in one hand and dense paper in the other");
                return;
            }

            String url = payload.url() == null ? "" : payload.url().trim();
            if (url.isEmpty()) {
                sendProgress(serverPlayer, payload.requestId(), 0, true, false, "Empty URL");
                return;
            }
            String sketchName = payload.name() == null ? "" : payload.name().trim();
            sendProgress(serverPlayer, payload.requestId(), 1, false, false, "");
            MapArtImageService.CacheStoreResult cached = MapArtImageService.cacheImageFromUrl(
                url,
                progress -> sendProgress(serverPlayer, payload.requestId(), progress, false, false, "")
            );
            if (cached.imageId() == null || cached.imageId().isBlank()) {
                String normalized = cached.normalizedUrl() == null ? url : cached.normalizedUrl();
                player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url", normalized), false);
                if (cached.error() != null && !cached.error().isBlank()) {
                    player.displayClientMessage(Component.translatable("message.paintertable.image_load_failed_url_reason", cached.error()), false);
                }
                sendProgress(serverPlayer, payload.requestId(), 100, true, false, cached.error() == null ? "Download failed" : cached.error());
                return;
            }
            String normalizedUrl = cached.normalizedUrl() == null ? url : cached.normalizedUrl();

            if (!player.getAbilities().instabuild) {
                paperStack.shrink(1);
                pencilStack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
            }

            ItemStack sketchStack = new ItemStack(ModBlocks.SKETCH.get());
            if (!sketchName.isEmpty()) {
                sketchStack.set(DataComponents.CUSTOM_NAME, Component.literal(sketchName));
            }
            sketchStack.set(ModDataComponents.SKETCH_URL, normalizedUrl);
            sketchStack.set(ModDataComponents.SKETCH_IMAGE_ID, cached.imageId());
            sketchStack.set(ModDataComponents.SKETCH_WIDTH, 1);
            sketchStack.set(ModDataComponents.SKETCH_HEIGHT, 1);
            sketchStack.set(ModDataComponents.SKETCH_DITHER, true);
            if (!player.addItem(sketchStack)) {
                player.drop(sketchStack, false);
            }
            sendProgress(serverPlayer, payload.requestId(), 100, true, true, "");
        });
    }

    private static void sendProgress(ServerPlayer player, String requestId, int progress, boolean done, boolean success, String message) {
        if (player == null) {
            return;
        }
        String id = requestId == null ? "" : requestId;
        String text = message == null ? "" : message;
        PacketDistributor.sendToPlayer(player, new SketchDownloadProgressPayload(id, progress, done, success, text));
    }
}

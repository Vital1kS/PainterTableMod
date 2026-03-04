package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.PainterTable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;

public record SubmitSketchUrlPayload(InteractionHand hand, String url, String name, String requestId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SubmitSketchUrlPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PainterTable.MODID, "submit_sketch_url"));

    public static final StreamCodec<FriendlyByteBuf, SubmitSketchUrlPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> {
            buffer.writeEnum(payload.hand);
            buffer.writeUtf(payload.url, 1024);
            buffer.writeUtf(payload.name, 128);
            buffer.writeUtf(payload.requestId, 64);
        },
        buffer -> new SubmitSketchUrlPayload(
            buffer.readEnum(InteractionHand.class),
            buffer.readUtf(1024),
            buffer.readUtf(128),
            buffer.readUtf(64)
        )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

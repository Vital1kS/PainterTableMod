package me.vital1ks.paintertable.network;

import me.vital1ks.paintertable.PainterTable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record SketchDownloadProgressPayload(String requestId, int progress, boolean done, boolean success, String message)
    implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SketchDownloadProgressPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(PainterTable.MODID, "sketch_download_progress"));

    public static final StreamCodec<FriendlyByteBuf, SketchDownloadProgressPayload> STREAM_CODEC = StreamCodec.of(
        (buffer, payload) -> {
            buffer.writeUtf(payload.requestId, 64);
            buffer.writeVarInt(payload.progress);
            buffer.writeBoolean(payload.done);
            buffer.writeBoolean(payload.success);
            buffer.writeUtf(payload.message, 256);
        },
        buffer -> new SketchDownloadProgressPayload(
            buffer.readUtf(64),
            buffer.readVarInt(),
            buffer.readBoolean(),
            buffer.readBoolean(),
            buffer.readUtf(256)
        )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}

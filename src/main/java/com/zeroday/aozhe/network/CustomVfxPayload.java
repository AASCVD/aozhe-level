package com.zeroday.aozhe.network;

import com.zeroday.aozhe.AozheMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record CustomVfxPayload(Identifier id, double x, double y, double z) implements CustomPacketPayload {
	public static final Type<CustomVfxPayload> TYPE = new Type<>(AozheMod.id("custom_vfx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, CustomVfxPayload> STREAM_CODEC = StreamCodec.of(
			(buf, p) -> { buf.writeUtf(p.id().toString()); buf.writeDouble(p.x()); buf.writeDouble(p.y()); buf.writeDouble(p.z()); },
			buf -> new CustomVfxPayload(Identifier.parse(buf.readUtf()), buf.readDouble(), buf.readDouble(), buf.readDouble()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

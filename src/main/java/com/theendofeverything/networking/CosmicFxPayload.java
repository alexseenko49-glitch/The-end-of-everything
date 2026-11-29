package com.theendofeverything.networking;

import com.theendofeverything.TheEndOfEverything;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * One-shot client visual effect.
 *
 * @param kind {@link #REBIRTH_FLASH}, {@link #BLACK_HOLE_HIT}, {@link #COSMIC_EVENT}, {@link #STAGE_UP}, {@link #SEAL_BROKEN}
 * @param arg  extra argument (cosmic event ordinal, stage, ...)
 */
public record CosmicFxPayload(int kind, double x, double y, double z, int arg) implements CustomPayload {
	public static final int REBIRTH_FLASH = 0;
	public static final int BLACK_HOLE_HIT = 1;
	public static final int COSMIC_EVENT = 2;
	public static final int STAGE_UP = 3;
	public static final int SEAL_BROKEN = 4;

	public static final Id<CosmicFxPayload> ID = new Id<>(TheEndOfEverything.id("cosmic_fx"));
	public static final PacketCodec<RegistryByteBuf, CosmicFxPayload> CODEC = CustomPayload.codecOf(CosmicFxPayload::write, CosmicFxPayload::read);

	private void write(RegistryByteBuf buf) {
		buf.writeVarInt(kind);
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
		buf.writeVarInt(arg);
	}

	private static CosmicFxPayload read(RegistryByteBuf buf) {
		return new CosmicFxPayload(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt());
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}

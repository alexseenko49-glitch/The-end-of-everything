package com.theendofeverything.networking;

import com.theendofeverything.TheEndOfEverything;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * Nearest-anomaly reading for the Anomaly Detector HUD.
 *
 * @param type  {@link com.theendofeverything.anomalies.AnomalyType} ordinal, -1 for none
 * @param scan  true for an active (right-click) scan, false for passive updates while held
 */
public record DetectorPayload(int type, double x, double y, double z, float distance, boolean scan) implements CustomPayload {
	public static final Id<DetectorPayload> ID = new Id<>(TheEndOfEverything.id("detector"));
	public static final PacketCodec<RegistryByteBuf, DetectorPayload> CODEC = CustomPayload.codecOf(DetectorPayload::write, DetectorPayload::read);

	private void write(RegistryByteBuf buf) {
		buf.writeVarInt(type + 1);
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
		buf.writeFloat(distance);
		buf.writeBoolean(scan);
	}

	private static DetectorPayload read(RegistryByteBuf buf) {
		return new DetectorPayload(buf.readVarInt() - 1, buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readBoolean());
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}

package com.theendofeverything.networking;

import com.theendofeverything.TheEndOfEverything;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

/**
 * Global catastrophe state broadcast to every player (every 20 ticks and on change).
 * Carries everything the client needs for HUD, sky tint, countdown effects and the
 * long-range black hole render, independent of entity tracking range.
 *
 * @param phase           {@link com.theendofeverything.data.WorldPhase} ordinal
 * @param countdownLeft   ticks left in COUNTDOWN
 * @param countdownTotal  total countdown ticks
 * @param hasHole         whether a main black hole exists
 * @param dimension       dimension id string of the black hole (overworld)
 * @param stage           1..5
 * @param radius          effective consumption radius
 * @param coreRadius      event horizon radius
 * @param pullRadius      gravity influence radius
 * @param hp              current HP
 * @param maxHp           maximum HP
 * @param stageProgress   0..1 progress to the next stage
 * @param absorbing       true while a white hole is absorbing it
 * @param whiteX          white hole x while colliding/absorbing
 */
public record WorldStatePayload(int phase, int countdownLeft, int countdownTotal, boolean hasHole, String dimension,
								double x, double y, double z, int stage, float radius, float coreRadius, float pullRadius,
								int hp, int maxHp, float stageProgress, boolean absorbing, double whiteX, double whiteY, double whiteZ)
	implements CustomPayload {
	public static final Id<WorldStatePayload> ID = new Id<>(TheEndOfEverything.id("world_state"));
	public static final PacketCodec<RegistryByteBuf, WorldStatePayload> CODEC = CustomPayload.codecOf(WorldStatePayload::write, WorldStatePayload::read);

	private void write(RegistryByteBuf buf) {
		buf.writeVarInt(phase);
		buf.writeVarInt(countdownLeft);
		buf.writeVarInt(countdownTotal);
		buf.writeBoolean(hasHole);
		buf.writeString(dimension);
		buf.writeDouble(x);
		buf.writeDouble(y);
		buf.writeDouble(z);
		buf.writeVarInt(stage);
		buf.writeFloat(radius);
		buf.writeFloat(coreRadius);
		buf.writeFloat(pullRadius);
		buf.writeVarInt(hp);
		buf.writeVarInt(maxHp);
		buf.writeFloat(stageProgress);
		buf.writeBoolean(absorbing);
		buf.writeDouble(whiteX);
		buf.writeDouble(whiteY);
		buf.writeDouble(whiteZ);
	}

	private static WorldStatePayload read(RegistryByteBuf buf) {
		return new WorldStatePayload(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readString(),
			buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
			buf.readVarInt(), buf.readVarInt(), buf.readFloat(), buf.readBoolean(), buf.readDouble(), buf.readDouble(), buf.readDouble());
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}

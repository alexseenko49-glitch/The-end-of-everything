package com.theendofeverything.networking;

import com.theendofeverything.TheEndOfEverything;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;

import java.util.ArrayList;
import java.util.List;

/** The player's unlocked journal entry ids; {@code open} asks the client to open the journal screen. */
public record JournalSyncPayload(List<String> unlocked, boolean open) implements CustomPayload {
	public static final Id<JournalSyncPayload> ID = new Id<>(TheEndOfEverything.id("journal_sync"));
	public static final PacketCodec<RegistryByteBuf, JournalSyncPayload> CODEC = CustomPayload.codecOf(JournalSyncPayload::write, JournalSyncPayload::read);

	private void write(RegistryByteBuf buf) {
		buf.writeVarInt(unlocked.size());
		for (String id : unlocked) {
			buf.writeString(id);
		}
		buf.writeBoolean(open);
	}

	private static JournalSyncPayload read(RegistryByteBuf buf) {
		int n = Math.min(buf.readVarInt(), 256);
		List<String> ids = new ArrayList<>(n);
		for (int i = 0; i < n; i++) {
			ids.add(buf.readString(64));
		}
		return new JournalSyncPayload(ids, buf.readBoolean());
	}

	@Override
	public Id<? extends CustomPayload> getId() {
		return ID;
	}
}

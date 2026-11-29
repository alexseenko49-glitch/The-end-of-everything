package com.theendofeverything.world;

import com.theendofeverything.data.EndState;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.networking.ModNetworking;
import com.theendofeverything.registry.ModItems;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

/**
 * Per-player Anomaly Journal discoveries (stored in {@link EndState}) and the passive discovery
 * triggers (proximity to the seal, owning shards/bow/detector), checked staggered: each player is
 * looked at once every 40 ticks, offset by their entity id.
 */
public final class JournalManager {
	private JournalManager() {
	}

	/** Unlocks an entry; notifies and syncs the player when it is new. */
	public static void unlock(ServerPlayerEntity player, JournalEntry entry) {
		MinecraftServer server = player.getEntityWorld().getServer();
		if (server == null) {
			return;
		}
		if (EndState.get(server).unlock(player.getUuid(), entry)) {
			player.sendMessage(Text.translatable("message.the_end_of_everything.journal_unlocked", Text.translatable(entry.titleKey()))
				.formatted(Formatting.LIGHT_PURPLE, Formatting.ITALIC), false);
			ModNetworking.sendJournal(player, false);
		}
	}

	public static void unlockAll(MinecraftServer server, JournalEntry entry) {
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			unlock(player, entry);
		}
	}

	public static void tickPlayers(MinecraftServer server, EndState state, long tick) {
		for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
			if ((tick + player.getId()) % 40 != 0) {
				continue;
			}
			if (state.isSealPlaced() && player.getEntityWorld() == server.getOverworld()) {
				BlockPos seal = state.sealPos();
				if (player.squaredDistanceTo(seal.getX() + 0.5, seal.getY() + 0.5, seal.getZ() + 0.5) < 12 * 12) {
					unlock(player, JournalEntry.SEAL);
				}
			}
			PlayerInventory inventory = player.getInventory();
			if (has(inventory, ModItems.WHITE_HOLE_SHARD)) {
				unlock(player, JournalEntry.SHARDS);
			}
			if (has(inventory, ModItems.WHITE_HOLE_BOW)) {
				unlock(player, JournalEntry.BOW);
			}
			if (has(inventory, ModItems.ANOMALY_DETECTOR)) {
				unlock(player, JournalEntry.DETECTOR);
			}
			if (has(inventory, ModItems.WHITE_HOLE_CORE)) {
				unlock(player, JournalEntry.WHITE_HOLE);
			}
		}
	}

	private static boolean has(PlayerInventory inventory, Item item) {
		for (int i = 0; i < inventory.size(); i++) {
			ItemStack stack = inventory.getStack(i);
			if (stack.isOf(item)) {
				return true;
			}
		}
		return false;
	}
}

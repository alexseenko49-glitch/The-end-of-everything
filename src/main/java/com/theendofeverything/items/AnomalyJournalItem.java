package com.theendofeverything.items;

import com.theendofeverything.networking.ModNetworking;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/** Opens the Anomaly Journal: the server sends the player's discoveries with the "open" flag. */
public class AnomalyJournalItem extends Item {
	public AnomalyJournalItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		if (user instanceof ServerPlayerEntity player) {
			ModNetworking.sendJournal(player, true);
			ModNetworking.sendState(player);
		}
		return ActionResult.SUCCESS;
	}
}

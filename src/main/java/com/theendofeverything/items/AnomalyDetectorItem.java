package com.theendofeverything.items;

import com.theendofeverything.anomalies.AnomalyLocator;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.JournalEntry;
import com.theendofeverything.networking.ModNetworking;
import com.theendofeverything.sounds.ModSounds;
import com.theendofeverything.world.JournalManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/**
 * Anomaly Detector. Right-click: active scan (cooldown) that reports type, distance and compass
 * direction of the nearest anomaly in chat. While held, the server sends a passive reading every
 * 10 ticks so the HUD overlay can point at it.
 */
public class AnomalyDetectorItem extends Item {
	public AnomalyDetectorItem(Settings settings) {
		super(settings);
	}

	@Override
	public ActionResult use(World world, PlayerEntity user, Hand hand) {
		ItemStack stack = user.getStackInHand(hand);
		if (!(user instanceof ServerPlayerEntity player)) {
			return ActionResult.SUCCESS;
		}
		AnomalyLocator.Reading reading = AnomalyLocator.nearest(player, ConfigManager.get().detectorRange);
		ModNetworking.sendDetector(player, reading.toPayload(true));
		if (reading.type() == null) {
			player.sendMessage(Text.translatable("message.the_end_of_everything.detector.none").formatted(Formatting.GRAY), false);
		} else {
			player.sendMessage(Text.translatable("message.the_end_of_everything.detector.found", Text.translatable(reading.type().translationKey()),
				(int) Math.round(reading.distance()), Text.translatable(AnomalyLocator.directionKey(player.getEntityPos(), reading.pos())))
				.formatted(Formatting.LIGHT_PURPLE), false);
		}
		world.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ANOMALY_WHISPER, SoundCategory.PLAYERS, 0.6f, 1.6f);
		player.getItemCooldownManager().set(stack, ConfigManager.get().detectorCooldownTicks);
		JournalManager.unlock(player, JournalEntry.DETECTOR);
		return ActionResult.SUCCESS;
	}

	@Override
	public void inventoryTick(ItemStack stack, ServerWorld world, Entity entity, EquipmentSlot slot) {
		if (slot != EquipmentSlot.MAINHAND && slot != EquipmentSlot.OFFHAND) {
			return;
		}
		if (entity instanceof ServerPlayerEntity player && (world.getTime() + player.getId()) % 10 == 0) {
			ModNetworking.sendDetector(player, AnomalyLocator.nearest(player, ConfigManager.get().detectorRange).toPayload(false));
		}
	}
}

package com.theendofeverything.gametest;

import com.theendofeverything.blackhole.BlackHoleManager;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.entities.BlackHoleEntity;
import com.theendofeverything.entities.EnergyProjectileEntity;
import com.theendofeverything.entities.SmallBlackHoleEntity;
import com.theendofeverything.entities.WhiteHoleEntity;
import com.theendofeverything.items.AmmoCategory;
import com.theendofeverything.registry.ModBlocks;
import com.theendofeverything.registry.ModEntities;
import com.theendofeverything.registry.ModItems;
import com.theendofeverything.world.CatastropheManager;
import com.theendofeverything.world.SealManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.TestContext;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;

/**
 * Server GameTests for the core loop. Tests that touch the global catastrophe state run in their
 * own test environment (= their own batch), so they never overlap with other tests.
 */
public class TeoeGameTests {
	/**
	 * Seal placed at startup → seal re-placed in the test area and broken → countdown starts →
	 * countdown skipped → black hole spawns → one confirmed bow hit removes exactly 1 HP →
	 * a hit at 1 HP triggers the rebirth → SAVED, black hole removed, the colliding white hole is
	 * reset to stage I and keeps its owner.
	 */
	@GameTest(environment = "the_end_of_everything_test:catastrophe", maxTicks = 400)
	public void catastropheLifecycle(TestContext context) {
		ServerWorld world = context.getWorld();
		MinecraftServer server = world.getServer();
		EndState state = EndState.get(server);
		context.assertTrue(state.isSealPlaced(), "the Ancient Seal was placed when the server started");
		context.assertTrue(world.getBlockState(state.sealPos()).isOf(ModBlocks.ANCIENT_SEAL), "seal block exists at the recorded position");

		BlackHoleManager.removeAll(world, state);
		state.resetAll();
		BlockPos seal = context.getAbsolutePos(new BlockPos(3, 1, 3));
		SealManager.placeSealAt(world, state, seal);
		context.expectBlock(ModBlocks.ANCIENT_SEAL, new BlockPos(3, 1, 3));
		context.assertEquals(WorldPhase.DORMANT, state.phase(), "dormant before the seal breaks");

		world.breakBlock(seal, false);
		context.assertEquals(WorldPhase.COUNTDOWN, state.phase(), "breaking the seal starts the countdown");
		context.assertEquals(ConfigManager.get().countdownTicks(), state.countdownTicksLeft(), "full countdown");

		context.assertTrue(CatastropheManager.skipCountdown(server), "skip works during countdown");
		context.assertEquals(WorldPhase.ACTIVE, state.phase(), "black hole active");
		BlackHoleEntity hole = BlackHoleManager.findEntity(world, state);
		context.assertTrue(hole != null, "black hole entity spawned");
		Vec3d center = state.blackHolePos();
		context.assertTrue(center.distanceTo(Vec3d.ofBottomCenter(seal).add(0, ConfigManager.get().blackHoleSpawnHeight, 0)) < 1.0,
			"black hole forms above the seal");
		int maxHp = state.health().max();
		context.assertEquals(maxHp, state.health().hp(), "full HP");

		PlayerEntity shooter = context.createMockPlayer(GameMode.SURVIVAL);
		shooter.setPosition(center.add(8, -1, 0));
		fireAt(world, shooter, center.add(6, 0, 0), center);

		context.waitAndRun(20, () -> {
			context.assertEquals(maxHp - 1, state.health().hp(), "a confirmed bow hit removes exactly 1 HP");
			context.assertEquals(WorldPhase.ACTIVE, state.phase(), "still active");
			// A tamed stage VI white hole senses the black hole and starts the collision by itself.
			WhiteHoleEntity whiteHole = context.spawnEntity(ModEntities.WHITE_HOLE, new BlockPos(1, 2, 1));
			whiteHole.setOwner(shooter.getUuid());
			whiteHole.setStageDirect(6);
			context.waitAndRun(25, () -> {
			context.assertEquals(WorldPhase.COLLISION, state.phase(), "stage VI white hole begins the collision");
			context.assertEquals(whiteHole.getUuid(), state.collidingWhiteHole(), "colliding white hole recorded");
			context.assertEquals(maxHp - 1, state.health().hp(), "no HP lost from the approach alone");
			state.health().set(1);
			fireAt(world, shooter, center.add(6, 0, 0), center);
			context.waitAndRun(20, () -> {
				context.assertEquals(WorldPhase.SAVED, state.phase(), "HP 0 triggers the rebirth");
				context.assertTrue(state.isWorldSaved(), "world saved flag persisted");
				context.assertEquals(0, state.health().hp(), "HP never below zero");
				context.assertTrue(BlackHoleManager.findEntity(world, state) == null && (hole.isRemoved()), "black hole removed");
				context.assertTrue(whiteHole.isAlive(), "white hole survives the rebirth");
				context.assertEquals(1, whiteHole.getStage(), "white hole reset to stage I");
				context.assertEquals(shooter.getUuid(), whiteHole.getOwnerUuid(), "white hole keeps its owner");
				context.assertEquals(WhiteHoleEntity.MODE_FOLLOW, whiteHole.getMode(), "white hole resumes following");
				int rebirths = state.rebirthCount();
				CatastropheManager.rebirth(server, null);
				context.assertEquals(rebirths, state.rebirthCount(), "rebirth cannot run twice");
				// leave a clean dormant world (seal restored at spawn) for anything that runs afterwards
				CatastropheManager.reset(server);
				context.assertEquals(WorldPhase.DORMANT, state.phase(), "reset to dormant");
				whiteHole.discard();
				context.complete();
			});
			});
		});
	}

	private static void fireAt(ServerWorld world, PlayerEntity shooter, Vec3d from, Vec3d target) {
		EnergyProjectileEntity projectile = new EnergyProjectileEntity(world, shooter, new ItemStack(Items.COBBLESTONE));
		projectile.setPosition(from.x, from.y, from.z);
		Vec3d velocity = target.subtract(from).normalize().multiply(1.5);
		projectile.setVelocity(velocity);
		projectile.setReturnsItem(false);
		world.spawnEntity(projectile);
	}

	/** 20 HP: a diamond sword (7 damage) needs exactly three hits; it drops a White Hole Shard. */
	@GameTest(maxTicks = 200)
	public void smallBlackHoleDiesToThreeDiamondSwordHits(TestContext context) {
		ServerWorld world = context.getWorld();
		SmallBlackHoleEntity hole = context.spawnEntity(ModEntities.SMALL_BLACK_HOLE, new BlockPos(3, 2, 3));
		PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
		ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
		player.setStackInHand(Hand.MAIN_HAND, sword);
		float swordDamage = (float) (1.0 + AmmoCategory.attackDamage(sword));
		context.assertEquals(7.0f, swordDamage, "diamond sword deals 7");
		context.assertEquals(20.0f, hole.getMaxHealth(), "small black hole has 20 HP");

		hole.damage(world, world.getDamageSources().playerAttack(player), swordDamage);
		context.assertTrue(hole.isAlive(), "alive after hit 1");
		context.waitAndRun(12, () -> {
			hole.damage(world, world.getDamageSources().playerAttack(player), swordDamage);
			context.assertTrue(hole.isAlive(), "alive after hit 2");
			context.waitAndRun(12, () -> {
				hole.damage(world, world.getDamageSources().playerAttack(player), swordDamage);
				context.assertFalse(hole.isAlive(), "dead after hit 3");
				context.waitAndRun(5, () -> {
					context.expectItemAt(ModItems.WHITE_HOLE_SHARD, new BlockPos(3, 2, 3), 3.0);
					context.complete();
				});
			});
		});
	}

	/** Feeding a shard tames the white hole (chance forced to 100% here); rebirth resets it to stage I with the same owner. */
	@GameTest(environment = "the_end_of_everything_test:whitehole", maxTicks = 100)
	public void whiteHoleTameAndRebirthReset(TestContext context) {
		WhiteHoleEntity whiteHole = context.spawnEntity(ModEntities.WHITE_HOLE, new BlockPos(3, 2, 3));
		PlayerEntity player = context.createMockPlayer(GameMode.SURVIVAL);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.WHITE_HOLE_SHARD, 3));
		double previous = ConfigManager.get().tameChance;
		ConfigManager.get().tameChance = 1.0;
		try {
			whiteHole.interact(player, Hand.MAIN_HAND);
		} finally {
			ConfigManager.get().tameChance = previous;
		}
		context.assertTrue(whiteHole.isTamed(), "tamed by a shard");
		context.assertEquals(player.getUuid(), whiteHole.getOwnerUuid(), "owner stored");
		context.assertEquals(2, player.getMainHandStack().getCount(), "one shard consumed");

		whiteHole.interact(player, Hand.MAIN_HAND);
		context.assertTrue(whiteHole.getGrowth().energy() > 0, "feeding adds energy");

		whiteHole.setStageDirect(6);
		context.assertEquals(6, whiteHole.getStage(), "stage VI");
		whiteHole.onRebirth();
		context.assertEquals(1, whiteHole.getStage(), "back to stage I");
		context.assertEquals(player.getUuid(), whiteHole.getOwnerUuid(), "still owned");
		context.assertTrue(whiteHole.isAlive(), "not removed");
		context.waitAndRun(5, () -> {
			context.assertTrue(whiteHole.isAlive(), "still alive later");
			whiteHole.discard();
			context.complete();
		});
	}
}

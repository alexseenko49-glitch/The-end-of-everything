package com.theendofeverything.anomalies;

import com.theendofeverything.data.EndState;
import com.theendofeverything.entities.SmallBlackHoleEntity;
import com.theendofeverything.entities.WhiteHoleEntity;
import com.theendofeverything.networking.DetectorPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Finds the nearest anomaly to a player within range (no world scan: tracked sets + state). */
public final class AnomalyLocator {
	private AnomalyLocator() {
	}

	public record Reading(AnomalyType type, Vec3d pos, double distance) {
		public DetectorPayload toPayload(boolean scan) {
			if (type == null) {
				return new DetectorPayload(-1, 0, 0, 0, -1, scan);
			}
			return new DetectorPayload(type.ordinal(), pos.x, pos.y, pos.z, (float) distance, scan);
		}
	}

	public static Reading nearest(ServerPlayerEntity player, double range) {
		ServerWorld world = player.getEntityWorld();
		Vec3d eye = player.getEntityPos();
		AnomalyType bestType = null;
		Vec3d bestPos = null;
		double best = range * range;
		EndState state = EndState.get(world.getServer());
		if (world == world.getServer().getOverworld()) {
			if (state.phase().hasBlackHole()) {
				double d = state.blackHolePos().squaredDistanceTo(eye);
				if (d <= best) {
					best = d;
					bestType = AnomalyType.BLACK_HOLE;
					bestPos = state.blackHolePos();
				}
			} else if (state.isSealPlaced() && !state.isWorldSaved()) {
				BlockPos seal = state.sealPos();
				Vec3d p = Vec3d.ofCenter(seal);
				double d = p.squaredDistanceTo(eye);
				if (d <= best && world.getBlockState(seal).isOf(com.theendofeverything.registry.ModBlocks.ANCIENT_SEAL)) {
					best = d;
					bestType = AnomalyType.ANCIENT_SEAL;
					bestPos = p;
				}
			}
		}
		for (SmallBlackHoleEntity small : AnomalyTracker.smallHoles()) {
			if (small.getEntityWorld() != world) {
				continue;
			}
			double d = small.squaredDistanceTo(eye);
			if (d < best) {
				best = d;
				bestType = AnomalyType.SMALL_BLACK_HOLE;
				bestPos = small.getEntityPos();
			}
		}
		for (WhiteHoleEntity white : AnomalyTracker.whiteHoles()) {
			if (white.getEntityWorld() != world) {
				continue;
			}
			double d = white.squaredDistanceTo(eye);
			if (d < best) {
				best = d;
				bestType = AnomalyType.WHITE_HOLE;
				bestPos = white.getEntityPos();
			}
		}
		if (bestType == null) {
			return new Reading(null, Vec3d.ZERO, -1);
		}
		return new Reading(bestType, bestPos, Math.sqrt(best));
	}

	/** Compass direction (8-way) translation key from a player to a target. */
	public static String directionKey(Vec3d from, Vec3d to) {
		double dx = to.x - from.x;
		double dz = to.z - from.z;
		double angle = Math.toDegrees(Math.atan2(dx, -dz));
		if (angle < 0) {
			angle += 360;
		}
		String[] names = {"north", "northeast", "east", "southeast", "south", "southwest", "west", "northwest"};
		return "direction.the_end_of_everything." + names[(int) Math.round(angle / 45.0) % 8];
	}
}

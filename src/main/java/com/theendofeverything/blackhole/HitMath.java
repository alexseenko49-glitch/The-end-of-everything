package com.theendofeverything.blackhole;

/** Pure geometry helpers (unit-tested). */
public final class HitMath {
	private HitMath() {
	}

	/**
	 * Whether the segment A→B passes within {@code radius} of point C (swept sphere test used for
	 * confirmed projectile hits on the event horizon, so fast projectiles cannot tunnel through).
	 */
	public static boolean segmentIntersectsSphere(double ax, double ay, double az, double bx, double by, double bz,
												  double cx, double cy, double cz, double radius) {
		double dx = bx - ax;
		double dy = by - ay;
		double dz = bz - az;
		double lenSq = dx * dx + dy * dy + dz * dz;
		double t = 0;
		if (lenSq > 1.0e-12) {
			t = ((cx - ax) * dx + (cy - ay) * dy + (cz - az) * dz) / lenSq;
			t = Math.max(0, Math.min(1, t));
		}
		double px = ax + dx * t - cx;
		double py = ay + dy * t - cy;
		double pz = az + dz * t - cz;
		return px * px + py * py + pz * pz <= radius * radius;
	}

	/**
	 * Gravity acceleration at a distance from the core: strongest near the event horizon,
	 * falling off quadratically to 10% at the edge of the pull radius, 0 beyond it.
	 */
	public static double pullAcceleration(double basePull, double distance, double pullRadius) {
		if (distance >= pullRadius || pullRadius <= 0) {
			return 0;
		}
		double falloff = 1.0 - distance / pullRadius;
		return basePull * (0.1 + 0.9 * falloff * falloff);
	}
}

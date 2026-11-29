package com.theendofeverything.client.render;

import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Quaternionf;

/**
 * Shared layered look of the main black hole: lensing halo, rotating accretion disk (texture per
 * stage) and the dark core. Sizes derive from the event horizon radius so what you see is what a
 * bow shot has to hit. Used by the entity renderer (near) and the far renderer (any distance).
 */
public final class BlackHoleVisual {
	private static final Identifier CORE = BillboardRenderer.texture("black_hole/core");
	private static final Identifier HALO = BillboardRenderer.texture("black_hole/lensing_halo");
	private static final Identifier[] DISKS = {
		BillboardRenderer.texture("black_hole/accretion_disk_1"),
		BillboardRenderer.texture("black_hole/accretion_disk_2"),
		BillboardRenderer.texture("black_hole/accretion_disk_3"),
		BillboardRenderer.texture("black_hole/accretion_disk_4"),
		BillboardRenderer.texture("black_hole/accretion_disk_5")
	};

	private BlackHoleVisual() {
	}

	/**
	 * @param coreRadius event horizon radius in blocks (already scaled for distance clamping)
	 * @param time       age in ticks for animation
	 * @param hpFraction 0..1, the core flickers as it weakens
	 */
	public static void render(MatrixStack matrices, OrderedRenderCommandQueue queue, Quaternionf camera, int stage, float coreRadius,
							  float time, float hpFraction, boolean absorbing) {
		int idx = Math.max(0, Math.min(4, stage - 1));
		float pulse = 1f + (float) Math.sin(time * 0.08f) * 0.04f;
		float diameter = coreRadius * 2f;
		// Lensing halo, slowly counter-rotating.
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.additive(HALO), camera, diameter * 4.2f * pulse, -time * 0.004f,
			BillboardRenderer.argb(0.75f, absorbing ? 0xE8F4FF : 0xFFFFFF));
		// Accretion disk: two layers rotating at different speeds for depth.
		Identifier disk = DISKS[idx];
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.additive(disk), camera, diameter * 3.2f, time * 0.02f,
			BillboardRenderer.argb(0.95f, 0xFFFFFF));
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.additive(disk), camera, diameter * 2.6f, -time * 0.031f + 1.3f,
			BillboardRenderer.argb(0.55f, 0xD8B8FF));
		// Core (alpha blended so it actually blots out the sky behind it).
		float flicker = hpFraction < 0.25f ? 0.85f + (float) Math.abs(Math.sin(time * 0.6f)) * 0.15f : 1f;
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.translucent(CORE), camera, diameter * 1.15f, time * 0.01f,
			BillboardRenderer.argb(flicker, 0xFFFFFF));
	}
}

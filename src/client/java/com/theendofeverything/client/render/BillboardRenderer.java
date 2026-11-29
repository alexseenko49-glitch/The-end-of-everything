package com.theendofeverything.client.render;

import com.theendofeverything.TheEndOfEverything;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

/**
 * Cheap camera-facing quads submitted through the 1.21.9+ render command queue. Glow layers use
 * the additive, full-bright energy-swirl pipeline; dark cores use translucent emissive blending.
 */
public final class BillboardRenderer {
	public static final int FULL_BRIGHT = 0xF000F0;
	private static final Map<Identifier, RenderLayer> ADDITIVE = new HashMap<>();
	private static final Map<Identifier, RenderLayer> TRANSLUCENT = new HashMap<>();

	private BillboardRenderer() {
	}

	public static Identifier texture(String path) {
		return TheEndOfEverything.id("textures/entity/" + path + ".png");
	}

	/** Additive emissive layer (accretion disks, coronas, halos, flashes). */
	public static RenderLayer additive(Identifier texture) {
		return ADDITIVE.computeIfAbsent(texture, t -> RenderLayers.energySwirl(t, 0f, 0f));
	}

	/** Alpha-blended emissive layer (the black core must darken what is behind it). */
	public static RenderLayer translucent(Identifier texture) {
		return TRANSLUCENT.computeIfAbsent(texture, t -> RenderLayers.entityTranslucentEmissive(t));
	}

	/**
	 * Submits one billboard centred at the current matrix origin.
	 *
	 * @param orientation camera orientation (billboarding)
	 * @param size        full edge length in blocks
	 * @param rotation    roll around the view axis, radians
	 * @param argb        vertex colour (alpha used for fading)
	 */
	public static void quad(MatrixStack matrices, OrderedRenderCommandQueue queue, RenderLayer layer, Quaternionf orientation,
							float size, float rotation, int argb) {
		matrices.push();
		matrices.multiply(orientation);
		if (rotation != 0f) {
			matrices.multiply(RotationAxis.POSITIVE_Z.rotation(rotation));
		}
		matrices.scale(size, size, size);
		queue.submitCustom(matrices, layer, (entry, consumer) -> {
			vertex(consumer, entry, -0.5f, -0.5f, 0f, 1f, argb);
			vertex(consumer, entry, 0.5f, -0.5f, 1f, 1f, argb);
			vertex(consumer, entry, 0.5f, 0.5f, 1f, 0f, argb);
			vertex(consumer, entry, -0.5f, 0.5f, 0f, 0f, argb);
		});
		matrices.pop();
	}

	private static void vertex(VertexConsumer consumer, MatrixStack.Entry entry, float x, float y, float u, float v, int argb) {
		consumer.vertex(entry, x, y, 0f)
			.color(argb)
			.texture(u, v)
			.overlay(OverlayTexture.DEFAULT_UV)
			.light(FULL_BRIGHT)
			.normal(entry, 0f, 1f, 0f);
	}

	public static int argb(float alpha, int rgb) {
		int a = Math.max(0, Math.min(255, Math.round(alpha * 255)));
		return (a << 24) | (rgb & 0xFFFFFF);
	}
}

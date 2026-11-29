package com.theendofeverything.client.hud;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.anomalies.AnomalyType;
import com.theendofeverything.client.networking.ClientAnomalyState;
import com.theendofeverything.networking.DetectorPayload;
import com.theendofeverything.registry.ModItems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;

/** While the Anomaly Detector is held: overlay dial with an arrow towards the nearest anomaly. */
public final class DetectorHud {
	private static final Identifier OVERLAY = TheEndOfEverything.id("textures/gui/detector_overlay.png");

	private DetectorHud() {
	}

	public static void render(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || client.options.hudHidden
			|| !(player.getMainHandStack().isOf(ModItems.ANOMALY_DETECTOR) || player.getOffHandStack().isOf(ModItems.ANOMALY_DETECTOR))) {
			return;
		}
		int w = context.getScaledWindowWidth();
		int h = context.getScaledWindowHeight();
		int x = w - 72;
		int y = h - 104;
		context.drawTexture(RenderPipelines.GUI_TEXTURED, OVERLAY, x, y, 0, 0, 64, 64, 64, 64);
		DetectorPayload reading = ClientAnomalyState.detector();
		AnomalyType type = ClientAnomalyState.detectorType();
		int cx = x + 32;
		int cy = y + 32;
		if (reading == null || type == null) {
			float t = (ClientAnomalyState.ticks() + tickCounter.getTickProgress(true)) * 0.2f;
			drawArrow(context, cx, cy, t, 0x60FFFFFF);
			context.drawCenteredTextWithShadow(client.textRenderer, Text.translatable("hud.the_end_of_everything.detector.no_signal"), cx, y + 66, 0xFF9E9E9E);
			return;
		}
		double dx = reading.x() - player.getX();
		double dz = reading.z() - player.getZ();
		float targetYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
		float relative = MathHelper.wrapDegrees(targetYaw - player.getYaw(tickCounter.getTickProgress(true)));
		int color = switch (type) {
			case BLACK_HOLE -> 0xFFB040FF;
			case SMALL_BLACK_HOLE -> 0xFFE070FF;
			case WHITE_HOLE -> 0xFFFFFFFF;
			case ANCIENT_SEAL -> 0xFFFFC040;
		};
		drawArrow(context, cx, cy, (float) Math.toRadians(relative), color);
		Text label = Text.translatable("hud.the_end_of_everything.detector.reading", Text.translatable(type.translationKey()), Math.round(reading.distance()));
		context.drawCenteredTextWithShadow(client.textRenderer, label, cx, y + 66, color);
	}

	private static void drawArrow(DrawContext context, int cx, int cy, float radians, int color) {
		Matrix3x2fStack matrices = context.getMatrices();
		matrices.pushMatrix();
		matrices.translate(cx, cy);
		matrices.rotate(radians);
		context.fill(-1, -20, 1, 6, color);
		context.fill(-3, -18, 3, -16, color);
		context.fill(-5, -16, 5, -14, color);
		context.fill(-2, 4, 2, 8, color & 0x80FFFFFF);
		matrices.popMatrix();
	}
}

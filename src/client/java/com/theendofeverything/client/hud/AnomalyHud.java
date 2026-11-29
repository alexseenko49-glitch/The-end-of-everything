package com.theendofeverything.client.hud;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.client.effects.ClientAnomalyEffects;
import com.theendofeverything.client.networking.ClientAnomalyState;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.networking.WorldStatePayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * HUD for the global event: a darkening/tint overlay and one-shot flashes (drawn beneath the
 * vanilla HUD), the subtle "ANOMALY IMMINENT" countdown and the black hole stage indicator.
 */
public final class AnomalyHud {
	public static final Identifier STAGE_ICONS = TheEndOfEverything.id("textures/gui/stage_icons.png");

	private AnomalyHud() {
	}

	/** Full-screen tint + flash (registered first, so it sits under the hotbar/chat). */
	public static void renderOverlay(DrawContext context, RenderTickCounter tickCounter) {
		float delta = tickCounter.getTickProgress(true);
		int w = context.getScaledWindowWidth();
		int h = context.getScaledWindowHeight();
		float tint = ClientAnomalyEffects.tint(delta);
		if (tint > 0.01f) {
			int alpha = (int) (tint * 0.28f * 255);
			context.fill(0, 0, w, h, (alpha << 24) | 0x14051F);
		}
		float flash = ClientAnomalyEffects.flashAlpha(delta);
		if (flash > 0.01f) {
			int alpha = (int) (Math.min(1f, flash) * 0.85f * 255);
			context.fill(0, 0, w, h, (alpha << 24) | (ClientAnomalyEffects.flashColor() & 0xFFFFFF));
		}
	}

	public static void renderStatus(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.options.hudHidden || client.player == null) {
			return;
		}
		WorldPhase phase = ClientAnomalyState.phase();
		int w = context.getScaledWindowWidth();
		if (phase == WorldPhase.COUNTDOWN) {
			int left = ClientAnomalyState.countdownLeft();
			int seconds = (left + 19) / 20;
			String time = String.format("%d:%02d", seconds / 60, seconds % 60);
			float pulse = 0.55f + 0.45f * (float) Math.abs(Math.sin((ClientAnomalyState.ticks() + tickCounter.getTickProgress(true)) * 0.1));
			int alpha = (int) (pulse * 255) << 24;
			Text text = Text.translatable("hud.the_end_of_everything.anomaly_imminent", time);
			context.drawCenteredTextWithShadow(client.textRenderer, text, w / 2, 6, alpha | 0xD05CFF);
		} else if (phase.hasBlackHole()) {
			WorldStatePayload s = ClientAnomalyState.state();
			if (s == null) {
				return;
			}
			int stage = Math.max(1, Math.min(5, s.stage()));
			int x = w - 20;
			int y = 4;
			context.drawTexture(RenderPipelines.GUI_TEXTURED, STAGE_ICONS, x, y, (stage - 1) * 16, 0, 16, 16, 96, 16);
			Text label = Text.translatable("hud.the_end_of_everything.stage", roman(stage));
			int tw = client.textRenderer.getWidth(label);
			context.drawTextWithShadow(client.textRenderer, label, x - tw - 4, y + 4, 0xFFC9A0FF);
			if (phase == WorldPhase.ABSORBING || phase == WorldPhase.COLLISION) {
				Text status = Text.translatable(phase.translationKey());
				int sw = client.textRenderer.getWidth(status);
				context.drawTextWithShadow(client.textRenderer, status, w - sw - 4, y + 20, 0xFFE8F4FF);
			}
		}
	}

	static String roman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			case 4 -> "IV";
			case 5 -> "V";
			default -> "VI";
		};
	}
}

package com.theendofeverything.client.hud;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.items.AmmoHelper;
import com.theendofeverything.items.WhiteHoleBowItem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.item.BowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Charge interface while drawing the White Hole Bow: bar fill, ammo icon and ammo name. */
public final class BowChargeHud {
	private static final Identifier BAR = TheEndOfEverything.id("textures/gui/bow_charge_bar.png");

	private BowChargeHud() {
	}

	public static void render(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity player = client.player;
		if (player == null || client.options.hudHidden || !player.isUsingItem()) {
			return;
		}
		ItemStack bow = player.getActiveItem();
		if (!(bow.getItem() instanceof WhiteHoleBowItem)) {
			return;
		}
		float progress = BowItem.getPullProgress(player.getItemUseTime());
		int w = context.getScaledWindowWidth();
		int h = context.getScaledWindowHeight();
		int x = w / 2 - 64;
		int y = h / 2 + 16;
		context.drawTexture(RenderPipelines.GUI_TEXTURED, BAR, x, y, 0, 0, 128, 8, 128, 16);
		int filled = Math.round(128 * progress);
		if (filled > 0) {
			context.drawTexture(RenderPipelines.GUI_TEXTURED, BAR, x, y, 0, 8, filled, 8, 128, 16);
		}
		ItemStack ammo = AmmoHelper.findAmmo(player, bow);
		Text name;
		if (ammo.isEmpty()) {
			name = Text.translatable("hud.the_end_of_everything.bow.creative_ammo");
		} else {
			context.drawItem(ammo, x - 20, y - 4);
			name = ammo.getName();
		}
		int color = progress >= 1f ? 0xFFFFFFFF : 0xFFB8E8FF;
		context.drawCenteredTextWithShadow(client.textRenderer, name, w / 2, y + 11, color);
		if (progress >= 1f) {
			context.drawTextWithShadow(client.textRenderer, Text.translatable("hud.the_end_of_everything.bow.full"), x + 132, y, 0xFFFFFFFF);
		}
	}
}

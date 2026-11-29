package com.theendofeverything.client.mixin;

import com.theendofeverything.client.effects.ClientAnomalyEffects;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.attribute.WorldEnvironmentAttributeAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds client-side environment attribute modifiers (1.21.11 environment attribute system) that
 * darken and tint the sky, fog, clouds and sky light towards deep violet while the catastrophe is
 * looming or active. Intensity comes from {@link ClientAnomalyEffects#tint()} and is 0 otherwise,
 * so the modifiers are a no-op in a calm world.
 */
@Mixin(ClientWorld.class)
public abstract class ClientWorldMixin {
	private static final int VOID_SKY = 0x14051F;
	private static final int VOID_FOG = 0x1E0A2C;

	@Inject(method = "addClientSideAttributes", at = @At("RETURN"))
	private void teoe$addAnomalyAttributes(WorldEnvironmentAttributeAccess.Builder builder, CallbackInfoReturnable<WorldEnvironmentAttributeAccess.Builder> cir) {
		WorldEnvironmentAttributeAccess.Builder b = cir.getReturnValue();
		b.timeBased(EnvironmentAttributes.SKY_COLOR_VISUAL, (color, time) -> lerpColor(ClientAnomalyEffects.tint(), color, VOID_SKY));
		b.timeBased(EnvironmentAttributes.FOG_COLOR_VISUAL, (color, time) -> lerpColor(ClientAnomalyEffects.tint(), color, VOID_FOG));
		b.timeBased(EnvironmentAttributes.CLOUD_COLOR_VISUAL, (color, time) -> {
			float t = ClientAnomalyEffects.tint();
			return t <= 0.001f ? color : ColorHelper.lerp(t * 0.8f, color, 0xFF2A1238);
		});
		b.timeBased(EnvironmentAttributes.SKY_LIGHT_FACTOR_VISUAL, (factor, time) -> factor * (1.0f - ClientAnomalyEffects.tint() * 0.65f));
		b.timeBased(EnvironmentAttributes.SKY_LIGHT_COLOR_VISUAL, (color, time) -> lerpColor(ClientAnomalyEffects.tint() * 0.6f, color, 0xB27DFF));
		b.timeBased(EnvironmentAttributes.FOG_END_DISTANCE_VISUAL, (end, time) -> {
			float t = ClientAnomalyEffects.tint();
			return t <= 0.001f ? end : end * (1.0f - t * 0.55f);
		});
		b.timeBased(EnvironmentAttributes.STAR_BRIGHTNESS_VISUAL, (brightness, time) -> Math.min(1.0f, brightness + ClientAnomalyEffects.tint() * 0.6f));
	}

	private static int lerpColor(float t, int from, int to) {
		if (t <= 0.001f) {
			return from;
		}
		return ColorHelper.lerp(Math.min(1f, t), from, 0xFF000000 | to) & 0xFFFFFF | (from & 0xFF000000);
	}
}

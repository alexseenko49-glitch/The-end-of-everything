package com.theendofeverything.client.mixin;

import com.theendofeverything.client.effects.ClientAnomalyEffects;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Screen distortion: a slow roll wobble during the countdown / near the black hole, a jittery
 * camera shake scaled by proximity and impulses (stage up, bow hits, rebirth), and a subtle FOV
 * "breathing" pulse. Injected next to the vanilla hurt-tilt so it affects the world projection.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	@Shadow
	@Final
	private MinecraftClient client;

	@Inject(method = "tiltViewWhenHurt", at = @At("HEAD"))
	private void teoe$distort(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
		if (client.world == null) {
			return;
		}
		float time = client.world.getTime() + tickProgress;
		float wobble = ClientAnomalyEffects.wobbleDegrees(time);
		float shake = ClientAnomalyEffects.shake();
		if (wobble == 0 && shake <= 0.001f) {
			return;
		}
		float jitterX = (float) (Math.sin(time * 1.7) + Math.sin(time * 3.1) * 0.5) * shake * 0.5f;
		float jitterY = (float) (Math.cos(time * 2.3) + Math.sin(time * 4.3) * 0.5) * shake * 0.5f;
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(wobble + jitterX * 0.6f));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(jitterY));
	}

	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void teoe$fovPulse(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
		if (!changingFov || client.world == null) {
			return;
		}
		float tint = ClientAnomalyEffects.tint(tickProgress);
		if (tint <= 0.05f) {
			return;
		}
		float time = client.world.getTime() + tickProgress;
		float pulse = (float) Math.sin(time * 0.05) * tint * 0.025f;
		cir.setReturnValue(cir.getReturnValue() * (1.0f + pulse));
	}
}

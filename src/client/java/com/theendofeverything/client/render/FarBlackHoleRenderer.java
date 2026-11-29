package com.theendofeverything.client.render;

import com.theendofeverything.client.effects.ClientAnomalyEffects;
import com.theendofeverything.client.networking.ClientAnomalyState;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.entities.BlackHoleEntity;
import com.theendofeverything.networking.WorldStatePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

/**
 * Long-range rendering of the main black hole from the synced {@code WorldStatePayload}, so it is
 * visible up to {@code blackHoleRenderDistance} (default 4096) blocks — far beyond entity tracking.
 *
 * <p>Anything farther than a "safe" distance (half the view distance, inside the fog start and the
 * far plane) is drawn at that safe distance along the same view ray and scaled down by the same
 * factor, which preserves its apparent angular size exactly. Very far away a minimum apparent
 * size keeps the stage V devourer looming on the horizon. Also draws the rebirth collision flash.</p>
 */
public final class FarBlackHoleRenderer {
	private static final Identifier FLASH = BillboardRenderer.texture("collision_flash");
	private static BlackHoleEntity loaded;

	private FarBlackHoleRenderer() {
	}

	public static void init() {
		ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof BlackHoleEntity bh) {
				loaded = bh;
			}
		});
		ClientEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
			if (entity == loaded) {
				loaded = null;
			}
		});
		WorldRenderEvents.BEFORE_ENTITIES.register(FarBlackHoleRenderer::render);
	}

	/** Distance up to which drawing at the true position is safe from fog and far-plane clipping. */
	public static double safeDistance() {
		MinecraftClient client = MinecraftClient.getInstance();
		return Math.max(48.0, client.options.getClampedViewDistance() * 16 * 0.5);
	}

	/** True when the entity renderer is responsible (entity loaded and camera close). */
	public static boolean isNear(double squaredDistance) {
		double safe = safeDistance();
		return loaded != null && !loaded.isRemoved() && squaredDistance < safe * safe;
	}

	private static void render(WorldRenderContext context) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.world == null) {
			return;
		}
		Camera camera = client.gameRenderer.getCamera();
		Vec3d cam = camera.getCameraPos();
		Quaternionf orientation = new Quaternionf(camera.getRotation());
		float tickDelta = client.getRenderTickCounter().getTickProgress(true);
		float time = client.world.getTime() + tickDelta;
		MatrixStack matrices = context.matrices();
		double safe = safeDistance();

		if (ClientAnomalyState.blackHoleVisible()) {
			WorldStatePayload s = ClientAnomalyState.state();
			Vec3d rel = new Vec3d(s.x(), s.y(), s.z()).subtract(cam);
			double dist = rel.length();
			if (dist <= ConfigManager.get().blackHoleRenderDistance && !isNear(dist * dist)) {
				float coreRadius = s.coreRadius();
				if (dist > 300) {
					// Late stages loom over the horizon: minimum apparent size grows with distance.
					float boost = s.stage() >= 5 ? 0.05f : s.stage() == 4 ? 0.03f : 0.01f;
					coreRadius = (float) Math.max(coreRadius, dist * boost);
				}
				double scale = dist > safe ? safe / dist : 1.0;
				Vec3d drawPos = rel.multiply(scale);
				matrices.push();
				matrices.translate(drawPos.x, drawPos.y, drawPos.z);
				BlackHoleVisual.render(matrices, context.commandQueue(), orientation, s.stage(), (float) (coreRadius * scale), time,
					s.hp() / (float) Math.max(1, s.maxHp()), s.absorbing());
				matrices.pop();
			}
		}

		Vec3d flashPos = ClientAnomalyEffects.rebirthPos();
		if (flashPos != null) {
			float progress = ClientAnomalyEffects.rebirthProgress(tickDelta);
			Vec3d rel = flashPos.subtract(cam);
			double dist = rel.length();
			double scale = dist > safe ? safe / dist : 1.0;
			Vec3d drawPos = rel.multiply(scale);
			float size = (float) ((20 + progress * 260) * scale);
			matrices.push();
			matrices.translate(drawPos.x, drawPos.y, drawPos.z);
			BillboardRenderer.quad(matrices, context.commandQueue(), BillboardRenderer.additive(FLASH), orientation, size, time * 0.01f,
				BillboardRenderer.argb(1f - progress, 0xFFFFFF));
			BillboardRenderer.quad(matrices, context.commandQueue(), BillboardRenderer.additive(FLASH), orientation, size * 0.45f, -time * 0.02f,
				BillboardRenderer.argb((1f - progress) * 0.8f, 0xCCE6FF));
			matrices.pop();
		}
	}
}

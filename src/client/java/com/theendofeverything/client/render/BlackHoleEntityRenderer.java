package com.theendofeverything.client.render;

import com.theendofeverything.client.networking.ClientAnomalyState;
import com.theendofeverything.entities.BlackHoleEntity;
import com.theendofeverything.networking.WorldStatePayload;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;

/**
 * Near-range renderer of the black hole entity. It only draws while the camera is close enough
 * that the billboards sit well inside the fog start ({@link FarBlackHoleRenderer#isNear}); beyond
 * that the far renderer takes over with distance clamping, so there is never a double image.
 */
public class BlackHoleEntityRenderer extends EntityRenderer<BlackHoleEntity, BlackHoleEntityRenderer.State> {
	public BlackHoleEntityRenderer(EntityRendererFactory.Context context) {
		super(context);
	}

	public static class State extends EntityRenderState {
		public int stage = 1;
		public float coreRadius = 1.5f;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public boolean shouldRender(BlackHoleEntity entity, Frustum frustum, double x, double y, double z) {
		return true;
	}

	@Override
	public void updateRenderState(BlackHoleEntity entity, State state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.stage = entity.getStage().level();
		state.coreRadius = (float) entity.getStage().coreRadius();
	}

	@Override
	public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
		if (!FarBlackHoleRenderer.isNear(state.squaredDistanceToCamera)) {
			return;
		}
		WorldStatePayload synced = ClientAnomalyState.state();
		float hp = synced == null ? 1f : synced.hp() / (float) Math.max(1, synced.maxHp());
		boolean absorbing = synced != null && synced.absorbing();
		matrices.push();
		matrices.translate(0, 0.5, 0);
		BlackHoleVisual.render(matrices, queue, camera.orientation, state.stage, state.coreRadius, state.age, hp, absorbing);
		matrices.pop();
		super.render(state, matrices, queue, camera);
	}
}

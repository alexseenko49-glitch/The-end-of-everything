package com.theendofeverything.client.render;

import com.theendofeverything.entities.WhiteHoleEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** White hole: bright core inside a stage-specific rotating corona; size grows with the stage. */
public class WhiteHoleRenderer extends EntityRenderer<WhiteHoleEntity, WhiteHoleRenderer.State> {
	private static final Identifier CORE = BillboardRenderer.texture("white_hole/core");
	private static final Identifier[] CORONAS = {
		BillboardRenderer.texture("white_hole/corona_1"),
		BillboardRenderer.texture("white_hole/corona_2"),
		BillboardRenderer.texture("white_hole/corona_3"),
		BillboardRenderer.texture("white_hole/corona_4"),
		BillboardRenderer.texture("white_hole/corona_5"),
		BillboardRenderer.texture("white_hole/corona_6")
	};

	public WhiteHoleRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.shadowRadius = 0f;
	}

	public static class State extends EntityRenderState {
		public int stage = 1;
		public float scale = 1f;
		public int mode;
		public boolean tamed;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void updateRenderState(WhiteHoleEntity entity, State state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.stage = entity.getStage();
		state.scale = entity.getVisualScale();
		state.mode = entity.getMode();
		state.tamed = entity.isTamed();
	}

	@Override
	public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
		int idx = Math.max(0, Math.min(5, state.stage - 1));
		float base = state.scale * 1.4f;
		float pulse = 1f + (float) Math.sin(state.age * (state.mode == WhiteHoleEntity.MODE_ABSORBING ? 0.4f : 0.1f)) * 0.06f;
		matrices.push();
		matrices.translate(0, state.height * 0.5, 0);
		int tint = state.tamed ? 0xFFFFFF : 0xE0E8FF;
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.additive(CORONAS[idx]), camera.orientation, base * 2.6f * pulse, state.age * 0.03f,
			BillboardRenderer.argb(0.9f, tint));
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.additive(CORONAS[idx]), camera.orientation, base * 2.0f, -state.age * 0.045f,
			BillboardRenderer.argb(0.5f, 0xBFE6FF));
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.additive(CORE), camera.orientation, base * pulse, 0f,
			BillboardRenderer.argb(1f, 0xFFFFFF));
		matrices.pop();
		super.render(state, matrices, queue, camera);
	}
}

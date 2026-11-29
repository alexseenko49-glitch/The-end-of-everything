package com.theendofeverything.client.render;

import com.theendofeverything.entities.SmallBlackHoleEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Small black hole: pulsing dark billboard with an additive purple rim; shrinks while collapsing. */
public class SmallBlackHoleRenderer extends EntityRenderer<SmallBlackHoleEntity, SmallBlackHoleRenderer.State> {
	private static final Identifier TEXTURE = BillboardRenderer.texture("small_black_hole");

	public SmallBlackHoleRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.shadowRadius = 0f;
	}

	public static class State extends EntityRenderState {
		public float collapse;
		public float hurt;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void updateRenderState(SmallBlackHoleEntity entity, State state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.collapse = entity.getCollapseProgress();
		state.hurt = entity.hurtTime > 0 ? (entity.hurtTime - tickProgress) / 10f : 0f;
		if (entity.isDead()) {
			state.collapse = Math.max(state.collapse, Math.min(1f, (entity.deathTime + tickProgress) / 20f));
		}
	}

	@Override
	public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
		float size = (1.6f + (float) Math.sin(state.age * 0.15f) * 0.1f) * (1f - state.collapse * 0.9f);
		matrices.push();
		matrices.translate(0, state.height * 0.5, 0);
		int rim = state.hurt > 0 ? 0xFF8080 : 0xC080FF;
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.additive(TEXTURE), camera.orientation, size * 1.6f, state.age * 0.05f,
			BillboardRenderer.argb(0.7f, rim));
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.translucent(TEXTURE), camera.orientation, size, -state.age * 0.08f,
			BillboardRenderer.argb(1f, 0xFFFFFF));
		matrices.pop();
		super.render(state, matrices, queue, camera);
	}
}

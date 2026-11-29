package com.theendofeverything.client.render;

import com.theendofeverything.entities.EnergyProjectileEntity;
import com.theendofeverything.items.AmmoCategory;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;

/**
 * Energy projectile: the ammo item's own model spinning inside a glowing, category-tinted energy
 * billboard (blocks purple and larger, weapons cyan, food green, armor gold, others white).
 */
public class EnergyProjectileRenderer extends EntityRenderer<EnergyProjectileEntity, EnergyProjectileRenderer.State> {
	private static final Identifier TEXTURE = BillboardRenderer.texture("energy_projectile");
	private final ItemModelManager itemModelManager;

	public EnergyProjectileRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.itemModelManager = context.getItemModelManager();
		this.shadowRadius = 0f;
	}

	public static class State extends EntityRenderState {
		public final ItemRenderState item = new ItemRenderState();
		public AmmoCategory category = AmmoCategory.OTHER;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void updateRenderState(EnergyProjectileEntity entity, State state, float tickProgress) {
		super.updateRenderState(entity, state, tickProgress);
		state.category = AmmoCategory.of(entity.getStack());
		this.itemModelManager.updateForNonLivingEntity(state.item, entity.getStack(), ItemDisplayContext.GROUND, entity);
	}

	@Override
	public void render(State state, MatrixStack matrices, OrderedRenderCommandQueue queue, CameraRenderState camera) {
		float glow = state.category == AmmoCategory.BLOCK ? 1.5f : 1.1f;
		matrices.push();
		matrices.translate(0, state.height * 0.5, 0);
		BillboardRenderer.quad(matrices, queue, BillboardRenderer.additive(TEXTURE), camera.orientation, glow, state.age * 0.3f,
			BillboardRenderer.argb(0.95f, state.category.color()));
		matrices.push();
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(state.age * 25f));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(state.age * 13f));
		matrices.translate(0, -0.12, 0);
		matrices.scale(0.65f, 0.65f, 0.65f);
		state.item.render(matrices, queue, BillboardRenderer.FULL_BRIGHT, OverlayTexture.DEFAULT_UV, state.outlineColor);
		matrices.pop();
		matrices.pop();
		super.render(state, matrices, queue, camera);
	}
}

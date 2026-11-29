package com.theendofeverything.client;

import com.theendofeverything.TheEndOfEverything;
import com.theendofeverything.client.effects.ClientAnomalyEffects;
import com.theendofeverything.client.hud.AnomalyHud;
import com.theendofeverything.client.hud.BowChargeHud;
import com.theendofeverything.client.hud.DetectorHud;
import com.theendofeverything.client.networking.ClientNetworking;
import com.theendofeverything.client.particle.ModParticleFactories;
import com.theendofeverything.client.render.BlackHoleEntityRenderer;
import com.theendofeverything.client.render.EnergyProjectileRenderer;
import com.theendofeverything.client.render.FarBlackHoleRenderer;
import com.theendofeverything.client.render.SmallBlackHoleRenderer;
import com.theendofeverything.client.render.WhiteHoleRenderer;
import com.theendofeverything.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;

/**
 * Client entrypoint: renderers, particle factories, HUD elements, payload receivers and the
 * per-tick ambient effects. No gameplay logic lives here.
 */
public class TheEndOfEverythingClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.BLACK_HOLE, BlackHoleEntityRenderer::new);
		EntityRendererRegistry.register(ModEntities.SMALL_BLACK_HOLE, SmallBlackHoleRenderer::new);
		EntityRendererRegistry.register(ModEntities.WHITE_HOLE, WhiteHoleRenderer::new);
		EntityRendererRegistry.register(ModEntities.ENERGY_PROJECTILE, EnergyProjectileRenderer::new);
		EntityRendererRegistry.register(ModEntities.COSMIC_FRAGMENT, context -> new FlyingItemEntityRenderer<>(context, 1.6f, true));

		ModParticleFactories.init();
		ClientNetworking.init();
		FarBlackHoleRenderer.init();

		HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, TheEndOfEverything.id("anomaly_overlay"), AnomalyHud::renderOverlay);
		HudElementRegistry.attachElementAfter(VanillaHudElements.BOSS_BAR, TheEndOfEverything.id("anomaly_status"), AnomalyHud::renderStatus);
		HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, TheEndOfEverything.id("bow_charge"), BowChargeHud::render);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, TheEndOfEverything.id("detector"), DetectorHud::render);

		ClientTickEvents.END_CLIENT_TICK.register(ClientAnomalyEffects::tick);
	}
}

package com.theendofeverything.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.theendofeverything.anomalies.AnomalyTracker;
import com.theendofeverything.anomalies.SmallBlackHoleSpawner;
import com.theendofeverything.blackhole.BlackHoleManager;
import com.theendofeverything.blackhole.BlackHoleStage;
import com.theendofeverything.config.ConfigManager;
import com.theendofeverything.data.EndState;
import com.theendofeverything.data.WorldPhase;
import com.theendofeverything.entities.SmallBlackHoleEntity;
import com.theendofeverything.entities.WhiteHoleEntity;
import com.theendofeverything.events.CosmicEventManager;
import com.theendofeverything.events.CosmicEventType;
import com.theendofeverything.world.CatastropheManager;
import com.theendofeverything.world.SealManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** {@code /teoe} admin & testing commands (permission level 2). */
public final class TeoeCommand {
	private TeoeCommand() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			register(dispatcher);
			registerStageShortcut(dispatcher);
		});
	}

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(CommandManager.literal("teoe")
			.requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
			.then(CommandManager.literal("status").executes(TeoeCommand::status))
			.then(CommandManager.literal("seal").executes(ctx -> {
				EndState state = EndState.get(ctx.getSource().getServer());
				BlockPos pos = SealManager.placeSeal(ctx.getSource().getServer(), state);
				ctx.getSource().sendFeedback(() -> Text.translatable("command.the_end_of_everything.seal", pos.getX(), pos.getY(), pos.getZ()), true);
				return 1;
			}))
			.then(CommandManager.literal("start").executes(ctx -> {
				boolean ok = CatastropheManager.startCountdown(ctx.getSource().getServer(), Text.translatable("message.the_end_of_everything.seal_broken"));
				return feedback(ctx, ok, "command.the_end_of_everything.start");
			}))
			.then(CommandManager.literal("skip").executes(ctx -> feedback(ctx, CatastropheManager.skipCountdown(ctx.getSource().getServer()), "command.the_end_of_everything.skip")))
			.then(CommandManager.literal("stage").then(stageArgument()))
			.then(CommandManager.literal("hp").then(CommandManager.argument("hp", IntegerArgumentType.integer(0, 10000)).executes(ctx -> {
				MinecraftServer server = ctx.getSource().getServer();
				if (!EndState.get(server).phase().hasBlackHole()) {
					return feedback(ctx, false, "command.the_end_of_everything.hp");
				}
				CatastropheManager.setBlackHoleHp(server, IntegerArgumentType.getInteger(ctx, "hp"), ctx.getSource().getDisplayName());
				return feedback(ctx, true, "command.the_end_of_everything.hp");
			})))
			.then(CommandManager.literal("spawnsmall").executes(ctx -> {
				ServerCommandSource source = ctx.getSource();
				Vec3d p = source.getPosition();
				Vec3d look = source.getEntity() != null ? source.getEntity().getRotationVector() : new Vec3d(1, 0, 0);
				BlockPos pos = BlockPos.ofFloored(p.add(look.x * 4, 1.5, look.z * 4));
				SmallBlackHoleEntity hole = SmallBlackHoleSpawner.spawnAt(source.getWorld(), pos);
				return feedback(ctx, hole != null, "command.the_end_of_everything.spawnsmall");
			}))
			.then(CommandManager.literal("event").then(CommandManager.argument("type", IntegerArgumentType.integer(0, CosmicEventType.values().length - 1)).executes(ctx -> {
				MinecraftServer server = ctx.getSource().getServer();
				CosmicEventManager.trigger(server, EndState.get(server), CosmicEventType.values()[IntegerArgumentType.getInteger(ctx, "type")]);
				return feedback(ctx, true, "command.the_end_of_everything.event");
			})))
			.then(CommandManager.literal("whitehole").then(CommandManager.literal("stage")
				.then(CommandManager.argument("stage", IntegerArgumentType.integer(1, 6))
					.executes(ctx -> whiteHoleStage(ctx, null))
					.then(CommandManager.argument("target", EntityArgumentType.entity())
						.executes(ctx -> whiteHoleStage(ctx, EntityArgumentType.getEntity(ctx, "target")))))))
			.then(CommandManager.literal("reset").executes(ctx -> {
				CatastropheManager.reset(ctx.getSource().getServer());
				return feedback(ctx, true, "command.the_end_of_everything.reset");
			}))
			.then(CommandManager.literal("reload").executes(ctx -> {
				ConfigManager.load(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("the_end_of_everything.json"));
				return feedback(ctx, true, "command.the_end_of_everything.reload");
			})));
	}

	/**
	 * {@code /stage <stage>} — shortcut for {@code /teoe stage}. Accepts Roman numerals ({@code /stage IV}),
	 * numbers ({@code /stage 4}) or stage names ({@code /stage apocalypse}). If no black hole exists yet
	 * (dormant world, running countdown or saved world) it is formed first at the seal location.
	 */
	private static void registerStageShortcut(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(CommandManager.literal("stage")
			.requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
			.then(stageArgument()));
	}

	private static RequiredArgumentBuilder<ServerCommandSource, String> stageArgument() {
		return CommandManager.argument("stage", StringArgumentType.word())
			.suggests((ctx, builder) -> {
				for (BlackHoleStage stage : BlackHoleStage.values()) {
					builder.suggest(stage.roman(), Text.translatable(stage.translationKey()));
				}
				return builder.buildFuture();
			})
			.executes(TeoeCommand::setStage);
	}

	private static int setStage(CommandContext<ServerCommandSource> ctx) {
		String input = StringArgumentType.getString(ctx, "stage");
		BlackHoleStage stage = BlackHoleStage.parse(input).orElse(null);
		if (stage == null) {
			ctx.getSource().sendError(Text.translatable("command.the_end_of_everything.stage.invalid", input));
			return 0;
		}
		MinecraftServer server = ctx.getSource().getServer();
		if (!EndState.get(server).phase().hasBlackHole()) {
			CatastropheManager.skipCountdown(server);
		}
		if (!CatastropheManager.setStage(server, stage.level())) {
			ctx.getSource().sendError(Text.translatable("command.the_end_of_everything.stage.failed"));
			return 0;
		}
		ctx.getSource().sendFeedback(() -> Text.translatable("command.the_end_of_everything.stage.set",
			stage.roman(), Text.translatable(stage.translationKey())), true);
		return stage.level();
	}

	private static int feedback(CommandContext<ServerCommandSource> ctx, boolean ok, String key) {
		if (ok) {
			ctx.getSource().sendFeedback(() -> Text.translatable(key + ".success"), true);
			return 1;
		}
		ctx.getSource().sendError(Text.translatable(key + ".failed"));
		return 0;
	}

	private static int status(CommandContext<ServerCommandSource> ctx) {
		MinecraftServer server = ctx.getSource().getServer();
		EndState state = EndState.get(server);
		WorldPhase phase = state.phase();
		BlockPos seal = state.sealPos();
		ctx.getSource().sendFeedback(() -> Text.translatable("command.the_end_of_everything.status.phase", Text.translatable(phase.translationKey())), false);
		ctx.getSource().sendFeedback(() -> Text.translatable("command.the_end_of_everything.status.seal",
			state.isSealPlaced() ? seal.getX() + " " + seal.getY() + " " + seal.getZ() : "-"), false);
		if (phase == WorldPhase.COUNTDOWN) {
			ctx.getSource().sendFeedback(() -> Text.translatable("command.the_end_of_everything.status.countdown", state.countdownTicksLeft() / 20), false);
		}
		if (phase.hasBlackHole()) {
			Vec3d p = state.blackHolePos();
			ctx.getSource().sendFeedback(() -> Text.translatable("command.the_end_of_everything.status.black_hole",
				state.stage().roman(), Text.translatable(state.stage().translationKey()), state.health().hp(), state.health().max(),
				String.format("%.1f %.1f %.1f", p.x, p.y, p.z), BlackHoleManager.queueSize(), (int) BlackHoleManager.shellRadius()), false);
		}
		ctx.getSource().sendFeedback(() -> Text.translatable("command.the_end_of_everything.status.anomalies",
			AnomalyTracker.smallHoles().size(), AnomalyTracker.whiteHoles().size(), state.rebirthCount()), false);
		return 1;
	}

	private static int whiteHoleStage(CommandContext<ServerCommandSource> ctx, Entity target) throws CommandSyntaxException {
		int stage = IntegerArgumentType.getInteger(ctx, "stage");
		WhiteHoleEntity whiteHole = target instanceof WhiteHoleEntity wh ? wh : null;
		if (whiteHole == null && target == null) {
			ServerCommandSource source = ctx.getSource();
			ServerPlayerEntity player = source.getPlayer();
			double best = 64 * 64;
			for (WhiteHoleEntity candidate : AnomalyTracker.whiteHoles()) {
				if (candidate.getEntityWorld() != source.getWorld()) {
					continue;
				}
				double d = candidate.squaredDistanceTo(source.getPosition());
				boolean mine = player != null && candidate.isOwner(player);
				if (mine) {
					d *= 0.25;
				}
				if (d < best) {
					best = d;
					whiteHole = candidate;
				}
			}
		}
		if (whiteHole == null) {
			return feedback(ctx, false, "command.the_end_of_everything.whitehole");
		}
		whiteHole.setStageDirect(stage);
		return feedback(ctx, true, "command.the_end_of_everything.whitehole");
	}
}

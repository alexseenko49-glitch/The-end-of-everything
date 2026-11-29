package com.theendofeverything.data;

import com.mojang.serialization.Codec;
import com.theendofeverything.blackhole.BlackHoleHealth;
import com.theendofeverything.blackhole.BlackHoleStage;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.PersistentState;
import net.minecraft.world.PersistentStateType;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * World-global persistent data of the mod, stored in the overworld's
 * {@code data/the_end_of_everything.dat}. Holds the catastrophe phase machine, seal,
 * countdown, main black hole (position, stage, progress, HP), the white hole that is
 * colliding with it, rebirth statistics and per-player journal discoveries.
 *
 * <p>Serialized through a {@link NbtCompound} codec so that adding fields stays
 * backwards compatible (missing keys fall back to defaults).</p>
 */
public final class EndState extends PersistentState {
	public static final Codec<EndState> CODEC = NbtCompound.CODEC.xmap(EndState::fromNbt, EndState::toNbt);
	public static final PersistentStateType<EndState> TYPE = new PersistentStateType<>("the_end_of_everything", EndState::new, CODEC, null);

	private final PhaseMachine machine = new PhaseMachine(WorldPhase.DORMANT);
	private boolean sealPlaced;
	private BlockPos sealPos = BlockPos.ORIGIN;
	private int countdownTicksLeft;
	private int countdownTotal;

	private UUID blackHoleUuid;
	private Vec3d blackHolePos = Vec3d.ZERO;
	private BlackHoleStage stage = BlackHoleStage.AWAKENING;
	private int stageTicks;
	private BlackHoleHealth health = new BlackHoleHealth(BlackHoleHealth.DEFAULT_MAX);
	private UUID collidingWhiteHole;
	private boolean worldSaved;
	private int rebirthCount;
	private String lastSaviour = "";

	private final Map<UUID, Set<JournalEntry>> discoveries = new HashMap<>();

	public EndState() {
	}

	public static EndState get(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE);
	}

	// ---------------------------------------------------------------- phase
	public WorldPhase phase() {
		return machine.phase();
	}

	/** Guarded transition; marks dirty on change. */
	public boolean transition(WorldPhase next) {
		boolean changed = machine.transition(next);
		if (changed) {
			markDirty();
		}
		return changed;
	}

	public void forcePhase(WorldPhase phase) {
		machine.force(phase);
		markDirty();
	}

	// ---------------------------------------------------------------- seal
	public boolean isSealPlaced() {
		return sealPlaced;
	}

	public BlockPos sealPos() {
		return sealPos;
	}

	public void setSeal(BlockPos pos) {
		sealPlaced = true;
		sealPos = pos.toImmutable();
		markDirty();
	}

	// ---------------------------------------------------------------- countdown
	public int countdownTicksLeft() {
		return countdownTicksLeft;
	}

	public int countdownTotal() {
		return countdownTotal;
	}

	public void startCountdown(int ticks) {
		countdownTotal = ticks;
		countdownTicksLeft = ticks;
		markDirty();
	}

	public void setCountdownTicksLeft(int ticks) {
		countdownTicksLeft = Math.max(0, ticks);
		markDirty();
	}

	// ---------------------------------------------------------------- black hole
	public UUID blackHoleUuid() {
		return blackHoleUuid;
	}

	public void setBlackHoleUuid(UUID uuid) {
		blackHoleUuid = uuid;
		markDirty();
	}

	public Vec3d blackHolePos() {
		return blackHolePos;
	}

	public void setBlackHolePos(Vec3d pos) {
		blackHolePos = pos;
		markDirty();
	}

	public BlackHoleStage stage() {
		return stage;
	}

	public void setStage(BlackHoleStage stage) {
		this.stage = stage;
		this.stageTicks = 0;
		markDirty();
	}

	public int stageTicks() {
		return stageTicks;
	}

	public void setStageTicks(int ticks) {
		stageTicks = Math.max(0, ticks);
		markDirty();
	}

	public BlackHoleHealth health() {
		return health;
	}

	public void resetHealth(int max) {
		health = new BlackHoleHealth(max);
		markDirty();
	}

	public UUID collidingWhiteHole() {
		return collidingWhiteHole;
	}

	public void setCollidingWhiteHole(UUID uuid) {
		collidingWhiteHole = uuid;
		markDirty();
	}

	public boolean isWorldSaved() {
		return worldSaved;
	}

	public void markSaved(String saviour) {
		worldSaved = true;
		rebirthCount++;
		lastSaviour = saviour == null ? "" : saviour;
		markDirty();
	}

	public int rebirthCount() {
		return rebirthCount;
	}

	public String lastSaviour() {
		return lastSaviour;
	}

	/** Clears the black hole fields (after rebirth or reset). */
	public void clearBlackHole() {
		blackHoleUuid = null;
		collidingWhiteHole = null;
		stage = BlackHoleStage.AWAKENING;
		stageTicks = 0;
		markDirty();
	}

	/** Full administrative reset to a fresh DORMANT world (seal flag kept so it can be re-placed explicitly). */
	public void resetAll() {
		machine.force(WorldPhase.DORMANT);
		countdownTicksLeft = 0;
		countdownTotal = 0;
		clearBlackHole();
		health = new BlackHoleHealth(health.max());
		worldSaved = false;
		markDirty();
	}

	// ---------------------------------------------------------------- journal
	public Set<JournalEntry> discoveries(UUID player) {
		return discoveries.computeIfAbsent(player, k -> EnumSet.noneOf(JournalEntry.class));
	}

	/** @return true if newly unlocked */
	public boolean unlock(UUID player, JournalEntry entry) {
		boolean added = discoveries(player).add(entry);
		if (added) {
			markDirty();
		}
		return added;
	}

	// ---------------------------------------------------------------- serialization
	private NbtCompound toNbt() {
		NbtCompound nbt = new NbtCompound();
		nbt.putString("phase", phase().name());
		nbt.putBoolean("seal_placed", sealPlaced);
		nbt.putLong("seal_pos", sealPos.asLong());
		nbt.putInt("countdown_left", countdownTicksLeft);
		nbt.putInt("countdown_total", countdownTotal);
		if (blackHoleUuid != null) {
			nbt.putString("black_hole_uuid", blackHoleUuid.toString());
		}
		nbt.putDouble("bh_x", blackHolePos.x);
		nbt.putDouble("bh_y", blackHolePos.y);
		nbt.putDouble("bh_z", blackHolePos.z);
		nbt.putInt("stage", stage.level());
		nbt.putInt("stage_ticks", stageTicks);
		nbt.putInt("hp", health.hp());
		nbt.putInt("hp_max", health.max());
		nbt.putBoolean("defeated", health.isDefeated());
		if (collidingWhiteHole != null) {
			nbt.putString("colliding_white_hole", collidingWhiteHole.toString());
		}
		nbt.putBoolean("world_saved", worldSaved);
		nbt.putInt("rebirth_count", rebirthCount);
		nbt.putString("last_saviour", lastSaviour);
		NbtCompound journal = new NbtCompound();
		for (Map.Entry<UUID, Set<JournalEntry>> e : discoveries.entrySet()) {
			NbtList list = new NbtList();
			for (JournalEntry entry : e.getValue()) {
				list.add(NbtString.of(entry.id()));
			}
			journal.put(e.getKey().toString(), list);
		}
		nbt.put("journal", journal);
		return nbt;
	}

	private static EndState fromNbt(NbtCompound nbt) {
		EndState state = new EndState();
		state.machine.force(WorldPhase.byName(nbt.getString("phase", "DORMANT")));
		state.sealPlaced = nbt.getBoolean("seal_placed", false);
		state.sealPos = BlockPos.fromLong(nbt.getLong("seal_pos", 0L));
		state.countdownTicksLeft = nbt.getInt("countdown_left", 0);
		state.countdownTotal = nbt.getInt("countdown_total", 0);
		state.blackHoleUuid = parseUuid(nbt.getString("black_hole_uuid", ""));
		state.blackHolePos = new Vec3d(nbt.getDouble("bh_x", 0), nbt.getDouble("bh_y", 0), nbt.getDouble("bh_z", 0));
		state.stage = BlackHoleStage.fromLevel(nbt.getInt("stage", 1));
		state.stageTicks = nbt.getInt("stage_ticks", 0);
		int max = nbt.getInt("hp_max", BlackHoleHealth.DEFAULT_MAX);
		state.health = new BlackHoleHealth(max, nbt.getInt("hp", max), nbt.getBoolean("defeated", false));
		state.collidingWhiteHole = parseUuid(nbt.getString("colliding_white_hole", ""));
		state.worldSaved = nbt.getBoolean("world_saved", false);
		state.rebirthCount = nbt.getInt("rebirth_count", 0);
		state.lastSaviour = nbt.getString("last_saviour", "");
		NbtCompound journal = nbt.getCompound("journal").orElseGet(NbtCompound::new);
		for (String key : journal.getKeys()) {
			UUID uuid = parseUuid(key);
			if (uuid == null) {
				continue;
			}
			Set<JournalEntry> set = EnumSet.noneOf(JournalEntry.class);
			for (NbtElement element : journal.getListOrEmpty(key)) {
				element.asString().map(JournalEntry::byId).ifPresent(set::add);
			}
			state.discoveries.put(uuid, set);
		}
		return state;
	}

	private static UUID parseUuid(String s) {
		if (s == null || s.isEmpty()) {
			return null;
		}
		try {
			return UUID.fromString(s);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}
}

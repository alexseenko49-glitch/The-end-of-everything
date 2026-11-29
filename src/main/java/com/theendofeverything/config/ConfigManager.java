package com.theendofeverything.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Loads/saves {@link ModConfig} as pretty JSON. Missing files are created with defaults; a
 * broken file is replaced by defaults (the broken one is kept as {@code .broken}).
 */
public final class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().serializeSpecialFloatingPointValues().create();
	private static ModConfig config = new ModConfig();

	private ConfigManager() {
	}

	public static ModConfig get() {
		return config;
	}

	/** Replaces the active config (used by tests). */
	public static void set(ModConfig newConfig) {
		newConfig.validate();
		config = newConfig;
	}

	public static ModConfig load(Path file) {
		ModConfig loaded = null;
		boolean needsWrite = true;
		if (Files.isRegularFile(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				loaded = GSON.fromJson(reader, ModConfig.class);
				needsWrite = false;
			} catch (IOException | JsonParseException e) {
				try {
					Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
					// best effort backup
				}
				loaded = null;
			}
		}
		if (loaded == null) {
			loaded = new ModConfig();
			needsWrite = true;
		}
		if (loaded.validate()) {
			needsWrite = true;
		}
		config = loaded;
		if (needsWrite) {
			save(file, loaded);
		}
		return loaded;
	}

	public static void save(Path file, ModConfig value) {
		try {
			Files.createDirectories(file.getParent());
			try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				GSON.toJson(value, writer);
			}
		} catch (IOException e) {
			throw new RuntimeException("Could not write config " + file, e);
		}
	}

	public static String toJson(ModConfig value) {
		return GSON.toJson(value);
	}

	public static ModConfig fromJson(String json) {
		ModConfig value = GSON.fromJson(json, ModConfig.class);
		if (value == null) {
			value = new ModConfig();
		}
		value.validate();
		return value;
	}
}

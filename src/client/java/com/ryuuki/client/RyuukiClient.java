package com.ryuuki.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class RyuukiClient implements ClientModInitializer {
	public static final String MOD_ID = "ryuukiclient";
	public static final String VERSION = "v1.0.0";

	public static final List<Module> MODULES = new ArrayList<>();

	public static int guiScale = 2; // 1 = Kecil, 2 = Sedang, 3 = Besar
	public static int guiOpacity = 90; // 0 - 100
	public static int accentColor = 0xFF3B82F6;
	public static boolean panicLocked = false;

	private static final int[] ACCENT_PRESETS = {
			0xFF3B82F6, // Biru (#3B82F6)
			0xFF10B981, // Hijau
			0xFFEC4899, // Pink
			0xFFF59E0B, // Amber
			0xFF8B5CF6  // Ungu
	};
	private static int accentIndex = 0;

	private static final List<Long> clickTimestamps = new ArrayList<>();
	private static KeyBinding openGuiKey;
	private static boolean prevRightShift = false;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	@Override
	public void onInitializeClient() {
		registerModules();
		loadConfig();
		RyuukiUI.init();

		openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key.ryuukiclient.clickgui",
				InputUtil.Type.KEYSYM,
				GLFW.GLFW_KEY_RIGHT_SHIFT,
				"category.ryuukiclient.main"
		));

		ClientTickEvents.END_CLIENT_TICK.register(this::onClientTick);

		// Panic Mode balik normal cuma kalau relog
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> panicLocked = false);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			// Tetap terkunci sampai join/relog berikutnya jika panic aktif
		});
	}

	private void registerModules() {
		MODULES.clear();

		// Combat (semua default OFF)
		MODULES.add(new Module("KillAura", Module.Category.COMBAT, false));
		MODULES.add(new Module("CrystalAura", Module.Category.COMBAT, false));
		MODULES.add(new Module("AutoTotem", Module.Category.COMBAT, false));
		MODULES.add(new Module("TriggerBot", Module.Category.COMBAT, false));
		MODULES.add(new Module("AutoShieldBreaker", Module.Category.COMBAT, false));
		MODULES.add(new Module("HitCrystal", Module.Category.COMBAT, false));
		MODULES.add(new Module("Velocity", Module.Category.COMBAT, false));
		MODULES.add(new Module("Criticals", Module.Category.COMBAT, false));

		// Movement
		MODULES.add(new Module("Sprint", Module.Category.MOVEMENT, false));
		MODULES.add(new Module("NoFall", Module.Category.MOVEMENT, false));
		MODULES.add(new Module("Speed", Module.Category.MOVEMENT, false));
		MODULES.add(new Module("Fly", Module.Category.MOVEMENT, true)); // Singleplayer only

		// Render
		MODULES.add(new Module("FullBright", Module.Category.RENDER, false));

		// Misc
		MODULES.add(new Module("PanicMode", Module.Category.MISC, false));

		// Config / UI controls
		MODULES.add(new Module("Config", Module.Category.CONFIG, false));
		MODULES.add(new Module("ResetConfig", Module.Category.CONFIG, false));
		MODULES.add(new Module("ScaleCycle", Module.Category.CONFIG, false));
		MODULES.add(new Module("OpacityCycle", Module.Category.CONFIG, false));
		MODULES.add(new Module("AccentCycle", Module.Category.CONFIG, false));
	}

	private void onClientTick(MinecraftClient client) {
		long handle = client.getWindow().getHandle();
		boolean rightShiftDown = GLFW.glfwGetKey(handle, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;

		if (!panicLocked && ((rightShiftDown && !prevRightShift) || openGuiKey.wasPressed())) {
			if (client.currentScreen instanceof ClickGui) {
				client.setScreen(null);
			} else if (client.currentScreen == null) {
				client.setScreen(new ClickGui());
			}
		}
		prevRightShift = rightShiftDown;

		if (client.options.attackKey.wasPressed()) {
			recordClick();
		}

		if (panicLocked) {
			return;
		}

		for (Module mod : MODULES) {
			mod.onTick(client);
		}
	}

	public static void recordClick() {
		long now = System.currentTimeMillis();
		clickTimestamps.add(now);
		clickTimestamps.removeIf(t -> now - t > 1000L);
	}

	public static int getCurrentCps() {
		long now = System.currentTimeMillis();
		clickTimestamps.removeIf(t -> now - t > 1000L);
		return clickTimestamps.size();
	}

	public static List<Module> getModulesByCategory(Module.Category category) {
		return MODULES.stream()
				.filter(m -> m.category == category)
				.collect(Collectors.toList());
	}

	public static void cycleAccentColor() {
		accentIndex = (accentIndex + 1) % ACCENT_PRESETS.length;
		accentColor = ACCENT_PRESETS[accentIndex];
	}

	public static void activatePanic() {
		panicLocked = true;
		for (Module mod : MODULES) {
			mod.enabled = false;
		}
		saveConfig();
	}

	private static File getConfigFile() {
		MinecraftClient client = MinecraftClient.getInstance();
		File dir = new File(client.runDirectory, "ryuuki");
		if (!dir.exists()) {
			dir.mkdirs();
		}
		return new File(dir, "config.json");
	}

	public static void saveConfig() {
		try {
			JsonObject root = new JsonObject();
			root.addProperty("guiScale", guiScale);
			root.addProperty("guiOpacity", guiOpacity);
			root.addProperty("accentColor", accentColor);
			root.addProperty("panicLocked", panicLocked);

			JsonObject modsObj = new JsonObject();
			for (Module mod : MODULES) {
				if (mod.category != Module.Category.CONFIG) {
					modsObj.addProperty(mod.name, mod.enabled);
				}
			}
			root.add("modules", modsObj);

			try (FileWriter writer = new FileWriter(getConfigFile())) {
				GSON.toJson(root, writer);
			}
		} catch (Exception ignored) {
		}
	}

	public static void loadConfig() {
		File file = getConfigFile();
		if (!file.exists()) {
			saveConfig();
			return;
		}
		try (FileReader reader = new FileReader(file)) {
			JsonObject root = GSON.fromJson(reader, JsonObject.class);
			if (root == null) {
				return;
			}
			if (root.has("guiScale")) {
				guiScale = Math.max(1, Math.min(3, root.get("guiScale").getAsInt()));
			}
			if (root.has("guiOpacity")) {
				guiOpacity = Math.max(0, Math.min(100, root.get("guiOpacity").getAsInt()));
			}
			if (root.has("accentColor")) {
				accentColor = root.get("accentColor").getAsInt();
			}
			if (root.has("panicLocked")) {
				panicLocked = root.get("panicLocked").getAsBoolean();
			}
			if (root.has("modules") && root.get("modules").isJsonObject()) {
				JsonObject modsObj = root.getAsJsonObject("modules");
				for (Module mod : MODULES) {
					if (mod.category != Module.Category.CONFIG && modsObj.has(mod.name)) {
						mod.enabled = modsObj.get(mod.name).getAsBoolean();
					}
				}
			}
		} catch (Exception ignored) {
		}
	}

	public static void resetConfig() {
		guiScale = 2;
		guiOpacity = 90;
		accentIndex = 0;
		accentColor = ACCENT_PRESETS[0];
		panicLocked = false;
		for (Module mod : MODULES) {
			mod.enabled = false;
		}
		saveConfig();
	}
}

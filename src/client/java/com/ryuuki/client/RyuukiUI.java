package com.ryuuki.client;

import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public class RyuukiUI {
	private static int fpsCounter = 0;
	private static int currentFps = 0;
	private static long lastFpsTick = System.currentTimeMillis();

	public static void init() {
		HudRenderCallback.EVENT.register((context, tickCounter) -> renderHud(context));
	}

	public static void renderHud(DrawContext context) {
		if (RyuukiClient.panicLocked) {
			return;
		}

		MinecraftClient client = MinecraftClient.getInstance();
		if (client == null || client.player == null || client.world == null) {
			return;
		}

		fpsCounter++;
		long now = System.currentTimeMillis();
		if (now - lastFpsTick >= 1000L) {
			currentFps = fpsCounter;
			fpsCounter = 0;
			lastFpsTick = now;
		}

		TextRenderer tr = client.textRenderer;
		int scale = RyuukiClient.guiScale;
		float inv = 1.0f / scale;

		context.getMatrices().push();
		context.getMatrices().scale(inv, inv, 1.0f);

		int scaledW = client.getWindow().getScaledWidth() * scale;
		int scaledH = client.getWindow().getScaledHeight() * scale;

		int alpha = (int) ((RyuukiClient.guiOpacity / 100.0f) * 200.0f) & 0xFF;
		int boxBg = (alpha << 24) | 0x000000;
		int accent = RyuukiClient.accentColor;

		// HUD kiri atas
		int ping = 0;
		if (client.getNetworkHandler() != null) {
			PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
			if (entry != null) {
				ping = entry.getLatency();
			}
		}

		String line1 = "RyuukiClient";
		String line2 = "v1.0.0 | FPS: " + currentFps
				+ " | Ping: " + ping + "ms"
				+ " | CPS: " + RyuukiClient.getCurrentCps()
				+ " | XYZ: " + (int) client.player.getX() + ", " + (int) client.player.getY() + ", " + (int) client.player.getZ();

		int hudW = Math.max(tr.getWidth(line1), tr.getWidth(line2)) + 14;
		context.fill(6, 6, 6 + hudW, 34, boxBg);
		context.fill(6, 6, 9, 34, accent);
		context.drawTextWithShadow(tr, line1, 13, 10, accent);
		context.drawTextWithShadow(tr, line2, 13, 21, 0xFFFFFFFF);

		// ArrayList kanan atas
		List<Module> activeModules = RyuukiClient.MODULES.stream()
				.filter(m -> m.enabled && m.category != Module.Category.CONFIG)
				.sorted(Comparator.comparingInt((Module m) -> tr.getWidth(m.name)).reversed())
				.collect(Collectors.toList());

		int ay = 6;
		for (Module mod : activeModules) {
			int w = tr.getWidth(mod.name) + 12;
			int ax = scaledW - w - 6;
			context.fill(ax, ay, ax + w, ay + 14, boxBg);
			context.fill(ax, ay, ax + 2, ay + 14, accent);
			context.drawTextWithShadow(tr, mod.name, ax + 6, ay + 3, 0xFFFFFFFF);
			ay += 16;
		}

		// Watermark bawah kiri
		String watermark = "RyuukiClient - Clean UI";
		context.drawTextWithShadow(tr, watermark, 8, scaledH - 16, 0x99FFFFFF);

		context.getMatrices().pop();
	}
}

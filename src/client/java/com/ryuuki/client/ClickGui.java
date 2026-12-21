package com.ryuuki.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public class ClickGui extends Screen {
	private static final int PANEL_W = 420;
	private static final int PANEL_H = 260;

	private Module.Category selectedCategory = Module.Category.COMBAT;
	private int scrollOffset = 0;

	public ClickGui() {
		super(Text.literal("RyuukiClient ClickGUI"));
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		if (RyuukiClient.panicLocked) {
			close();
			return;
		}

		// Background hitam gelap transparan
		context.fill(0, 0, this.width, this.height, 0x88000000);

		int scale = RyuukiClient.guiScale;
		float inv = 1.0f / scale;
		context.getMatrices().push();
		context.getMatrices().scale(inv, inv, 1.0f);

		int scaledW = this.width * scale;
		int scaledH = this.height * scale;
		int panelX = (scaledW - PANEL_W) / 2;
		int panelY = (scaledH - PANEL_H) / 2;

		int alpha = (int) ((RyuukiClient.guiOpacity / 100.0f) * 255.0f) & 0xFF;
		int panelBg = (alpha << 24) | 0x121212;
		int catBg = (alpha << 24) | 0x1E1E1E;
		int headerColor = (alpha << 24) | (RyuukiClient.accentColor & 0x00FFFFFF);

		// Panel utama 420x260
		context.fill(panelX, panelY, panelX + PANEL_W, panelY + PANEL_H, panelBg);

		// Header biru di atas
		int headerH = 24;
		context.fill(panelX, panelY, panelX + PANEL_W, panelY + headerH, headerColor);
		context.drawTextWithShadow(this.textRenderer, "RyuukiClient v1.0.0", panelX + 10, panelY + 8, 0xFFFFFFFF);

		// Kolom kiri: Kategori
		int leftX = panelX + 8;
		int bodyTop = panelY + headerH + 8;
		int footerH = 22;
		int bodyH = PANEL_H - headerH - footerH - 16;
		int catW = 104;

		Module.Category[] cats = Module.Category.values();
		int catRowH = 28;
		for (int i = 0; i < cats.length; i++) {
			Module.Category cat = cats[i];
			int cy = bodyTop + i * (catRowH + 4);
			boolean active = cat == selectedCategory;
			context.fill(leftX, cy, leftX + catW, cy + catRowH, catBg);
			if (active) {
				context.fill(leftX, cy, leftX + 3, cy + catRowH, RyuukiClient.accentColor);
			}
			context.drawTextWithShadow(this.textRenderer, cat.label, leftX + 10, cy + 10, active ? 0xFFFFFFFF : 0xFFCCCCCC);
		}

		// Kolom kanan: List Module
		int rightX = leftX + catW + 10;
		int rightW = PANEL_W - (rightX - panelX) - 8;

		List<Module> modules = RyuukiClient.getModulesByCategory(selectedCategory);
		int modH = 22;
		int gap = 4;
		int maxVisible = Math.max(1, bodyH / (modH + gap));

		for (int i = 0; i < modules.size(); i++) {
			int idx = i - scrollOffset;
			if (idx < 0 || idx >= maxVisible) {
				continue;
			}
			Module mod = modules.get(i);
			int my = bodyTop + idx * (modH + gap);

			int rowBg = mod.enabled ? 0xFF1A3A1A : catBg;
			int textColor = mod.enabled ? 0xFF4ADE80 : 0xFFFFFFFF;

			context.fill(rightX, my, rightX + rightW, my + modH, rowBg);
			if (mod.enabled) {
				context.fill(rightX, my, rightX + 3, my + modH, RyuukiClient.accentColor);
			}

			String status = mod.enabled ? "[ON]" : "[OFF]";
			String label = mod.name + " " + status + (mod.singleplayerOnly ? " (SP)" : "");
			context.drawTextWithShadow(this.textRenderer, label, rightX + 8, my + 7, textColor);
		}

		// Footer
		int footerY = panelY + PANEL_H - footerH;
		context.fill(panelX, footerY, panelX + PANEL_W, panelY + PANEL_H, 0xCC0D0D0D);
		String panicStr = RyuukiClient.panicLocked ? "ON" : "OFF";
		String footerText = "GUI Scale: " + RyuukiClient.guiScale
				+ " | Opacity: " + RyuukiClient.guiOpacity + "%"
				+ " | Panic: " + panicStr
				+ " | Accent: #" + Integer.toHexString(RyuukiClient.accentColor & 0x00FFFFFF).toUpperCase();
		context.drawTextWithShadow(this.textRenderer, footerText, panelX + 8, footerY + 7, 0xFFAAAAAA);

		context.getMatrices().pop();
		super.render(context, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (RyuukiClient.panicLocked) {
			return false;
		}
		int scale = RyuukiClient.guiScale;
		double sx = mouseX * scale;
		double sy = mouseY * scale;

		int scaledW = this.width * scale;
		int scaledH = this.height * scale;
		int panelX = (scaledW - PANEL_W) / 2;
		int panelY = (scaledH - PANEL_H) / 2;

		int headerH = 24;
		int leftX = panelX + 8;
		int bodyTop = panelY + headerH + 8;
		int footerH = 22;
		int bodyH = PANEL_H - headerH - footerH - 16;
		int catW = 104;

		// Klik kategori
		Module.Category[] cats = Module.Category.values();
		int catRowH = 28;
		for (int i = 0; i < cats.length; i++) {
			int cy = bodyTop + i * (catRowH + 4);
			if (sx >= leftX && sx <= leftX + catW && sy >= cy && sy <= cy + catRowH) {
				selectedCategory = cats[i];
				scrollOffset = 0;
				return true;
			}
		}

		// Klik module
		int rightX = leftX + catW + 10;
		int rightW = PANEL_W - (rightX - panelX) - 8;
		List<Module> modules = RyuukiClient.getModulesByCategory(selectedCategory);
		int modH = 22;
		int gap = 4;
		int maxVisible = Math.max(1, bodyH / (modH + gap));

		for (int i = 0; i < modules.size(); i++) {
			int idx = i - scrollOffset;
			if (idx < 0 || idx >= maxVisible) {
				continue;
			}
			int my = bodyTop + idx * (modH + gap);
			if (sx >= rightX && sx <= rightX + rightW && sy >= my && sy <= my + modH) {
				Module mod = modules.get(i);
				if ("Config".equals(mod.name)) {
					RyuukiClient.saveConfig();
				} else if ("ResetConfig".equals(mod.name)) {
					RyuukiClient.resetConfig();
				} else if ("ScaleCycle".equals(mod.name)) {
					RyuukiClient.guiScale = RyuukiClient.guiScale >= 3 ? 1 : RyuukiClient.guiScale + 1;
					RyuukiClient.saveConfig();
				} else if ("OpacityCycle".equals(mod.name)) {
					RyuukiClient.guiOpacity = RyuukiClient.guiOpacity <= 20 ? 90 : RyuukiClient.guiOpacity - 10;
					RyuukiClient.saveConfig();
				} else if ("AccentCycle".equals(mod.name)) {
					RyuukiClient.cycleAccentColor();
					RyuukiClient.saveConfig();
				} else if ("PanicMode".equals(mod.name)) {
					RyuukiClient.activatePanic();
					close();
				} else {
					mod.toggle(this.client);
				}
				return true;
			}
		}

		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		int maxScroll = Math.max(0, RyuukiClient.getModulesByCategory(selectedCategory).size() - 6);
		if (verticalAmount < 0 && scrollOffset < maxScroll) {
			scrollOffset++;
		} else if (verticalAmount > 0 && scrollOffset > 0) {
			scrollOffset--;
		}
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT || keyCode == GLFW.GLFW_KEY_ESCAPE) {
			close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}
}

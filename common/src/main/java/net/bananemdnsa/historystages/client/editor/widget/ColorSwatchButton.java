package net.bananemdnsa.historystages.client.editor.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** A colour value as the config rows show it, a swatch with its text beside it, for use as a widget. */
public class ColorSwatchButton extends Button {
    private static final int SWATCH = 10;
    private static final int TEXT_X = 17;

    private final int rgb;

    public ColorSwatchButton(int x, int y, int h, int rgb, Component text, OnPress onPress) {
        super(x, y, TEXT_X + Minecraft.getInstance().font.width(text) + 2, h, text, onPress, DEFAULT_NARRATION);
        this.rgb = rgb;
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        Font font = Minecraft.getInstance().font;
        int sx = getX() + 1;
        int sy = getY() + (getHeight() - SWATCH) / 2;
        g.fill(sx - 1, sy - 1, sx + SWATCH + 1, sy + SWATCH + 1, 0xFF555555);
        g.fill(sx, sy, sx + SWATCH, sy + SWATCH, 0xFF000000 | rgb);
        g.drawString(font, getMessage(), getX() + TEXT_X, sy + 1, isHoveredOrFocused() ? 0xFFCC00 : 0xDDDDDD, false);
    }
}

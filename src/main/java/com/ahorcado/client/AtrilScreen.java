package com.ahorcado.client;

import com.ahorcado.AhorcadoMod;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Pantallita del atril: papel con la palabra (textures/gui/atril_bg.png, 548x305). */
public class AtrilScreen extends Screen {
    private static final ResourceLocation BG = new ResourceLocation(AhorcadoMod.ID, "textures/gui/atril_bg.png");
    private static final int W = 548, H = 305;
    private final String word;

    public AtrilScreen(String word) {
        super(Component.literal("Atril"));
        this.word = word;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        float sc = Math.min(width * 0.8f / W, height * 0.8f / H);
        g.pose().pushPose();
        g.pose().translate((width - W * sc) / 2f, (height - H * sc) / 2f, 0);
        g.pose().scale(sc, sc, 1f);
        g.blit(BG, 0, 0, 0, 0, W, H, W, H);
        // Palabra a la izquierda del ahorcado (centro aprox. x=173, y=150), ajustada al ancho disponible
        int tw = Math.max(1, font.width(word));
        float ws = Math.min(3f, 210f / tw);
        g.pose().pushPose();
        g.pose().translate(173, 150, 0);
        g.pose().scale(ws, ws, 1f);
        g.drawString(font, word, -tw / 2, -4, 0xFF111111, false);
        g.pose().popPose();
        g.pose().popPose();
        super.render(g, mx, my, pt);
    }

    @Override public boolean isPauseScreen() { return false; }
}

package com.ahorcado.client;

import com.ahorcado.AhorcadoMod;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.ForgeGui;

import java.util.List;

/**
 * Arriba-izquierda: panel de tu equipo (skins con 2.ª capa + lápiz en quien dibuja + "Equipo X").
 * Centro-derecha: scoreboard con puesto, letra y puntos.
 */
public final class HudOverlay {
    private static ResourceLocation tex(String n) { return new ResourceLocation(AhorcadoMod.ID, "textures/gui/" + n + ".png"); }
    private static final ResourceLocation LETTERS = tex("letters"), SLOT = tex("slot"), SLOT_D = tex("slot_drawer"),
            PENCIL = tex("pencil"), PANEL = tex("panel_team"), ROW = tex("row_bg"), ROW_FRAME = tex("row_frame");

    private static final int ROW_W = 104, ROW_H = 18;

    public static void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        if (!ClientHooks.hudActive) return;
        Minecraft mc = Minecraft.getInstance();
        if (ClientHooks.hudLetter >= 0) { teamPanel(mc, g); wordTop(mc, g, w); }
        scoreboard(mc, g, w, h);
    }

    private static void letter(GuiGraphics g, int letter, int x, int y) {
        g.blit(LETTERS, x, y, letter * 16, 0, 16, 16, 26 * 16, 16);
    }

    private static ResourceLocation skin(Minecraft mc, String name) {
        PlayerInfo pi = mc.getConnection() != null ? mc.getConnection().getPlayerInfo(name) : null;
        return pi != null ? pi.getSkinLocation() : DefaultPlayerSkin.getDefaultSkin();
    }

    private static void teamPanel(Minecraft mc, GuiGraphics g) {
        float s = ClientConfig.TEAM_SCALE.get().floatValue();
        g.pose().pushPose();
        g.pose().translate(ClientConfig.TEAM_X.get(), ClientConfig.TEAM_Y.get(), 0);
        g.pose().scale(s, s, 1f);
        g.blit(PANEL, 0, 0, 0, 0, 124, 54, 124, 54);

        List<String> members = ClientHooks.hudMembers;
        int slots = Math.min(5, Math.max(1, ClientHooks.hudSlots));
        for (int i = 0; i < slots; i++) {
            int sx = 7 + i * 23, sy = 6;
            String name = i < members.size() ? members.get(i) : null;
            boolean drawer = name != null && name.equals(ClientHooks.hudDrawer);
            g.blit(drawer ? SLOT_D : SLOT, sx, sy, 0, 0, 22, 22, 22, 22);
            if (name != null) PlayerFaceRenderer.draw(g, skin(mc, name), sx + 3, sy + 3, 16);   // cara + segunda capa
            if (drawer) g.blit(PENCIL, sx + 9, sy + 9, 0, 0, 16, 16, 16, 16);
        }

        g.pose().pushPose();
        g.pose().scale(1.5f, 1.5f, 1f);
        g.drawString(mc.font, "Equipo", (int) (22 / 1.5f), (int) (35 / 1.5f), 0xFFEDE6D0, true);
        g.pose().popPose();
        letter(g, ClientHooks.hudLetter, 82, 31);
        g.pose().popPose();
    }

    /** Progreso de la palabra arriba y al centro. El servidor solo manda el patrón a los miembros del equipo. */
    private static void wordTop(Minecraft mc, GuiGraphics g, int w) {
        String pat = ClientHooks.pattern;
        if (pat == null || pat.isEmpty()) return;
        float s = 2f;
        int tw = mc.font.width(pat);
        if (tw * s > w * 0.8f) s = w * 0.8f / tw;
        g.pose().pushPose();
        g.pose().translate(w / 2f, 24f, 0);
        g.pose().scale(s, s, 1f);
        g.drawString(mc.font, pat, -tw / 2, 0, 0xFFEDE6D0, true);
        g.pose().popPose();
    }

    private static void scoreboard(Minecraft mc, GuiGraphics g, int w, int h) {
        int n = Math.min(ClientHooks.hudLetters.length, ClientHooks.hudScores.length);
        if (n == 0) return;
        float s = ClientConfig.SB_SCALE.get().floatValue();
        float totalH = n * (ROW_H + 2) * s;
        float x = w - ROW_W * s - ClientConfig.SB_RIGHT.get();
        float y = h / 2f - totalH / 2f + ClientConfig.SB_Y.get();
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(s, s, 1f);
        for (int i = 0; i < n; i++) {
            int ry = i * (ROW_H + 2);
            int c = TeamStyle.color(ClientHooks.hudLetters[i]);
            RenderSystem.setShaderColor(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, 1f);
            g.blit(ROW, 0, ry, 0, 0, ROW_W, ROW_H, ROW_W, ROW_H);
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            g.blit(ROW_FRAME, 0, ry, 0, 0, ROW_W, ROW_H, ROW_W, ROW_H);      // marco + placas oscuras (sin teñir)
            String rank = (i + 1) + "°";
            g.drawString(mc.font, rank, 3 + (21 - mc.font.width(rank)) / 2 + 1, ry + 5, 0xFFEDE6D0, true);
            letter(g, ClientHooks.hudLetters[i], 30, ry + 1);
            g.drawString(mc.font, ClientHooks.hudScores[i] + " pts.", 56, ry + 5, 0xFFFFFFFF, true);
        }
        g.pose().popPose();
    }

    private HudOverlay() {}
}

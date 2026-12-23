package com.ahorcado.client;

import com.ahorcado.AhorcadoMod;
import com.ahorcado.Board;
import com.ahorcado.entity.PizarraEntity;
import com.ahorcado.net.ModNetwork;
import com.ahorcado.net.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pizarra (textures/gui/pizarra_gui.png, 648x418): tizas abajo a la izquierda, borrador abajo a la derecha.
 * Clic en una tiza (o el borrador) = se pega al cursor y desaparece de su sitio; clic en su hueco = se devuelve.
 * Sin nada en la mano no se dibuja. Shift + clic en el borrador = borrar todo (solo OP). Rueda = grosor.
 */
public class PizarraScreen extends Screen {
    private static final ResourceLocation BG = new ResourceLocation(AhorcadoMod.ID, "textures/gui/pizarra_gui.png");
    private static final ResourceLocation CHALK = new ResourceLocation(AhorcadoMod.ID, "textures/gui/chalk.png");
    private static final ResourceLocation ERASER = new ResourceLocation(AhorcadoMod.ID, "textures/gui/eraser.png");

    private static final int TW = 648, TH = 418;
    private static final int CX = 18, CY = 18;               // esquina del lienzo en la textura
    private static final float CELL = 4.5f;                   // 612/136 = 360/80
    private static final int CH_X0 = 30, CH_STEP = 14, CH_W = 12, CH_H = 34, CH_BASE = 394;
    private static final int ER_X = 516, ER_Y = 344, ER_W = 112, ER_H = 52;

    private final PizarraEntity board;
    private float sc;
    private int ox, oy;
    private int sel = -1;         // en la mano: -1 = nada, 0 = goma, 1..N = color
    private int brush = 2;        // 1..10
    private int lx = -1, ly = -1, curVal;
    private boolean drawing;
    private final List<Integer> pending = new ArrayList<>();
    private boolean cursorHidden;

    public PizarraScreen(PizarraEntity board) {
        super(Component.literal("Pizarra"));
        this.board = board;
    }

    @Override
    protected void init() {
        sc = Math.min(width * 0.96f / TW, height * 0.96f / TH);
        ox = Math.round((width - TW * sc) / 2f);
        oy = Math.round((height - TH * sc) / 2f);
    }

    private double tx(double mx) { return (mx - ox) / sc; }
    private double ty(double my) { return (my - oy) / sc; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.pose().pushPose();
        g.pose().translate(ox, oy, 0);
        g.pose().scale(sc, sc, 1f);
        g.blit(BG, 0, 0, 0, 0, TW, TH, TW, TH);

        // Dibujo (1 celda = 1 unidad dentro de esta escala)
        g.pose().pushPose();
        g.pose().translate(CX, CY, 0);
        g.pose().scale(CELL, CELL, 1f);
        byte[] px = board.pixels;
        for (int y = 0; y < Board.H; y++) {
            int x = 0;
            while (x < Board.W) {
                byte v = px[y * Board.W + x];
                int x2 = x;
                while (x2 < Board.W && px[y * Board.W + x2] == v) x2++;
                if (v > 0 && v <= Board.PALETTE.length) g.fill(x, y, x2, y + 1, Board.PALETTE[v - 1]);
                x = x2;
            }
        }
        g.pose().popPose();

        // Indicador de pincel: cuadrado blanco translúcido que muestra cuánto vas a dibujar
        double hx = tx(mx), hy = ty(my);
        boolean overCanvas = onCanvas(hx, hy);
        if (overCanvas && sel >= 0) {
            int gx = Mth.clamp((int) Math.floor((hx - CX) / CELL), 0, Board.W - 1);
            int gy = Mth.clamp((int) Math.floor((hy - CY) / CELL), 0, Board.H - 1);
            int r = brush - 1;
            int x0 = Math.max(0, gx - r), y0 = Math.max(0, gy - r);
            int x1 = Math.min(Board.W, gx + r + 1), y1 = Math.min(Board.H, gy + r + 1);
            g.pose().pushPose();
            g.pose().translate(CX, CY, 0);
            g.pose().scale(CELL, CELL, 1f);
            g.fill(x0, y0, x1, y1, 0x77FFFFFF);
            g.pose().popPose();
        }
        setCursorHidden(sel >= 0);      // con algo en la mano, el objeto hace de cursor

        // Tizas y borrador en su bandeja (el que tienes en la mano desaparece de su sitio)
        for (int i = 0; i < Board.PALETTE.length; i++) {
            if (sel == i + 1) continue;
            g.blit(CHALK, CH_X0 + i * CH_STEP, CH_BASE - CH_H, i * CH_W, 0, CH_W, CH_H, Board.PALETTE.length * CH_W, CH_H);
        }
        if (sel != 0) g.blit(ERASER, ER_X, ER_Y, 0, 0, ER_W, ER_H, ER_W, ER_H);

        boolean op = minecraft != null && minecraft.player != null && minecraft.player.hasPermissions(2);
        g.pose().pushPose();
        g.pose().translate(262, 391, 0);
        g.pose().scale(0.8f, 0.8f, 1f);
        String hint = sel < 0 ? "Elige una tiza o el borrador" : "Grosor: " + brush + "   (rueda)";
        if (op) hint += "   |   Shift + borrador: borrar todo";
        g.drawString(font, hint, 0, 0, 0xFFEDE6D0, true);
        g.pose().popPose();

        // Objeto en el cursor (la punta de la tiza queda justo en el cursor)
        if (sel > 0) {
            g.pose().pushPose();
            g.pose().translate((float) tx(mx), (float) ty(my), 400f);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-45f));
            g.blit(CHALK, -CH_W / 2, 0, (sel - 1) * CH_W, 0, CH_W, CH_H, Board.PALETTE.length * CH_W, CH_H);
            g.pose().popPose();
        } else if (sel == 0) {
            g.pose().pushPose();
            g.pose().translate((float) tx(mx), (float) ty(my), 400f);
            g.pose().scale(0.5f, 0.5f, 1f);
            g.blit(ERASER, -ER_W / 2, -ER_H / 2, 0, 0, ER_W, ER_H, ER_W, ER_H);
            g.pose().popPose();
        }

        g.pose().popPose();
        g.pose().popPose();
        super.render(g, mx, my, pt);
    }

    /** Oculta el cursor del sistema mientras estás sobre el lienzo (el indicador lo sustituye). */
    private void setCursorHidden(boolean hide) {
        if (hide == cursorHidden) return;
        cursorHidden = hide;
        long win = minecraft.getWindow().getWindow();
        GLFW.glfwSetInputMode(win, GLFW.GLFW_CURSOR, hide ? GLFW.GLFW_CURSOR_HIDDEN : GLFW.GLFW_CURSOR_NORMAL);
    }

    @Override
    public void removed() {
        setCursorHidden(false);
        super.removed();
    }

    private int chalkAt(double x, double y) {
        for (int i = 0; i < Board.PALETTE.length; i++) {
            int cx = CH_X0 + i * CH_STEP;
            if (x >= cx && x < cx + CH_W && y >= CH_BASE - CH_H && y < CH_BASE) return i + 1;
        }
        return -1;
    }

    private boolean onEraser(double x, double y) { return x >= ER_X && x < ER_X + ER_W && y >= ER_Y && y < ER_Y + ER_H; }
    private boolean onCanvas(double x, double y) { return x >= CX && y >= CY && x < CX + Board.W * CELL && y < CY + Board.H * CELL; }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        double x = tx(mx), y = ty(my);
        if (btn == 0) {
            int c = chalkAt(x, y);
            if (c > 0) { sel = sel == c ? -1 : c; return true; }            // coger / devolver tiza
            if (onEraser(x, y)) {
                boolean op = minecraft != null && minecraft.player != null && minecraft.player.hasPermissions(2);
                if (hasShiftDown() && op) {
                    Arrays.fill(board.pixels, (byte) 0);
                    ModNetwork.CHANNEL.sendToServer(new Packets.Draw(board.getId(), -1, new int[0]));
                } else sel = sel == 0 ? -1 : 0;                              // coger / devolver borrador
                return true;
            }
            if (sel >= 0 && onCanvas(x, y)) {
                curVal = sel;
                drawing = true;
                lx = -1;
                strokeTo(x, y);
                return true;
            }
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int btn, double dx, double dy) {
        if (drawing) { strokeTo(tx(mx), ty(my)); return true; }
        return super.mouseDragged(mx, my, btn, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int btn) {
        if (drawing) { drawing = false; lx = -1; flush(); return true; }
        return super.mouseReleased(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        brush = Mth.clamp(brush + (delta > 0 ? 1 : -1), 1, 10);
        return true;
    }

    private void strokeTo(double x, double y) {
        int gx = Mth.clamp((int) Math.floor((x - CX) / CELL), 0, Board.W - 1);
        int gy = Mth.clamp((int) Math.floor((y - CY) / CELL), 0, Board.H - 1);
        if (lx < 0) stamp(gx, gy);
        else {
            int x0 = lx, y0 = ly, dx = Math.abs(gx - x0), dy = -Math.abs(gy - y0);
            int sx = x0 < gx ? 1 : -1, sy = y0 < gy ? 1 : -1, err = dx + dy;
            while (true) {
                stamp(x0, y0);
                if (x0 == gx && y0 == gy) break;
                int e2 = 2 * err;
                if (e2 >= dy) { err += dy; x0 += sx; }
                if (e2 <= dx) { err += dx; y0 += sy; }
            }
        }
        lx = gx; ly = gy;
        if (pending.size() >= 512) flush();
    }

    private void stamp(int gx, int gy) {
        int r = brush - 1;
        for (int dy = -r; dy <= r; dy++)
            for (int dx = -r; dx <= r; dx++) {
                int x = gx + dx, y = gy + dy;
                if (x < 0 || y < 0 || x >= Board.W || y >= Board.H) continue;
                int i = y * Board.W + x;
                if (board.pixels[i] != curVal) { board.pixels[i] = (byte) curVal; pending.add(i); }
            }
    }

    private void flush() {
        if (pending.isEmpty()) return;
        int[] arr = pending.stream().mapToInt(Integer::intValue).toArray();
        pending.clear();
        ModNetwork.CHANNEL.sendToServer(new Packets.Draw(board.getId(), curVal, arr));
    }

    @Override
    public void tick() {
        flush();
        // si ya no eres el dibujante (cambió el turno), se cierra la pizarra
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && ClientHooks.hudActive && !ClientHooks.hudDrawer.isEmpty()
                && !mc.player.hasPermissions(2) && !mc.player.getGameProfile().getName().equals(ClientHooks.hudDrawer)) onClose();
    }
    @Override public boolean isPauseScreen() { return false; }
}

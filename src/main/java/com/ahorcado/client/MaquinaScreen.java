package com.ahorcado.client;

import com.ahorcado.AhorcadoMod;
import com.ahorcado.entity.MaquinaEntity;
import com.ahorcado.net.ModNetwork;
import com.ahorcado.net.Packets;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Teclado de la máquina usando tu captura como textura:
 *  - textures/gui/maquina_bg.png : fondo (574x324) sin las cabezas de las teclas
 *  - textures/gui/key.png        : tecla en blanco (32x32); la letra se dibuja encima
 * La tecla BAJA cuando el cursor está encima (sin escribir) y al hacer clic (que envía la letra).
 */
public class MaquinaScreen extends Screen {
    private static final ResourceLocation BG = new ResourceLocation(AhorcadoMod.ID, "textures/gui/maquina_bg.png");
    private static final ResourceLocation KEY = new ResourceLocation(AhorcadoMod.ID, "textures/gui/key.png");
    private static final int W = 574, H = 324, KS = 32, DROP = 3;

    // Letras y coordenadas (en píxeles de la textura de fondo)
    private static final String[] ROWS = {"QWERTYUIOP", "ASDFGHJKL", "ÑZXCVBNM"};
    private static final int[] ROW_Y = {115, 156, 196};
    private static final int[][] ROW_X = {
            {57, 104, 151, 198, 244, 290, 337, 384, 431, 477},
            {80, 127, 174, 221, 268, 313, 360, 407, 453},
            {103, 150, 197, 244, 289, 336, 383, 430}};

    private record Key(char c, int x, int y) {}

    private final MaquinaEntity machine;
    private final List<Key> keys = new ArrayList<>();
    private final Map<Character, Integer> flash = new HashMap<>();   // ticks de "tecla hundida" tras pulsar
    private float sc;
    private int ox, oy;

    public MaquinaScreen(MaquinaEntity machine) {
        super(Component.literal("Máquina de escribir"));
        this.machine = machine;
        for (int r = 0; r < ROWS.length; r++)
            for (int i = 0; i < ROWS[r].length(); i++) keys.add(new Key(ROWS[r].charAt(i), ROW_X[r][i], ROW_Y[r]));
    }

    @Override
    protected void init() {
        sc = Math.min(width * 0.92f / W, height * 0.92f / H);
        ox = Math.round((width - W * sc) / 2f);
        oy = Math.round((height - H * sc) / 2f);
    }

    private Key keyAt(double mx, double my) {
        double ix = (mx - ox) / sc, iy = (my - oy) / sc;
        for (Key k : keys) if (ix >= k.x && ix < k.x + KS && iy >= k.y && iy < k.y + KS + DROP) return k;
        // tolerancia: la tecla cuyo centro esté a menos de 20 px de la textura
        Key best = null;
        double bd = 20 * 20;
        for (Key k : keys) {
            double dx = ix - (k.x + KS / 2.0), dy = iy - (k.y + KS / 2.0 + DROP / 2.0), d = dx * dx + dy * dy;
            if (d < bd) { bd = d; best = k; }
        }
        return best;
    }

    private void type(char c) {
        ModNetwork.CHANNEL.sendToServer(new Packets.Guess(c, machine.getId()));
        flash.put(c, 4);
        onClose();          // un menú por letra: el juego va más lento
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        Key hover = keyAt(mx, my);
        g.pose().pushPose();
        g.pose().translate(ox, oy, 0);
        g.pose().scale(sc, sc, 1f);

        g.blit(BG, 0, 0, 0, 0, W, H, W, H);

        // Palabra en la pantalla negra (aprox. x 67..500, y 53..92 de la textura)
        String pat = ClientHooks.pattern.isEmpty() ? "-" : ClientHooks.pattern;
        g.pose().pushPose();
        g.pose().scale(2.5f, 2.5f, 1f);
        g.drawCenteredString(font, pat, (int) (283 / 2.5f), (int) (66 / 2.5f), 0xFFEDE6D0);
        g.pose().popPose();

        drawHistory(g);

        for (Key k : keys) {
            boolean down = k == hover || flash.getOrDefault(k.c, 0) > 0;
            boolean usedKey = ClientHooks.used.indexOf(k.c) >= 0;
            int y = k.y + (down ? DROP : 0);
            g.blit(KEY, k.x, y, 0, 0, KS, KS, KS, KS);
            g.pose().pushPose();
            g.pose().scale(2f, 2f, 1f);
            g.drawCenteredString(font, String.valueOf(k.c), (k.x + KS / 2) / 2, (y + 9) / 2, usedKey ? 0xFF6E6A5C : 0xFFEDE6D0);
            g.pose().popPose();
        }
        g.pose().popPose();
        super.render(g, mx, my, pt);
    }

    /** Historial de letras ya probadas, en la ranura de arriba de la máquina. */
    private void drawHistory(GuiGraphics g) {
        String used = ClientHooks.used;
        if (used == null || used.isEmpty()) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < used.length(); i++) { if (i > 0) sb.append(' '); sb.append(used.charAt(i)); }
        String txt = sb.toString();
        float scale = 1.0f;
        float maxW = 170f;
        int tw = font.width(txt);
        if (tw * scale > maxW) scale = maxW / tw;
        g.pose().pushPose();
        g.pose().translate(287f, 24f, 0f);
        g.pose().scale(scale, scale, 1f);
        g.drawString(font, txt, -tw / 2, 0, 0xFFEDE6D0, false);
        g.pose().popPose();
    }

    // Solo se escribe con el mouse: no hay charTyped ni keyPressed de letras.
    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        Key k = keyAt(mx, my);
        if (k != null) { type(k.c); return true; }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public void tick() {
        flash.replaceAll((c, t) -> t - 1);
        flash.values().removeIf(t -> t <= 0);
        if (!machine.isAlive()) onClose();
        // si ahora eres el dibujante, ya no puedes escribir
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && ClientHooks.hudActive && mc.player.getGameProfile().getName().equals(ClientHooks.hudDrawer)) onClose();
    }

    @Override public boolean isPauseScreen() { return false; }
}

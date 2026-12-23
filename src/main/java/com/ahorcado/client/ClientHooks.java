package com.ahorcado.client;

import com.ahorcado.Board;
import com.ahorcado.entity.MaquinaEntity;
import com.ahorcado.entity.PizarraEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/** Todo lo que los paquetes ejecutan en el cliente (aislado para no cargar clases cliente en el servidor). */
public final class ClientHooks {
    public static String pattern = "";
    public static String used = "";

    // HUD
    public static boolean hudActive;
    public static int hudLetter = -1, hudSlots = 5;
    public static java.util.List<String> hudMembers = java.util.List.of();
    public static String hudDrawer = "";
    public static int[] hudLetters = new int[0], hudScores = new int[0];

    public static void setHud(boolean active, int letter, int slots, java.util.List<String> members, String drawer, int[] letters, int[] scores) {
        hudActive = active; hudLetter = letter; hudSlots = slots; hudMembers = members; hudDrawer = drawer;
        hudLetters = letters; hudScores = scores;
    }

    public static void openScreen(int id, boolean board) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity e = mc.level.getEntity(id);
        if (board && e instanceof PizarraEntity b) mc.setScreen(new PizarraScreen(b));
        else if (!board && e instanceof MaquinaEntity m) mc.setScreen(new MaquinaScreen(m));
    }

    public static void openAtril(String word) {
        Minecraft.getInstance().setScreen(new AtrilScreen(word));
    }

    public static void setPattern(String p, String u) { pattern = p; used = u; }

    public static void fullBoard(int id, byte[] data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(id) instanceof PizarraEntity b && data.length == b.pixels.length)
            System.arraycopy(data, 0, b.pixels, 0, data.length);
    }

    public static void draw(int id, int value, int[] cells) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(id) instanceof PizarraEntity b) Board.apply(b.pixels, value, cells);
    }

    private ClientHooks() {}
}

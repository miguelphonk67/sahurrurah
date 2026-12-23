package com.ahorcado.client;

/** Color de fila del scoreboard por letra de equipo (A..Z). */
public final class TeamStyle {
    private static final int[] COLORS = {
            0xE0583C, 0x6C7FC8, 0xE070B0, 0x4CB050, 0xE06A9A, 0x2FB8A8, 0x9B59C8, 0xE8A02A, 0x4C9BE0, 0xC8C83C,
            0xD05050, 0x58C890, 0xB07848, 0x8888A0, 0xE88838, 0x50B0D8, 0xA0C040, 0xC050A0, 0x3888C8, 0xD8B060,
            0x70A870, 0xC87070, 0x7870C8, 0xC8A0D0, 0x60C0C0, 0xA08060};

    public static int color(int letter) { return COLORS[Math.floorMod(letter, COLORS.length)]; }

    private TeamStyle() {}
}

package com.ahorcado;

import java.util.Arrays;

/** Lienzo de la pizarra: cada celda mide 0.5 unidades del modelo (1/32 de bloque). */
public final class Board {
    public static final int W = 136, H = 80;
    /** 15 colores. Valor guardado en el byte = índice + 1 (0 = vacío/borrado). */
    public static final int[] PALETTE = {
            0xFFFFFFFF, 0xFF000000, 0xFF808080, 0xFFE02020, 0xFFFF8C1A, 0xFFFFE01A, 0xFF3CC83C,
            0xFF1AB89A, 0xFF5CC8FF, 0xFF2050E0, 0xFF8A3CC8, 0xFFFF5AA0, 0xFFFFB8D4, 0xFFF0C8A0, 0xFF8B5A2B
    };

    public static void apply(byte[] px, int value, int[] cells) {
        if (value < 0) { Arrays.fill(px, (byte) 0); return; }
        if (value > PALETTE.length) return;
        for (int c : cells) if (c >= 0 && c < px.length) px[c] = (byte) value;
    }

    private Board() {}
}

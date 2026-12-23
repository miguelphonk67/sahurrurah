package com.ahorcado.client;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/ahorcado-client.toml: única forma de mover o escalar el HUD (no hay opción en el juego). */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue TEAM_X, TEAM_Y, SB_RIGHT, SB_Y;
    public static final ForgeConfigSpec.DoubleValue TEAM_SCALE, SB_SCALE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("panel_equipo");
        TEAM_X = b.comment("Distancia al borde izquierdo (px)").defineInRange("x", 6, 0, 4000);
        TEAM_Y = b.comment("Distancia al borde superior (px)").defineInRange("y", 6, 0, 4000);
        TEAM_SCALE = b.comment("Escala").defineInRange("escala", 1.0, 0.25, 8.0);
        b.pop();
        b.push("scoreboard");
        SB_RIGHT = b.comment("Distancia al borde derecho (px)").defineInRange("derecha", 4, 0, 4000);
        SB_Y = b.comment("Desplazamiento vertical respecto al centro (px, negativo = arriba)").defineInRange("desplazamiento_y", 0, -2000, 2000);
        SB_SCALE = b.comment("Escala").defineInRange("escala", 1.2, 0.25, 8.0);
        b.pop();
        SPEC = b.build();
    }

    private ClientConfig() {}
}

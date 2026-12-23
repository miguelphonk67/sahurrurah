package com.ahorcado.game;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** config/ahorcado-common.toml: mute del dibujante (cambia el comando si cambias de mod de voicechat). */
public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue MUTE_ENABLED;
    public static final ForgeConfigSpec.ConfigValue<String> MUTE_COMMAND, UNMUTE_COMMAND;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> ROPE_COMMANDS;
    public static final ForgeConfigSpec.DoubleValue ROTATE_SPEED;
    public static final ForgeConfigSpec.IntValue ROTATE_TIMEOUT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("mute_dibujante");
        MUTE_ENABLED = b.comment("El dibujante va muteado mientras dibuja").define("activado", true);
        MUTE_COMMAND = b.comment("Comando (sin /) que se ejecuta al volverse dibujante. %player% = nombre del jugador")
                .define("comando_mute", "mute %player%");
        UNMUTE_COMMAND = b.comment("Comando (sin /) que se ejecuta al dejar de ser dibujante o al terminar la partida")
                .define("comando_unmute", "unmute %player%");
        b.pop();
        b.push("soga");
        ROPE_COMMANDS = b.comment("Comandos (sin /) que se ejecutan cuando un jugador agarra una soga. Vacío = no hace nada.",
                        "Placeholders: %player% = jugador, %team% = nombre del equipo, %letra% = letra del equipo.",
                        "Plantilla de 4; puedes añadir más líneas.")
                .defineList("comandos", List.of("say %player% hola", "", "", ""), o -> o instanceof String);
        b.pop();
        b.push("rotacion");
        ROTATE_SPEED = b.comment("Velocidad (bloques/tick) a la que caminan al rotar de sitio al resolver una palabra")
                .defineInRange("velocidad", 0.12, 0.02, 0.5);
        ROTATE_TIMEOUT = b.comment("Segundos máximos de la rotación; pasado ese tiempo se colocan en su sitio")
                .defineInRange("tiempo_maximo", 20, 3, 120);
        b.pop();
        SPEC = b.build();
    }

    /** Vuelve a leer config/ahorcado-common.toml del disco. */
    public static boolean reload() {
        try {
            var sets = net.minecraftforge.fml.config.ConfigTracker.INSTANCE.configSets().get(net.minecraftforge.fml.config.ModConfig.Type.COMMON);
            if (sets == null) return false;
            for (var mc : sets) {
                if (!com.ahorcado.AhorcadoMod.ID.equals(mc.getModId())) continue;
                com.electronwill.nightconfig.core.file.FileConfig fc = mc.getConfigData() instanceof com.electronwill.nightconfig.core.file.FileConfig x ? x : null;
                if (fc == null) continue;
                fc.load();
                SPEC.acceptConfig(mc.getConfigData());     // CommentedConfig (el mismo objeto, ya recargado)
                return true;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private CommonConfig() {}
}

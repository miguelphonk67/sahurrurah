package com.ahorcado.game;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.TeamArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import com.ahorcado.block.AtrilBlockEntity;
import com.ahorcado.entity.StationEntity;

public final class AhorcadoCommand {
    private AhorcadoCommand() {}

    private static void ok(CommandSourceStack s, String msg) { s.sendSuccess(() -> Component.literal(msg), true); }

    private static int setBoards(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c, boolean on) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (GameManager.I.isRunning()) { c.getSource().sendFailure(Component.literal("No se puede durante la partida.")); return 0; }
        int cnt = 0;
        for (Entity e : EntityArgument.getEntities(c, "entidades"))
            if (e instanceof com.ahorcado.entity.PizarraEntity pb) { pb.setEnabled(on); cnt++; }
        int n = cnt;
        ok(c.getSource(), n + " pizarra(s) " + (on ? "activadas." : "desactivadas.")); return cnt;
    }

    private static int setRopes(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c, boolean on) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        if (GameManager.I.isRunning()) { c.getSource().sendFailure(Component.literal("No se puede durante la partida.")); return 0; }
        int cnt = 0;
        for (Entity e : EntityArgument.getEntities(c, "entidades"))
            if (e instanceof com.ahorcado.entity.SogaEntity r) { r.setEnabled(on); cnt++; }
        int n = cnt;
        ok(c.getSource(), n + " soga(s) " + (on ? "activadas." : "desactivadas.")); return cnt;
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        GameManager g = GameManager.I;
        d.register(Commands.literal("ahorcado").requires(s -> s.hasPermission(2))
            .then(Commands.literal("start").executes(c -> {
                String err = g.start(c.getSource().getServer());
                if (err != null) { c.getSource().sendFailure(Component.literal(err)); return 0; }
                return 1;
            }))
            .then(Commands.literal("stop").executes(c -> { g.stop(c.getSource().getServer()); return 1; }))
            .then(Commands.literal("tiempo")
                .then(Commands.argument("segundos", IntegerArgumentType.integer(10, 86400)).executes(c -> {
                    g.cfg.durationSeconds = IntegerArgumentType.getInteger(c, "segundos"); g.cfg.save();
                    ok(c.getSource(), "Tiempo de partida: " + g.cfg.durationSeconds + " s"); return 1; })))
            .then(Commands.literal("palabras")
                .then(Commands.literal("add").then(Commands.argument("palabra", StringArgumentType.greedyString()).executes(c -> {
                    g.cfg.words.add(StringArgumentType.getString(c, "palabra").trim()); g.cfg.save();
                    ok(c.getSource(), "Palabra añadida. Total: " + g.cfg.words.size()); return 1; })))
                .then(Commands.literal("remove").then(Commands.argument("palabra", StringArgumentType.greedyString()).executes(c -> {
                    String w = StringArgumentType.getString(c, "palabra").trim();
                    boolean r = g.cfg.words.removeIf(x -> x.equalsIgnoreCase(w)); g.cfg.save();
                    if (!r) { c.getSource().sendFailure(Component.literal("No existe esa palabra.")); return 0; }
                    ok(c.getSource(), "Palabra eliminada."); return 1; })))
                .then(Commands.literal("list").executes(c -> { ok(c.getSource(), String.join(", ", g.cfg.words)); return 1; }))
                .then(Commands.literal("clear").executes(c -> { g.cfg.words.clear(); g.cfg.save(); ok(c.getSource(), "Lista vaciada."); return 1; })))
            .then(Commands.literal("equipo")
                .then(Commands.literal("add").then(Commands.argument("team", TeamArgument.team()).executes(c -> {
                    String n = TeamArgument.getTeam(c, "team").getName();
                    if (!g.cfg.teams.contains(n)) g.cfg.teams.add(n); g.cfg.save();
                    ok(c.getSource(), "Equipo añadido: " + n + " (letra " + g.letterChar(n) + ")"); return 1; })
                    .then(Commands.argument("letra", StringArgumentType.word()).executes(c -> {
                        String n = TeamArgument.getTeam(c, "team").getName();
                        String l = StringArgumentType.getString(c, "letra").toUpperCase();
                        if (l.length() != 1 || l.charAt(0) < 'A' || l.charAt(0) > 'Z') { c.getSource().sendFailure(Component.literal("La letra debe ser A-Z.")); return 0; }
                        if (!g.cfg.teams.contains(n)) g.cfg.teams.add(n);
                        g.setLetter(n, l.charAt(0) - 'A'); g.cfg.save();
                        ok(c.getSource(), "Equipo añadido: " + n + " (letra " + l + ")"); return 1; }))))
                .then(Commands.literal("remove").then(Commands.argument("team", TeamArgument.team()).executes(c -> {
                    g.cfg.teams.remove(TeamArgument.getTeam(c, "team").getName()); g.cfg.save();
                    ok(c.getSource(), "Equipo quitado."); return 1; })))
                .then(Commands.literal("list").executes(c -> { ok(c.getSource(), "Equipos: " + g.cfg.teams); return 1; })))
            .then(Commands.literal("vincular")   // pizarras y máquinas -> equipo
                .then(Commands.argument("entidades", EntityArgument.entities())
                    .then(Commands.argument("team", TeamArgument.team()).executes(c -> {
                        String n = TeamArgument.getTeam(c, "team").getName();
                        int cnt = 0;
                        for (Entity e : EntityArgument.getEntities(c, "entidades"))
                            if (e instanceof StationEntity se) { se.setTeamName(n); cnt++; }
                        ok(c.getSource(), cnt + " estación(es) vinculadas a " + n); return cnt; }))))
            .then(Commands.literal("pizarra")    // activar / desactivar pizarras (solo fuera de partida)
                .then(Commands.literal("activar").then(Commands.argument("entidades", EntityArgument.entities()).executes(c -> setBoards(c, true))))
                .then(Commands.literal("desactivar").then(Commands.argument("entidades", EntityArgument.entities()).executes(c -> setBoards(c, false)))))
            .then(Commands.literal("soga")       // activar / desactivar la interacción de las sogas (solo fuera de partida)
                .then(Commands.literal("activar").then(Commands.argument("entidades", EntityArgument.entities()).executes(c -> setRopes(c, true))))
                .then(Commands.literal("desactivar").then(Commands.argument("entidades", EntityArgument.entities()).executes(c -> setRopes(c, false)))))
            .then(Commands.literal("reload").executes(c -> { ok(c.getSource(), g.reloadConfig()); return 1; }))
            .then(Commands.literal("rotar")      // giro exacto de pizarras/máquinas/sogas (grados)
                .then(Commands.argument("entidades", EntityArgument.entities())
                    .then(Commands.argument("grados", FloatArgumentType.floatArg()).executes(c -> {
                        float deg = FloatArgumentType.getFloat(c, "grados"); int cnt = 0;
                        for (Entity e : EntityArgument.getEntities(c, "entidades"))
                            if (e instanceof StationEntity) { e.setYRot(deg); e.yRotO = deg; cnt++; }
                        ok(c.getSource(), cnt + " estación(es) giradas a " + deg + "°"); return cnt; }))))
            .then(Commands.literal("tamano_equipo").then(Commands.argument("n", IntegerArgumentType.integer(1, 5)).executes(c -> {
                g.cfg.teamSize = IntegerArgumentType.getInteger(c, "n"); g.cfg.save();
                ok(c.getSource(), "Jugadores por equipo: " + g.cfg.teamSize); return 1; })))
            .then(Commands.literal("soga")
                .then(Commands.literal("reiniciar").executes(c -> {
                    g.resetRopes(c.getSource().getServer()); ok(c.getSource(), "Sogas reiniciadas y jugadores liberados."); return 1; }))
                .then(Commands.literal("liberar").then(Commands.argument("jugadores", EntityArgument.players()).executes(c -> {
                    int n = 0;
                    for (net.minecraft.server.level.ServerPlayer sp : EntityArgument.getPlayers(c, "jugadores")) { com.ahorcado.entity.SogaEntity.unfreeze(sp); n++; }
                    ok(c.getSource(), n + " jugador(es) liberados."); return n; }))))
            .then(Commands.literal("atril")      // bloque atril -> equipo
                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                    .then(Commands.argument("team", TeamArgument.team()).executes(c -> {
                        BlockPos p = BlockPosArgument.getLoadedBlockPos(c, "pos");
                        if (!(c.getSource().getLevel().getBlockEntity(p) instanceof AtrilBlockEntity be)) {
                            c.getSource().sendFailure(Component.literal("No hay un atril en esa posición.")); return 0; }
                        be.setTeamName(TeamArgument.getTeam(c, "team").getName());
                        ok(c.getSource(), "Atril vinculado."); return 1; }))))
            .then(Commands.literal("penalizar")
                .then(Commands.argument("team", TeamArgument.team())
                    .then(Commands.argument("puntos", IntegerArgumentType.integer(1)).executes(c -> {
                        g.penalize(c.getSource().getServer(), TeamArgument.getTeam(c, "team").getName(), IntegerArgumentType.getInteger(c, "puntos"));
                        return 1; }))))
            .then(Commands.literal("puntos").executes(c -> {
                for (GameManager.TeamState t : g.allStates()) ok(c.getSource(), t.name + ": " + t.score);
                return 1; }))
            .then(Commands.literal("eliminados").then(Commands.argument("n", IntegerArgumentType.integer(0, 20)).executes(c -> {
                g.cfg.eliminatedCount = IntegerArgumentType.getInteger(c, "n"); g.cfg.save();
                ok(c.getSource(), "Se eliminan " + g.cfg.eliminatedCount + " equipos al final."); return 1; })))
            .then(Commands.literal("comando_eliminacion").then(Commands.argument("cmd", StringArgumentType.greedyString()).executes(c -> {
                g.cfg.eliminationCommand = StringArgumentType.getString(c, "cmd"); g.cfg.save();
                ok(c.getSource(), "Comando de eliminación guardado (usa %player%)."); return 1; })))
            .then(Commands.literal("penalizacion_chat").then(Commands.argument("puntos", IntegerArgumentType.integer(0)).executes(c -> {
                g.cfg.chatPenaltyPoints = IntegerArgumentType.getInteger(c, "puntos"); g.cfg.save();
                ok(c.getSource(), "Penalización por chat: " + g.cfg.chatPenaltyPoints); return 1; })))
        );
    }
}

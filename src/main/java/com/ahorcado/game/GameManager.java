package com.ahorcado.game;

import com.ahorcado.ModRegistry;
import com.ahorcado.entity.MaquinaEntity;
import com.ahorcado.entity.PizarraEntity;
import com.ahorcado.entity.StationEntity;
import com.ahorcado.net.ModNetwork;
import com.ahorcado.net.Packets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import com.ahorcado.entity.SogaEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Team;
import net.minecraftforge.network.PacketDistributor;

import java.text.Normalizer;
import java.util.*;

/** Lógica de la partida (solo servidor). */
public final class GameManager {
    public static final GameManager I = new GameManager();

    public final GameConfig cfg = GameConfig.load();

    public static final class TeamState {
        public final String name;
        public String word = "";
        public final Set<Character> guessed = new LinkedHashSet<>();
        public int score;
        public UUID drawer;
        public String mutedName = "";
        public final List<UUID> order = new ArrayList<>();      // orden de asientos (0 = asiento del dibujante)
        public final List<Vec3> seats = new ArrayList<>();
        public boolean rotating;
        public int rotTicks;
        public final Map<UUID, Vec3> targets = new LinkedHashMap<>();
        public final Set<UUID> drew = new HashSet<>();
        TeamState(String n) { name = n; }
    }

    private final Map<String, TeamState> states = new LinkedHashMap<>();
    private boolean running;
    private int ticksLeft, ticksTotal;
    private ServerBossEvent bar;
    private int linger;               // ticks que el HUD sigue visible tras terminar
    private final Random rnd = new Random();

    private GameManager() {}

    // ---------- utilidades ----------
    public boolean isRunning() { return running; }

    public static String normalize(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.trim().toUpperCase(Locale.ROOT).toCharArray()) {
            if (c == 'Ñ') { sb.append(c); continue; }
            sb.append(Normalizer.normalize(String.valueOf(c), Normalizer.Form.NFD).replaceAll("\\p{M}", ""));
        }
        return sb.toString();
    }

    public static boolean isLetter(char c) { return (c >= 'A' && c <= 'Z') || c == 'Ñ'; }

    public static String key(Level l, BlockPos p) {
        return l.dimension().location() + "|" + p.getX() + "|" + p.getY() + "|" + p.getZ();
    }

    public TeamState stateOf(ServerPlayer p) {
        Team t = p.getTeam();
        return t == null ? null : states.get(t.getName());
    }

    public Collection<TeamState> allStates() { return states.values(); }

    // ---------- staff / guardias: ven el HUD del equipo cuyas zonas tienen cerca ----------
    private final Map<UUID, String> spectating = new HashMap<>();

    private TeamState viewState(ServerPlayer p) {
        TeamState st = stateOf(p);
        if (st != null) return st;
        String t = spectating.get(p.getUUID());
        return t == null ? null : states.get(t);
    }

    private boolean isStaff(ServerPlayer p) {
        Team t = p.getTeam();
        if (t == null || cfg.staffTeams == null) return false;
        for (String n : cfg.staffTeams) if (n != null && n.equalsIgnoreCase(t.getName())) return true;
        return false;
    }

    private void updateSpectators(MinecraftServer s) {
        spectating.clear();
        double r = Math.max(1, cfg.staffViewRadius);
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            if (stateOf(p) != null || !isStaff(p)) continue;
            StationEntity best = null;
            double bd = Double.MAX_VALUE;
            for (StationEntity e : p.level().getEntitiesOfClass(StationEntity.class, p.getBoundingBox().inflate(r), e -> states.containsKey(e.getTeamName()))) {
                double d = p.distanceToSqr(e);
                if (d < bd) { bd = d; best = e; }
            }
            if (best != null && bd <= r * r) spectating.put(p.getUUID(), best.getTeamName());
            sendPattern(p);
        }
    }

    /** Recarga ahorcado.json y ahorcado-common.toml desde el disco. */
    public String reloadConfig() {
        StringBuilder sb = new StringBuilder();
        GameConfig n = GameConfig.tryLoad();
        if (n == null) sb.append("ahorcado.json no se pudo leer (revisa el formato; no se aplicó nada). ");
        else { cfg.copyFrom(n); sb.append("ahorcado.json recargado (").append(cfg.words.size()).append(" palabras). "); }
        sb.append(CommonConfig.reload() ? "ahorcado-common.toml recargado." : "No se pudo recargar el .toml.");
        return sb.toString();
    }

    private List<ServerPlayer> members(MinecraftServer s, String team) {
        List<ServerPlayer> out = new ArrayList<>();
        PlayerTeam pt = s.getScoreboard().getPlayerTeam(team);
        if (pt == null) return out;
        for (String n : pt.getPlayers()) {
            ServerPlayer p = s.getPlayerList().getPlayerByName(n);
            if (p != null) out.add(p);
        }
        out.sort(Comparator.comparing(p -> p.getGameProfile().getName()));
        return out;
    }

    private void tell(ServerPlayer p, String msg) { p.sendSystemMessage(Component.literal(msg).withStyle(ChatFormatting.YELLOW)); }

    private void tellTeam(MinecraftServer s, String team, String msg) { for (ServerPlayer p : members(s, team)) tell(p, msg); }

    private void broadcast(MinecraftServer s, String msg) {
        s.getPlayerList().broadcastSystemMessage(Component.literal(msg).withStyle(ChatFormatting.GOLD), false);
    }

    private static String pattern(TeamState st) {
        StringBuilder sb = new StringBuilder();
        for (char c : st.word.toCharArray()) {
            if (!isLetter(c)) sb.append("  ");
            else sb.append(st.guessed.contains(c) ? c : '_').append(' ');
        }
        return sb.toString().trim();
    }

    private static String used(TeamState st) {
        StringBuilder sb = new StringBuilder();
        for (char c : st.guessed) sb.append(c);
        return sb.toString();
    }

    private boolean solved(TeamState st) {
        for (char c : st.word.toCharArray()) if (isLetter(c) && !st.guessed.contains(c)) return false;
        return true;
    }

    // ---------- permisos de las estaciones ----------
    public boolean canDraw(ServerPlayer p, PizarraEntity board) {
        if (!board.isEnabled()) return false;
        if (!running) return p.hasPermissions(2);          // fuera de partida solo OPs (pruebas)
        TeamState st = stateOf(p);
        return st != null && !st.rotating && p.getUUID().equals(st.drawer) && st.name.equals(board.getTeamName());
    }

    public boolean canType(ServerPlayer p, MaquinaEntity m) {
        TeamState st = stateOf(p);
        return running && st != null && !p.getUUID().equals(st.drawer) && st.name.equals(m.getTeamName());
    }

    // ---------- partida ----------
    public String start(MinecraftServer s) {
        if (running) return "Ya hay una partida en curso.";
        if (cfg.words.stream().noneMatch(w -> !normalize(w).isBlank())) return "No hay palabras. Usa /ahorcado palabras add <palabra>.";
        states.clear();
        for (String t : cfg.teams) if (s.getScoreboard().getPlayerTeam(t) != null) states.put(t, new TeamState(t));
        if (states.isEmpty()) return "No hay equipos. Usa /ahorcado equipo add <equipo>.";
        for (ServerLevel lvl : s.getAllLevels())
            for (Entity e : lvl.getAllEntities())
                if (e instanceof PizarraEntity pb && states.containsKey(pb.getTeamName())) pb.setEnabled(true);
        releaseHolders(s);   // los jugadores de las sogas quedan libres al empezar
        running = true;
        ticksTotal = Math.max(200, cfg.durationSeconds * 20);
        ticksLeft = ticksTotal;
        bar = new ServerBossEvent(Component.literal("Ahorcado"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
        broadcast(s, "¡Empieza el Ahorcado! Tiempo: " + fmt(ticksTotal));
        for (TeamState st : states.values()) { initSeats(s, st); newRound(s, st); }
        refreshBar(s);
        sendHud(s);
        return null;
    }

    public void stop(MinecraftServer s) {
        if (!running) return;
        running = false;
        for (TeamState st : states.values()) unmuteDrawer(s, st);
        if (bar != null) bar.removeAllPlayers();
        for (ServerPlayer pl : s.getPlayerList().getPlayers()) sendPattern(pl);
        broadcast(s, "Partida de Ahorcado cancelada.");
        linger = 0;
        sendHudOff(s);
    }

    private void newRound(MinecraftServer s, TeamState st) {
        List<String> pool = cfg.words.stream().map(GameManager::normalize).filter(w -> !w.isBlank()).toList();
        String w;
        do { w = pool.get(rnd.nextInt(pool.size())); } while (pool.size() > 1 && w.equals(st.word));
        st.word = w;
        st.guessed.clear();

        unmuteDrawer(s, st);
        List<ServerPlayer> m = members(s, st.name);
        st.drawer = st.order.isEmpty() ? null : st.order.get(0);
        if (st.drawer == null) for (ServerPlayer p : m) if (!st.drew.contains(p.getUUID())) { st.drawer = p.getUUID(); break; }
        if (st.drawer == null) {                       // todos ya dibujaron: empieza otra vuelta
            st.drew.clear();
            if (!m.isEmpty()) st.drawer = m.get(0).getUUID();
        }
        if (st.drawer != null) {
            st.drew.add(st.drawer);
            for (ServerPlayer p : m) if (p.getUUID().equals(st.drawer)) { muteDrawer(s, st, p.getGameProfile().getName()); break; }
        }

        clearBoards(s, st.name);

        for (ServerPlayer p : m) {
            if (p.getUUID().equals(st.drawer)) tell(p, "Eres el DIBUJANTE (muteado): mira la palabra en el atril y dibújala en la pizarra (sin escribir).");
            else tell(p, "Adivina la palabra letra por letra en la máquina de escribir.");
            sendPattern(p);
        }
    }

    public void guess(ServerPlayer p, char raw, int machineId) {
        TeamState st = stateOf(p);
        if (!running) { p.displayClientMessage(Component.literal("No hay una partida en curso."), true); return; }
        if (st == null) { p.displayClientMessage(Component.literal("No estás en ningún equipo de la partida."), true); return; }
        if (st.rotating) return;
        if (p.getUUID().equals(st.drawer)) { p.displayClientMessage(Component.literal("El dibujante no puede escribir."), true); return; }
        // Se valida la máquina que el jugador tiene abierta (no una búsqueda por cercanía)
        if (!(p.level().getEntity(machineId) instanceof MaquinaEntity mq)) { p.displayClientMessage(Component.literal("Esa máquina ya no existe."), true); return; }
        if (p.distanceToSqr(mq) > 20 * 20) { p.displayClientMessage(Component.literal("Estás muy lejos de la máquina."), true); return; }
        if (!st.name.equals(mq.getTeamName())) {
            String mt = mq.getTeamName().isEmpty() ? "ningún equipo (usa /ahorcado vincular)" : "el equipo " + mq.getTeamName();
            p.displayClientMessage(Component.literal("Esta máquina está vinculada a " + mt + " y tú eres del equipo " + st.name + "."), true);
            return;
        }
        char c = normalize(String.valueOf(raw)).isEmpty() ? ' ' : normalize(String.valueOf(raw)).charAt(0);
        if (!isLetter(c)) return;
        playAt(mq, ModRegistry.MAQUINA_SND.get(), 1.0f);      // suena con cada letra escrita, bien o mal
        if (st.guessed.contains(c)) return;

        MinecraftServer s = p.getServer();
        st.guessed.add(c);
        String who = p.getGameProfile().getName();
        if (st.word.indexOf(c) >= 0) {
            playAt(mq, ModRegistry.BELL.get(), 1.5f);          // una sola vez, aunque la letra se repita en la palabra
            st.score += 1;
            tellTeam(s, st.name, who + " acertó la letra " + c + " (+1). Puntos: " + st.score);
        } else {
            st.score -= 1;
            tellTeam(s, st.name, who + " falló con la letra " + c + " (-1). Puntos: " + st.score);
        }
        if (solved(st)) {
            tellTeam(s, st.name, "¡Palabra completada! Era: " + st.word + ".");
            for (ServerPlayer m : members(s, st.name)) sendPattern(m);    // la palabra se ve COMPLETA durante la rotación
            beginRotation(s, st);
        } else {
            for (ServerPlayer m : members(s, st.name)) sendPattern(m);
        }
        sendHud(s);
    }

    private void playAt(Entity e, net.minecraft.sounds.SoundEvent snd, float vol) {
        e.level().playSound(null, e.getX(), e.getY(), e.getZ(), snd, net.minecraft.sounds.SoundSource.PLAYERS, vol, 1f);
    }

    public void sendPattern(ServerPlayer p) {
        TeamState st = viewState(p);
        Packets.Pattern pk = new Packets.Pattern(st == null || !running ? "" : pattern(st), st == null || !running ? "" : used(st));
        ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), pk);
    }

    /** Atril (bloque): solo el dibujante del equipo vinculado ve la palabra. */
    public void openAtril(ServerPlayer p, String team) {
        TeamState st = stateOf(p);
        if (running && st != null && st.name.equals(team) && p.getUUID().equals(st.drawer)) {
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.ShowWord(st.word));
        } else if (!running && p.hasPermissions(2) && !team.isEmpty()) {
            TeamState any = states.get(team);
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new Packets.ShowWord(any != null ? any.word : "PRUEBA"));
        } else {
            p.displayClientMessage(Component.literal("Solo el dibujante de este equipo puede ver la palabra."), true);
        }
    }

    // ---------- mute del dibujante ----------
    private void runMute(MinecraftServer s, String cmd, String player) {
        if (!CommonConfig.MUTE_ENABLED.get() || cmd == null || cmd.isBlank()) return;
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), cmd.replace("%player%", player));
    }

    private void muteDrawer(MinecraftServer s, TeamState st, String name) {
        st.mutedName = name;
        runMute(s, CommonConfig.MUTE_COMMAND.get(), name);
    }

    private void unmuteDrawer(MinecraftServer s, TeamState st) {
        if (st.mutedName.isEmpty()) return;
        runMute(s, CommonConfig.UNMUTE_COMMAND.get(), st.mutedName);
        st.mutedName = "";
    }

    public void penalize(MinecraftServer s, String team, int pts) {
        TeamState st = states.get(team);
        if (st == null) return;
        st.score -= pts;
        tellTeam(s, team, "Penalización de -" + pts + " puntos para el equipo. Puntos: " + st.score);
        sendHud(s);
    }

    /** Trampa: escribir en el chat durante la partida. Devuelve true si hay que cancelar el mensaje. */
    public boolean onChat(ServerPlayer p, String raw) {
        if (!running || cfg.chatPenaltyPoints <= 0 || p.hasPermissions(2)) return false;
        TeamState st = stateOf(p);
        if (st == null || raw.chars().noneMatch(Character::isLetter)) return false;
        penalize(p.getServer(), st.name, cfg.chatPenaltyPoints);
        return true;
    }

    public void onLogin(ServerPlayer p) {
        if (running && bar != null && stateOf(p) != null) { bar.addPlayer(p); sendPattern(p); }
        if (running || linger > 0) sendHud(p.getServer());
        if (running) { TeamState st = stateOf(p); if (st != null && p.getGameProfile().getName().equals(st.mutedName)) runMute(p.getServer(), CommonConfig.MUTE_COMMAND.get(), st.mutedName); }
    }

    // ---------- tiempo ----------
    public void tick(MinecraftServer s) {
        if (!running) {
            if (linger > 0 && --linger == 0) sendHudOff(s);
            return;
        }
        ticksLeft--;
        if (ticksLeft % 20 == 0) refreshBar(s);
        if (ticksLeft % 10 == 0) { updateSpectators(s); sendHud(s); }
        tickRotation(s);
        if (ticksLeft <= 0) finish(s);
    }

    private static String fmt(int ticks) {
        int sec = Math.max(0, ticks / 20);
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }

    private void refreshBar(MinecraftServer s) {
        bar.setName(Component.literal("Ahorcado - " + fmt(ticksLeft)));
        bar.setProgress(Math.max(0f, Math.min(1f, (float) ticksLeft / ticksTotal)));
        for (TeamState st : states.values()) for (ServerPlayer p : members(s, st.name)) bar.addPlayer(p);
    }

    private void finish(MinecraftServer s) {
        running = false;
        for (TeamState st : states.values()) unmuteDrawer(s, st);
        List<TeamState> rank = new ArrayList<>(states.values());
        rank.sort(Comparator.comparingInt((TeamState t) -> t.score).reversed());
        for (ServerPlayer pl : s.getPlayerList().getPlayers()) sendPattern(pl);
        broadcast(s, "===== FIN DEL AHORCADO =====");
        int pos = 1;
        for (TeamState t : rank) broadcast(s, (pos++) + ". " + t.name + ": " + t.score + " puntos");

        int n = Math.min(cfg.eliminatedCount, Math.max(0, rank.size() - 1));
        for (TeamState t : rank.subList(rank.size() - n, rank.size())) {
            broadcast(s, "Equipo eliminado: " + t.name);
            PlayerTeam pt = s.getScoreboard().getPlayerTeam(t.name);
            if (pt == null || cfg.eliminationCommand.isBlank()) continue;
            for (String player : new ArrayList<>(pt.getPlayers()))
                s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                        cfg.eliminationCommand.replace("%player%", player));
        }
        bar.removeAllPlayers();
        linger = 600;       // el scoreboard final se queda 30 s
        sendHud(s);
    }

    // ---------- letras de equipo ----------
    public int letterOf(String team) {
        Integer l = cfg.letters.get(team);
        if (l != null) return l;
        Set<Integer> usedL = new HashSet<>(cfg.letters.values());
        int i = 0;
        while (usedL.contains(i) && i < 25) i++;
        cfg.letters.put(team, i);
        cfg.save();
        return i;
    }

    public void setLetter(String team, int letter) {
        cfg.letters.put(team, Math.max(0, Math.min(25, letter)));
        cfg.save();
    }

    public char letterChar(String team) { return (char) ('A' + letterOf(team)); }

    // ---------- sogas ----------
    /** Devuelve true si el jugador queda agarrado a la soga (entra al equipo). */
    public boolean interactRope(ServerPlayer p, String team) {
        MinecraftServer s = p.getServer();
        PlayerTeam pt = team.isEmpty() ? null : s.getScoreboard().getPlayerTeam(team);
        if (pt == null) { tell(p, "Esta soga no está vinculada a ningún equipo."); return false; }
        if (running && !p.hasPermissions(2)) { tell(p, "No puedes agarrar una soga con la partida en curso."); return false; }
        var slow = p.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        if (slow != null && slow.getAmplifier() >= 200) { tell(p, "Ya estás agarrando una soga."); return false; }
        String me = p.getScoreboardName();
        char L = letterChar(team);
        boolean member = p.getTeam() != null && p.getTeam().getName().equals(team);
        if (!member) {
            if (pt.getPlayers().size() >= cfg.teamSize) { tell(p, "Equipo " + L + " lleno (" + cfg.teamSize + "/" + cfg.teamSize + ")."); return false; }
            s.getScoreboard().addPlayerToTeam(me, pt);     // si estaba en otro equipo, lo deja
        }
        tellTeam(s, team, me + " agarró una soga del Equipo " + L + " (" + pt.getPlayers().size() + "/" + cfg.teamSize + ").");
        return true;
    }

    public void runRopeCommands(ServerPlayer p, String team) {
        MinecraftServer s = p.getServer();
        for (String cmd : CommonConfig.ROPE_COMMANDS.get()) {
            if (cmd == null || cmd.isBlank()) continue;
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(),
                    cmd.replace("%player%", p.getGameProfile().getName()).replace("%team%", team)
                       .replace("%letra%", String.valueOf(letterChar(team))));
        }
    }

    private void forEachRope(MinecraftServer s, java.util.function.Consumer<SogaEntity> c) {
        for (ServerLevel l : s.getAllLevels()) for (Entity e : l.getAllEntities()) if (e instanceof SogaEntity r) c.accept(r);
    }
    public void releaseHolders(MinecraftServer s) { forEachRope(s, r -> r.freeHolder(s)); }
    public void resetRopes(MinecraftServer s) { forEachRope(s, r -> r.reset(s)); }

    // ---------- rotación de roles (estilo UNO): caminan al puesto del siguiente, sin tp ----------
    private PizarraEntity findBoard(MinecraftServer s, String team) {
        for (ServerLevel l : s.getAllLevels())
            for (Entity e : l.getAllEntities()) if (e instanceof PizarraEntity b && team.equals(b.getTeamName())) return b;
        return null;
    }

    /** Los asientos son donde está cada jugador al empezar; el asiento 0 (dibujante) es el más cercano a la pizarra. */
    private void initSeats(MinecraftServer s, TeamState st) {
        List<ServerPlayer> m = members(s, st.name);
        PizarraEntity board = findBoard(s, st.name);
        if (board != null) m.sort(Comparator.comparingDouble(p -> p.distanceToSqr(board)));
        st.order.clear();
        st.seats.clear();
        st.rotating = false;
        for (ServerPlayer p : m) { st.order.add(p.getUUID()); st.seats.add(p.position()); }
    }

    private void clearBoards(MinecraftServer s, String team) {
        for (ServerLevel lvl : s.getAllLevels())
            for (Entity e : lvl.getAllEntities())
                if (e instanceof PizarraEntity b && team.equals(b.getTeamName())) b.clearAndSync();
    }

    private void beginRotation(MinecraftServer s, TeamState st) {
        clearBoards(s, st.name);      // al pasar el turno se borra el dibujo anterior
        st.rotating = true;
        st.rotTicks = 0;
        st.targets.clear();
        if (st.order.size() > 1) {
            Collections.rotate(st.order, -1);     // el del asiento 1 pasa al 0 (dibujante), etc.
            for (int i = 0; i < st.order.size(); i++) st.targets.put(st.order.get(i), st.seats.get(i));
            tellTeam(s, st.name, "¡Rotación! Cada jugador avanza un puesto y el siguiente será el dibujante.");
        }
    }

    private void tickRotation(MinecraftServer s) {
        double speed = CommonConfig.ROTATE_SPEED.get();
        int maxTicks = CommonConfig.ROTATE_TIMEOUT.get() * 20;
        for (TeamState st : states.values()) {
            if (!st.rotating) continue;
            st.rotTicks++;
            for (Iterator<Map.Entry<UUID, Vec3>> it = st.targets.entrySet().iterator(); it.hasNext(); ) {
                Map.Entry<UUID, Vec3> e = it.next();
                ServerPlayer p = s.getPlayerList().getPlayer(e.getKey());
                Vec3 t = e.getValue();
                if (p == null) { it.remove(); continue; }
                if (st.rotTicks > maxTicks) { p.teleportTo((ServerLevel) p.level(), t.x, t.y, t.z, p.getYRot(), p.getXRot()); it.remove(); continue; }
                double dx = t.x - p.getX(), dz = t.z - p.getZ(), d = Math.sqrt(dx * dx + dz * dz);
                if (d < 0.4) {
                    p.setDeltaMovement(0, p.getDeltaMovement().y, 0);
                    p.hurtMarked = true;
                    it.remove();
                } else {
                    p.setDeltaMovement(dx / d * speed, p.getDeltaMovement().y, dz / d * speed);
                    p.hurtMarked = true;
                }
            }
            if (st.targets.isEmpty()) { st.rotating = false; newRound(s, st); sendHud(s); }
        }
    }

    // ---------- HUD ----------
    public void sendHud(MinecraftServer s) {
        List<TeamState> rank = new ArrayList<>(states.values());
        rank.sort(Comparator.comparingInt((TeamState t) -> t.score).reversed());
        int[] ls = new int[rank.size()], sc = new int[rank.size()];
        for (int i = 0; i < rank.size(); i++) { ls[i] = letterOf(rank.get(i).name); sc[i] = rank.get(i).score; }
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            TeamState st = viewState(p);
            List<String> names = new ArrayList<>();
            String drawerName = "";
            int letter = -1;
            if (st != null) {
                letter = letterOf(st.name);
                for (ServerPlayer m : members(s, st.name)) {
                    names.add(m.getGameProfile().getName());
                    if (m.getUUID().equals(st.drawer)) drawerName = m.getGameProfile().getName();
                }
            }
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p),
                    new Packets.Hud(true, letter, Math.min(5, cfg.teamSize), names, drawerName, ls, sc));
        }
    }

    public void sendHudOff(MinecraftServer s) {
        Packets.Hud off = new Packets.Hud(false, -1, 5, List.of(), "", new int[0], new int[0]);
        for (ServerPlayer p : s.getPlayerList().getPlayers())
            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), off);
    }
}

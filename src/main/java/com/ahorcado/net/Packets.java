package com.ahorcado.net;

import com.ahorcado.Board;
import com.ahorcado.client.ClientHooks;
import com.ahorcado.entity.PizarraEntity;
import com.ahorcado.game.GameManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public final class Packets {
    private Packets() {}

    /** S2C: abre la pizarra (board=true) o la máquina de escribir. */
    public record OpenScreen(int id, boolean board) {
        public static void encode(OpenScreen p, FriendlyByteBuf b) { b.writeVarInt(p.id); b.writeBoolean(p.board); }
        public static OpenScreen decode(FriendlyByteBuf b) { return new OpenScreen(b.readVarInt(), b.readBoolean()); }
        public static void handle(OpenScreen p, Supplier<NetworkEvent.Context> s) {
            var c = s.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openScreen(p.id, p.board)));
            c.setPacketHandled(true);
        }
    }

    /** S2C: abre la pantallita del atril con la palabra. */
    public record ShowWord(String word) {
        public static void encode(ShowWord p, FriendlyByteBuf b) { b.writeUtf(p.word, 64); }
        public static ShowWord decode(FriendlyByteBuf b) { return new ShowWord(b.readUtf(64)); }
        public static void handle(ShowWord p, Supplier<NetworkEvent.Context> s) {
            var c = s.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.openAtril(p.word)));
            c.setPacketHandled(true);
        }
    }

    /** S2C: progreso de la palabra ("_ A _ _") y letras ya usadas. */
    public record Pattern(String pattern, String used) {
        public static void encode(Pattern p, FriendlyByteBuf b) { b.writeUtf(p.pattern, 256); b.writeUtf(p.used, 64); }
        public static Pattern decode(FriendlyByteBuf b) { return new Pattern(b.readUtf(256), b.readUtf(64)); }
        public static void handle(Pattern p, Supplier<NetworkEvent.Context> s) {
            var c = s.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.setPattern(p.pattern, p.used)));
            c.setPacketHandled(true);
        }
    }

    /** C2S: letra pulsada en la máquina. */
    public record Guess(char letter, int machineId) {
        public static void encode(Guess p, FriendlyByteBuf b) { b.writeChar(p.letter); b.writeVarInt(p.machineId); }
        public static Guess decode(FriendlyByteBuf b) { return new Guess(b.readChar(), b.readVarInt()); }
        public static void handle(Guess p, Supplier<NetworkEvent.Context> s) {
            var c = s.get();
            c.enqueueWork(() -> {
                ServerPlayer pl = c.getSender();
                if (pl != null) GameManager.I.guess(pl, p.letter, p.machineId);
            });
            c.setPacketHandled(true);
        }
    }

    /** Trazo en la pizarra. value: 0 borrar, 1..14 color, -1 limpiar todo. Va en ambas direcciones. */
    public record Draw(int id, int value, int[] cells) {
        public static void encode(Draw p, FriendlyByteBuf b) { b.writeVarInt(p.id); b.writeVarInt(p.value + 1); b.writeVarIntArray(p.cells); }
        public static Draw decode(FriendlyByteBuf b) { return new Draw(b.readVarInt(), b.readVarInt() - 1, b.readVarIntArray(2048)); }
        public static void handle(Draw p, Supplier<NetworkEvent.Context> s) {
            var c = s.get();
            if (c.getDirection().getReceptionSide().isServer()) {
                c.enqueueWork(() -> {
                    ServerPlayer pl = c.getSender();
                    if (pl == null || p.value < -1 || p.value > Board.PALETTE.length) return;
                    if (p.value == -1 && !pl.hasPermissions(2)) return;      // borrar todo: solo OP
                    Entity e = pl.level().getEntity(p.id);
                    if (e instanceof PizarraEntity b && pl.distanceToSqr(b) < 400 && GameManager.I.canDraw(pl, b)) {
                        Board.apply(b.pixels, p.value, p.cells);
                        ModNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> b), new Draw(p.id, p.value, p.cells));
                    }
                });
            } else {
                c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.draw(p.id, p.value, p.cells)));
            }
            c.setPacketHandled(true);
        }
    }

    /** S2C: datos del HUD (panel del equipo + scoreboard). */
    public record Hud(boolean active, int letter, int slots, List<String> members, String drawer, int[] letters, int[] scores) {
        public static void encode(Hud p, FriendlyByteBuf b) {
            b.writeBoolean(p.active); b.writeVarInt(p.letter + 1); b.writeVarInt(p.slots);
            b.writeVarInt(p.members.size());
            for (String m : p.members) b.writeUtf(m, 32);
            b.writeUtf(p.drawer, 32);
            b.writeVarIntArray(p.letters); b.writeVarIntArray(p.scores);
        }
        public static Hud decode(FriendlyByteBuf b) {
            boolean a = b.readBoolean(); int l = b.readVarInt() - 1, s = b.readVarInt();
            int n = Math.min(b.readVarInt(), 16);
            List<String> m = new ArrayList<>();
            for (int i = 0; i < n; i++) m.add(b.readUtf(32));
            return new Hud(a, l, s, m, b.readUtf(32), b.readVarIntArray(32), b.readVarIntArray(32));
        }
        public static void handle(Hud p, Supplier<NetworkEvent.Context> s) {
            var c = s.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                    ClientHooks.setHud(p.active, p.letter, p.slots, p.members, p.drawer, p.letters, p.scores)));
            c.setPacketHandled(true);
        }
    }

    /** S2C: dibujo completo de la pizarra. */
    public record BoardFull(int id, byte[] data) {
        public static void encode(BoardFull p, FriendlyByteBuf b) { b.writeVarInt(p.id); b.writeByteArray(p.data); }
        public static BoardFull decode(FriendlyByteBuf b) { return new BoardFull(b.readVarInt(), b.readByteArray(Board.W * Board.H)); }
        public static void handle(BoardFull p, Supplier<NetworkEvent.Context> s) {
            var c = s.get();
            c.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.fullBoard(p.id, p.data)));
            c.setPacketHandled(true);
        }
    }
}

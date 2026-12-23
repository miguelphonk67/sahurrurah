package com.ahorcado.net;

import com.ahorcado.AhorcadoMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String V = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(AhorcadoMod.ID, "main"), () -> V, V::equals, V::equals);

    public static void register() {
        int i = 0;
        CHANNEL.registerMessage(i++, Packets.OpenScreen.class, Packets.OpenScreen::encode, Packets.OpenScreen::decode, Packets.OpenScreen::handle);
        CHANNEL.registerMessage(i++, Packets.ShowWord.class, Packets.ShowWord::encode, Packets.ShowWord::decode, Packets.ShowWord::handle);
        CHANNEL.registerMessage(i++, Packets.Pattern.class, Packets.Pattern::encode, Packets.Pattern::decode, Packets.Pattern::handle);
        CHANNEL.registerMessage(i++, Packets.Guess.class, Packets.Guess::encode, Packets.Guess::decode, Packets.Guess::handle);
        CHANNEL.registerMessage(i++, Packets.Draw.class, Packets.Draw::encode, Packets.Draw::decode, Packets.Draw::handle);
        CHANNEL.registerMessage(i++, Packets.Hud.class, Packets.Hud::encode, Packets.Hud::decode, Packets.Hud::handle);
        CHANNEL.registerMessage(i++, Packets.BoardFull.class, Packets.BoardFull::encode, Packets.BoardFull::decode, Packets.BoardFull::handle);
    }

    private ModNetwork() {}
}

package com.createrf.chat;

import com.createrf.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.ServerChatEvent;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Proximity chat. Every chat message is delivered to each player individually, blurred
 * (using Minecraft's obfuscated text style) depending on distance, walls and shouting.
 * Wool blocks stop sound completely.
 */
public final class ProximityChat {
    private ProximityChat() {}

    public static void onChat(ServerChatEvent event) {
        if (!Config.CHAT_PROXIMITY.get()) return;
        ServerPlayer speaker = event.getPlayer();
        String text = event.getRawText();
        boolean shouting = Hearing.isShouting(text);

        // We deliver the message ourselves, so cancel vanilla's broadcast.
        event.setCanceled(true);

        Component name = speaker.getDisplayName();

        // Speaker always hears themselves clearly; the server console logs the original.
        Component clear = Component.translatable("chat.type.text", name, text);
        speaker.sendSystemMessage(clear);
        speaker.server.sendSystemMessage(clear);

        for (ServerPlayer listener : speaker.server.getPlayerList().getPlayers()) {
            if (listener == speaker || listener.level() != speaker.level()) {
                continue;
            }
            double distance = speaker.getEyePosition().distanceTo(listener.getEyePosition());
            // Cheap early-out so we don't raycast for players who are way too far away.
            if (distance * (shouting ? Hearing.SHOUT_DISTANCE_FACTOR : 1.0) >= Hearing.maxRange()) {
                continue;
            }

            Occlusion.Result wall = Occlusion.trace(speaker.serverLevel(), speaker.getEyePosition(), listener.getEyePosition());
            if (wall.woolBlocked()) {
                continue;
            }

            double blur = Hearing.blur(distance, shouting, wall.solidBlocks());
            if (!Hearing.audible(blur)) {
                continue;
            }

            listener.sendSystemMessage(Component.translatable("chat.type.text", name, blurred(text, blur)));
        }
    }

    /** Builds the message with blurred characters rendered in the obfuscated ("§k") style. */
    private static Component blurred(String text, double blur) {
        if (blur <= 0) {
            return Component.literal(text);
        }
        boolean[] mask = Hearing.blurMask(text, blur, ThreadLocalRandom.current());
        MutableComponent result = Component.empty();
        StringBuilder run = new StringBuilder();
        boolean runBlurred = false;
        for (int i = 0; i < mask.length; i++) {
            if (i > 0 && mask[i] != runBlurred) {
                result.append(run(run.toString(), runBlurred));
                run.setLength(0);
            }
            runBlurred = mask[i];
            run.append(text.charAt(i));
        }
        if (!run.isEmpty()) {
            result.append(run(run.toString(), runBlurred));
        }
        return result;
    }

    private static MutableComponent run(String s, boolean blurred) {
        MutableComponent c = Component.literal(s);
        return blurred ? c.withStyle(ChatFormatting.OBFUSCATED) : c;
    }
}

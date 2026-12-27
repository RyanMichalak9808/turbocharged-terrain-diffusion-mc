package com.github.xandergos.terraindiffusionmc.explorer;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Sends a spot picked on the explorer page to a player as a waypoint.
 *
 * <p>Xaero's Minimap and JourneyMap both turn the text line that Xaero's Minimap uses for sharing
 * waypoints into a clickable "add" message, so one chat line serves both, and the player's own mod
 * adds the waypoint when they click it. Nothing is needed from those mods on the server, and no TTD on
 * the player's side. Players with neither mod get the coordinates only.</p>
 */
final class MapWaypoints {
    private static final int MAX_NAME = 32;
    private static final int COLOR = 11;

    /** Who last ran {@code /td-explore}: the page belongs to them unless they pick someone else. */
    private static volatile UUID explorerOpener;

    private MapWaypoints() {
    }

    static void openedBy(ServerPlayer player) {
        explorerOpener = player == null ? null : player.getUUID();
    }

    /** Names of the players a waypoint can go to, the one who opened the explorer first. */
    static List<String> players(MinecraftServer server) {
        List<String> names = new ArrayList<>();
        for (ServerPlayer p : List.copyOf(server.getPlayerList().getPlayers())) {
            if (p.getUUID().equals(explorerOpener)) names.add(0, p.getScoreboardName());
            else names.add(p.getScoreboardName());
        }
        return names;
    }

    /** Sends the waypoint; returns the map mod it is for, "" for none, or null when the player isn't online. */
    static String send(MinecraftServer server, String playerName, String name, int x, int y, int z) {
        ServerPlayer player = server.getPlayerList().getPlayerByName(playerName);
        if (player == null) return null;
        String label = cleanName(name);
        String coordinates = x + " " + y + " " + z;
        player.sendSystemMessage(Component.literal("Terrain Explorer: " + label + " at ")
                .append(Component.literal(coordinates).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent.CopyToClipboard(coordinates))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to copy"))))));
        String mod = mapMod(player);
        if (!mod.isEmpty()) player.sendSystemMessage(Component.literal(shareLine(label, x, y, z)));
        return mod;
    }

    /** The waypoint line of Xaero's Minimap: name, initial, position, colour, no rotation, overworld. */
    static String shareLine(String label, int x, int y, int z) {
        return "xaero-waypoint:" + label + ":" + label.substring(0, 1).toUpperCase(java.util.Locale.ROOT)
                + ":" + x + ":" + y + ":" + z + ":" + COLOR + ":false:0:Internal-overworld-waypoints";
    }

    /** Letters, digits and spaces only: the line is split at colons and has markers for other symbols. */
    static String cleanName(String name) {
        String s = name == null ? "" : name.replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
        if (s.length() > MAX_NAME) s = s.substring(0, MAX_NAME).trim();
        return s.isEmpty() ? "Picked spot" : s;
    }

    /** The map mod a player runs, from the network channels their client announced on joining. */
    private static String mapMod(ServerPlayer player) {
        String mod = "";
        for (Identifier channel : ServerPlayNetworking.getSendable(player)) {
            if (channel.getNamespace().startsWith("xaerominimap") || channel.getNamespace().startsWith("xaerohud")) return "Xaero's Minimap";
            if (channel.getNamespace().equals("journeymap")) mod = "JourneyMap";
        }
        return mod;
    }
}

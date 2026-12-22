package buddy;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

public class Buddy implements ModInitializer {
    private final Set<String> following = new HashSet<>();
    private final Random random = new Random();
    private int ticks;

    // keywords, then possible replies
    private static final String[][] CHAT = {
        {"hello|hi|hey|yo", "Hey! Ready for an adventure?", "Hi there, good to see you!"},
        {"how are you|hows it going", "Feeling strong. You?", "All good. Nothing has blown up yet."},
        {"what should we do|bored", "Let's go mining!", "We could build a better base.", "How about finding a village?"},
        {"diamond", "Dig deep and watch for lava.", "Diamonds are most common near the bottom of the world."},
        {"creeper", "Keep your distance from those!", "Shield up if you have one."},
        {"food|hungry", "Cook some meat before we head out.", "A wheat farm would help."},
        {"base|build|house", "Pick a flat spot and light it well.", "I like a house with big windows."},
        {"night|zombie|skeleton", "Stay close to me.", "A bed would skip the night."},
        {"thank", "Anytime!", "Happy to help."},
        {"bye|goodnight", "See you soon!", "Stay safe out there."}
    };

    @Override
    public void onInitialize() {
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.signedContent().toLowerCase(Locale.ROOT).trim();
            if (!text.startsWith("buddy")) return;
            String name = sender.getScoreboardName();
            MinecraftServer server = sender.level().getServer();
            String said = text.substring(5).replaceAll("[^a-z ]", "").trim();
            server.execute(() -> handle(server, name, said));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticks % 40 != 0) return;
            for (String name : following) {
                String tag = "buddy_" + name;
                run(server, "execute at " + name + " unless entity @e[tag=" + tag
                        + ",distance=..12] run tp @e[tag=" + tag + "] " + name);
            }
        });
    }

    private void handle(MinecraftServer server, String name, String said) {
        String tag = "buddy_" + name;
        String all = "@e[tag=" + tag + "]";
        switch (said) {
            case "spawn" -> {
                run(server, "kill " + all);
                run(server, "execute at " + name + " run summon minecraft:iron_golem ~1 ~ ~ "
                        + "{CustomName:\"Buddy\",CustomNameVisible:1b,PersistenceRequired:1b,PlayerCreated:1b,Tags:[\""
                        + tag + "\"]}");
                following.add(name);
                say(server, "I'm here! Try: buddy stay, buddy follow, buddy come");
            }
            case "follow" -> {
                following.add(name);
                run(server, "data merge entity @e[tag=" + tag + ",limit=1] {NoAI:0b}");
                say(server, "Right behind you.");
            }
            case "stay" -> {
                following.remove(name);
                run(server, "data merge entity @e[tag=" + tag + ",limit=1] {NoAI:1b}");
                say(server, "I'll wait here.");
            }
            case "come" -> run(server, "tp " + all + " " + name);
            default -> say(server, reply(said));
        }
    }

    private String reply(String said) {
        String padded = " " + said + " ";
        for (String[] row : CHAT) {
            for (String key : row[0].split("\\|")) {
                if (padded.contains(" " + key + " ")) return row[1 + random.nextInt(row.length - 1)];
            }
        }
        return "I don't know that one yet. Ask me about diamonds, food or our base!";
    }

    private static void say(MinecraftServer server, String line) {
        server.getPlayerList().broadcastSystemMessage(Component.literal("<Buddy> " + line), false);
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}

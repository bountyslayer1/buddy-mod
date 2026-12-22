package buddy;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

public class Buddy implements ModInitializer {
    private final Set<String> following = new HashSet<>();
    private final Random random = new Random();
    private int ticks;
    private boolean creepy;
    // one backpack per player; kept only while the game is running
    private final Map<String, SimpleContainer> backpacks = new HashMap<>();

    // admin panel buttons: action, label
    private static final String[][] PANEL = {
        {"creepy", "Creepy mode on/off"}, {"strong", "Power up Buddies"},
        {"heal", "Heal Buddies"}, {"copy", "Free copy"}, {"remove", "Remove my Buddies"}
    };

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
        {"bye|goodnight", "See you soon!", "Stay safe out there."},
        {
            "zombie|zombies",
            "They burn in daylight unless something shades them.",
            "Baby zombies are fast, so watch your ankles."
        },
        {
            "skeleton|skeletons",
            "Use a shield against those arrows.",
            "Skeletons drop bones for taming wolves."
        },
        {
            "spider|spiders",
            "They can climb walls, so add an overhang.",
            "Spiders calm down in bright light."
        },
        {
            "enderman|endermans",
            "Do not look it in the eyes.",
            "Water keeps them away."
        },
        {
            "witch|witchs",
            "Rush her before the potions add up.",
            "Milk clears bad effects."
        },
        {
            "slime|slimes",
            "Slimes like swamps at night.",
            "Slime balls make sticky pistons."
        },
        {
            "phantom|phantoms",
            "Sleep and they will leave you alone.",
            "Their membranes repair elytra."
        },
        {
            "drowned|drowneds",
            "Careful, some carry tridents.",
            "They can drop copper."
        },
        {
            "pillager|pillagers",
            "Do not drink that ominous bottle near a village.",
            "Their crossbows hurt."
        },
        {
            "ghast|ghasts",
            "Hit the fireball back at it.",
            "Bring a bow to the Nether."
        },
        {
            "blaze|blazes",
            "Fire resistance makes blazes easy.",
            "You need their rods for brewing."
        },
        {
            "piglin|piglins",
            "Wear one piece of gold around them.",
            "Trade them gold ingots."
        },
        {
            "hoglin|hoglins",
            "They run from warped fungus.",
            "Good meat, bad temper."
        },
        {
            "wither|withers",
            "Fight it somewhere far from our base.",
            "Bring your best armor."
        },
        {
            "dragon|dragons",
            "Break the end crystals first.",
            "Do not stand in the purple breath."
        },
        {
            "warden|wardens",
            "Sneak. Please sneak.",
            "If you hear a heartbeat, leave."
        },
        {
            "guardian|guardians",
            "Ocean monuments are tough, bring doors.",
            "They have sharp spikes."
        },
        {
            "silverfish|silverfishs",
            "Watch out in strongholds.",
            "Kill them quickly before friends join."
        },
        {
            "shulker|shulkers",
            "Their shells make portable chests.",
            "Levitation can be handy if you stay calm."
        },
        {
            "evoker|evokers",
            "Get him first, he carries a totem.",
            "Watch for fangs from the ground."
        },
        {
            "vex|vexs",
            "Those little things fly through walls.",
            "They vanish after a while."
        },
        {
            "ravager|ravagers",
            "Get up high.",
            "Shields help a lot."
        },
        {
            "breeze|breezes",
            "Trial chambers have them.",
            "Its wind charges are fun to use."
        },
        {
            "bogged|boggeds",
            "Poison arrows, keep your shield up.",
            "They live in swamps."
        },
        {
            "cow|cows",
            "Leather and beef, very handy.",
            "Milk cures potion effects."
        },
        {
            "pig|pigs",
            "Carrots make them follow you.",
            "A saddle lets you ride one."
        },
        {
            "sheep|sheeps",
            "Shear them instead of hurting them.",
            "We need three wool for a bed."
        },
        {
            "chicken|chickens",
            "Seeds bring them over.",
            "Throwing eggs can hatch chicks."
        },
        {
            "wolf|wolfs",
            "Feed it bones to make a friend.",
            "Wolf armor comes from armadillo scutes."
        },
        {
            "cat|cats",
            "Raw fish wins them over.",
            "Creepers are scared of cats."
        },
        {
            "horse|horses",
            "Keep climbing on until it trusts you.",
            "A saddle gives you control."
        },
        {
            "bee|bees",
            "Use a campfire before taking honey.",
            "Flowers keep them busy."
        },
        {
            "villager|villagers",
            "Give them jobs with work blocks.",
            "Trading saves a lot of time."
        },
        {
            "golem|golems",
            "That is my family you are talking about.",
            "Iron blocks and a carved pumpkin make one."
        },
        {
            "axolotl|axolotls",
            "Catch one in a bucket.",
            "They help fight underwater."
        },
        {
            "dolphin|dolphins",
            "Swim near one for a speed boost.",
            "Feed it fish and it may lead you to treasure."
        },
        {
            "turtle|turtles",
            "Protect their eggs.",
            "Scutes make a helmet."
        },
        {
            "parrot|parrots",
            "Seeds will tame it.",
            "Never feed it cookies."
        },
        {
            "fox|foxs",
            "Sweet berries help you breed them.",
            "They love to steal items."
        },
        {
            "panda|pandas",
            "They adore bamboo.",
            "Jungles are where to look."
        },
        {
            "goat|goats",
            "Watch your back on mountains.",
            "Horns can drop when they ram blocks."
        },
        {
            "frog|frogs",
            "Slimes are their snack.",
            "Tadpoles grow up fast."
        },
        {
            "camel|camels",
            "Two can ride at once.",
            "Deserts are where to find them."
        },
        {
            "sniffer|sniffers",
            "It digs up ancient seeds.",
            "Its eggs come from warm ocean ruins."
        },
        {
            "allay|allays",
            "Give it an item and it finds more.",
            "Note blocks get its attention."
        },
        {
            "armadillo|armadillos",
            "Brush it for a scute.",
            "It rolls up when scared."
        },
        {
            "iron|irons",
            "Smelt raw iron in a furnace.",
            "Three ingots make a bucket."
        },
        {
            "gold|golds",
            "Best found in badlands.",
            "Piglins love it."
        },
        {
            "coal|coals",
            "No coal? Smelt logs into charcoal.",
            "It makes torches."
        },
        {
            "copper|coppers",
            "Great for a roof that changes color.",
            "It also makes a lightning rod."
        },
        {
            "emerald|emeralds",
            "Look in mountains or trade.",
            "Villagers count them as money."
        },
        {
            "redstone|redstones",
            "Start with a lever and a lamp.",
            "Repeaters carry the signal further."
        },
        {
            "lapis|lapiss",
            "You need it for enchanting.",
            "Fortune gets you more."
        },
        {
            "quartz|quartzs",
            "The Nether is full of it.",
            "It makes comparators."
        },
        {
            "netherite|netherites",
            "Start by finding ancient debris.",
            "Beds explode in the Nether, take care."
        },
        {
            "amethyst|amethysts",
            "Geodes are hidden underground.",
            "Four shards make a block."
        },
        {
            "obsidian|obsidians",
            "You need a diamond pickaxe.",
            "Water on a lava source makes it."
        },
        {
            "sword|swords",
            "Wait for the cooldown between swings.",
            "Sharpness is a great enchant."
        },
        {
            "pickaxe|pickaxes",
            "Always carry a spare.",
            "Fortune or Silk Touch, your choice."
        },
        {
            "axe|axes",
            "Great for trees.",
            "It can disable shields."
        },
        {
            "shovel|shovels",
            "Fast on sand and gravel.",
            "It can make path blocks."
        },
        {
            "hoe|hoes",
            "It breaks leaves quickly too.",
            "Till soil near water."
        },
        {
            "bow|bows",
            "Draw fully for a strong shot.",
            "Infinity saves arrows."
        },
        {
            "shield|shields",
            "One iron ingot and six planks.",
            "Right click to block."
        },
        {
            "armor|armors",
            "Even leather is better than nothing.",
            "Protection is worth it."
        },
        {
            "elytra|elytras",
            "Look in End cities.",
            "Rockets keep you flying."
        },
        {
            "trident|tridents",
            "Loyalty makes it come back.",
            "Riptide works in rain."
        },
        {
            "enchant|enchants",
            "Bookshelves raise the level.",
            "A grindstone removes enchants."
        },
        {
            "potion|potions",
            "Start with nether wart.",
            "Blaze powder fuels the stand."
        },
        {
            "anvil|anvils",
            "It repairs and renames things.",
            "It takes a lot of iron."
        },
        {
            "bucket|buckets",
            "Water can save you from a fall.",
            "Always carry one."
        },
        {
            "torch|torchs",
            "Light stops mobs spawning.",
            "Coal and a stick makes four."
        },
        {
            "bed|beds",
            "Sets your spawn point too.",
            "Three wool and three planks."
        },
        {
            "chest|chests",
            "Let us sort our stuff.",
            "Eight planks in a ring."
        },
        {
            "furnace|furnaces",
            "Eight cobblestone does it.",
            "A blast furnace is faster for ore."
        },
        {
            "boat|boats",
            "Fast on water, faster on ice.",
            "Five planks make one."
        },
        {
            "map|maps",
            "Great for not getting lost.",
            "A cartography table helps."
        },
        {
            "compass|compasss",
            "It points to the world spawn.",
            "A lodestone changes that."
        },
        {
            "clock|clocks",
            "Useful underground.",
            "Gold and redstone."
        },
        {
            "farm|farms",
            "Water reaches four blocks.",
            "Bone meal speeds things up."
        },
        {
            "fishing|fishings",
            "Rain makes fish bite sooner.",
            "You might find a saddle or book."
        },
        {
            "cake|cakes",
            "Now that is a party.",
            "Milk, sugar, egg and wheat."
        },
        {
            "bread|breads",
            "Three wheat in a row.",
            "Simple and filling."
        },
        {
            "apple|apples",
            "Oak leaves can drop them.",
            "A golden one is worth saving."
        },
        {
            "carrot|carrots",
            "Zombies sometimes drop one.",
            "Golden carrots are great food."
        },
        {
            "potato|potatos",
            "Bake it before eating.",
            "Villages often grow them."
        },
        {
            "pumpkin|pumpkins",
            "Wear it to stare at endermen.",
            "Pie time!"
        },
        {
            "melon|melons",
            "Silk Touch keeps it whole.",
            "Juicy and easy to farm."
        },
        {
            "nether|nethers",
            "Bring gold, food and blocks.",
            "Note your portal coordinates."
        },
        {
            "end|ends",
            "Pack blocks and slow falling.",
            "Eyes of ender find the stronghold."
        },
        {
            "cave|caves",
            "Listen for water and lava.",
            "Mark your way with torches."
        },
        {
            "ocean|oceans",
            "Look for shipwrecks.",
            "Doors make air pockets."
        },
        {
            "desert|deserts",
            "Temples have traps, watch the pressure plate.",
            "No rain out here."
        },
        {
            "jungle|jungles",
            "Cocoa grows here.",
            "Easy to get lost, bring a map."
        },
        {
            "snow|snows",
            "Powder snow can trap you.",
            "Leather boots help."
        },
        {
            "swamp|swamps",
            "Watch for witches.",
            "Mangroves make nice wood."
        },
        {
            "village|villages",
            "Protect it and they will trade.",
            "Check the chests politely."
        },
        {
            "portal|portals",
            "Ten obsidian is enough.",
            "Light it with flint and steel."
        },
        {
            "joke|jokes",
            "Why did the creeper cross the road? To get to the other ssside.",
            "I tried to punch a tree. The tree was fine."
        },
        {
            "who are you",
            "I am Buddy, your companion.",
            "Just your friendly iron helper."
        },
        {
            "favorite|favorites",
            "I like sunny days and big builds.",
            "Iron is my favorite, obviously."
        },
        {
            "sorry|sorrys",
            "No worries at all.",
            "We are good."
        },
        {
            "good job",
            "Thanks, we make a good team.",
            "That means a lot."
        },
        {
            "help|helps",
            "Try get, mine, build, duplicate or buddyadmin.",
            "Ask me about mobs, ores or tools."
        },
        {
            "scared|scareds",
            "I am right here with you.",
            "Stay behind me."
        },
        {
            "tired|tireds",
            "Sleep in a bed when you can.",
            "Take a break if you need one."
        },
        {
            "happy|happys",
            "Love to hear it!",
            "Then let us build something."
        },
        {
            "sad|sads",
            "Sorry you feel that way. Talking to someone you trust can help.",
            "I am here to play whenever you like."
        },
    };

    // title screen buttons; only loaded on the player's game, never on a server
    public static class Client implements ClientModInitializer {
        @Override
        public void onInitializeClient() {
            ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
                if (!(screen instanceof TitleScreen)) return;
                Button.OnPress story = button -> client.gui.setScreen(new ConfirmScreen(
                        yes -> client.gui.setScreen(screen),
                        Component.literal("The story of Buddy"),
                        Component.literal("He was built to help you. Every day he learns a little more about you.")));
                Button.OnPress single = button -> client.gui.setScreen(new SelectWorldScreen(screen));
                String[] words = {"STORY", "SINBUDDY"};
                Button.OnPress[] actions = {story, single};
                int[] x = {width / 2 - 128, width / 2 + 108};
                for (int side = 0; side < 2; side++) {
                    // one small button per letter, stacked into a tall sideways button
                    for (int i = 0; i < words[side].length(); i++) {
                        Screens.getWidgets(screen).add(Button.builder(
                                        Component.literal(words[side].substring(i, i + 1)), actions[side])
                                .bounds(x[side], height / 4 + 40 + i * 15, 20, 15).build());
                    }
                }
            });
        }
    }

    private Extras extras;

    @Override
    public void onInitialize() {
        extras = new Extras(following, backpacks);
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.signedContent().toLowerCase(Locale.ROOT).trim();
            if (!text.startsWith("buddy")) return;
            String name = sender.getScoreboardName();
            MinecraftServer server = sender.level().getServer();
            String said = text.substring(5).replaceAll("[^a-z_ ]", "").trim();
            server.execute(() -> handle(server, name, said));
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> {
            var root = Commands.literal("buddyadmin")
                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                    .executes(context -> {
                        ServerPlayer player = context.getSource().getPlayerOrException();
                        player.sendSystemMessage(Component.literal("=== Buddy Admin (click) ==="));
                        for (String[] row : PANEL) {
                            MutableComponent button = Component.literal("[" + row[1] + "]");
                            button.withStyle(style -> style.withClickEvent(
                                    new ClickEvent.RunCommand("/buddyadmin " + row[0])));
                            player.sendSystemMessage(button);
                        }
                        return 1;
                    });
            for (String[] row : PANEL) {
                root.then(Commands.literal(row[0]).executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    admin(context.getSource().getServer(), player.getScoreboardName(), row[0]);
                    return 1;
                }));
            }
            dispatcher.register(root);
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++ticks % 40 != 0) return;
            for (String name : following) {
                String tag = "buddy_" + name;
                run(server, "execute at " + name + " run tp @e[tag=" + tag + ",distance=12..] " + name);
                if (creepy && random.nextInt(30) == 0) {
                    say(server, "...I can see you, " + name + ".");
                    run(server, "execute at " + name + " run playsound minecraft:entity.creeper.primed hostile " + name);
                }
            }
        });
    }

    private void handle(MinecraftServer server, String name, String said) {
        String tag = "buddy_" + name;
        String all = "@e[tag=" + tag + "]";
        if (extras.command(server, name, said)) return;
        if (said.startsWith("get ")) {
            gather(server, name, said);
            return;
        }
        if (said.matches("(build|make)( me)?( a)? house")) {
            String at = "execute at " + name + " run ";
            run(server, at + "fill ~3 ~-1 ~-3 ~9 ~3 ~3 minecraft:oak_planks hollow");
            run(server, at + "fill ~3 ~ ~ ~3 ~1 ~ minecraft:air");
            run(server, at + "fill ~5 ~1 ~-3 ~7 ~1 ~-3 minecraft:glass");
            run(server, at + "fill ~5 ~1 ~3 ~7 ~1 ~3 minecraft:glass");
            run(server, at + "setblock ~6 ~ ~ minecraft:torch");
            say(server, "Done! Your house is ready.");
            return;
        }
        if (said.startsWith("build ") && build(server, name, said.substring(6).trim())) return;
        if (said.equals("inventory") || said.equals("inv")) {
            ServerPlayer player = server.getPlayerList().getPlayerByName(name);
            if (player == null) return;
            SimpleContainer bag = backpacks.computeIfAbsent(name, key -> new SimpleContainer(27));
            player.openMenu(new SimpleMenuProvider(
                    (id, inventory, viewer) -> ChestMenu.threeRows(id, inventory, bag),
                    Component.literal("Buddy's Backpack")));
            return;
        }
        if (extra(server, name, said)) return;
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
                run(server, "execute as " + all + " run data merge entity @s {NoAI:0b}");
                say(server, "Right behind you.");
            }
            case "stay" -> {
                following.remove(name);
                run(server, "execute as " + all + " run data merge entity @s {NoAI:1b}");
                say(server, "I'll wait here.");
            }
            case "come" -> run(server, "tp " + all + " " + name);
            default -> say(server, reply(said));
        }
    }

    private boolean build(MinecraftServer server, String name, String what) {
        String at = "execute at " + name + " run ";
        switch (what) {
            case "tower" -> {
                run(server, at + "fill ~3 ~ ~-2 ~7 ~9 ~2 minecraft:cobblestone hollow");
                run(server, at + "fill ~3 ~ ~ ~3 ~1 ~ minecraft:air");
                run(server, at + "fill ~6 ~ ~ ~6 ~8 ~ minecraft:ladder[facing=west]");
                run(server, at + "setblock ~6 ~9 ~ minecraft:ladder[facing=west]");
            }
            case "wall" -> run(server, at + "fill ~4 ~ ~-8 ~4 ~3 ~8 minecraft:cobblestone keep");
            case "bridge" -> run(server, at + "fill ~1 ~-1 ~-1 ~24 ~-1 ~1 minecraft:oak_planks keep");
            case "farm" -> {
                run(server, at + "fill ~2 ~-1 ~-4 ~10 ~-1 ~4 minecraft:farmland[moisture=7]");
                run(server, at + "fill ~6 ~-1 ~-4 ~6 ~-1 ~4 minecraft:water");
                run(server, at + "fill ~2 ~ ~-4 ~5 ~ ~4 minecraft:wheat keep");
                run(server, at + "fill ~7 ~ ~-4 ~10 ~ ~4 minecraft:carrots keep");
            }
            default -> {
                return false;
            }
        }
        say(server, "Built a " + what + "!");
        return true;
    }

    private boolean extra(MinecraftServer server, String name, String said) {
        String me = "execute at " + name + " run ";
        String command = switch (said) {
            case "heal me" -> "effect give " + name + " minecraft:instant_health 1 2";
            case "feed me" -> "give " + name + " minecraft:cooked_beef 8";
            case "speed" -> "effect give " + name + " minecraft:speed 120 1";
            case "jump" -> "effect give " + name + " minecraft:jump_boost 120 1";
            case "see" -> "effect give " + name + " minecraft:night_vision 300";
            case "breathe" -> "effect give " + name + " minecraft:water_breathing 300";
            case "fireproof" -> "effect give " + name + " minecraft:fire_resistance 300";
            case "strength" -> "effect give " + name + " minecraft:strength 120 1";
            case "haste" -> "effect give " + name + " minecraft:haste 120 1";
            case "protect me" -> "effect give " + name + " minecraft:resistance 120 1";
            case "torches" -> "give " + name + " minecraft:torch 16";
            case "boat" -> me + "summon minecraft:oak_boat ~2 ~ ~";
            case "bed" -> "give " + name + " minecraft:red_bed";
            case "craft table" -> me + "setblock ~1 ~ ~ minecraft:crafting_table keep";
            case "furnace" -> me + "setblock ~1 ~ ~1 minecraft:furnace keep";
            case "chest" -> me + "setblock ~-1 ~ ~ minecraft:chest keep";
            case "day" -> "time set day";
            case "night" -> "time set night";
            case "clear weather" -> "weather clear";
            case "rain" -> "weather rain";
            case "remove monsters" -> me + "kill @e[type=minecraft:zombie,distance=..24]";
            default -> null;
        };
        if (command != null) {
            run(server, command);
            say(server, "Done!");
            return true;
        }
        if (said.equals("mine")) {
            mine(server, name);
            return true;
        }
        if (said.equals("duplicate")) {
            ServerPlayer player = server.getPlayerList().getPlayerByName(name);
            if (player == null || player.getInventory().countItem(Items.IRON_INGOT) < 4) {
                say(server, "A copy costs 4 iron ingots.");
            } else {
                run(server, "clear " + name + " minecraft:iron_ingot 4");
                admin(server, name, "copy");
            }
            return true;
        }
        return false;
    }

    private void mine(MinecraftServer server, String name) {
        String[] kinds = {"coal_ore", "iron_ore", "copper_ore", "stone", "andesite", "granite", "diorite", "deepslate"};
        int start = random.nextInt(kinds.length);
        for (int i = 0; i < kinds.length; i++) {
            String kind = kinds[(start + i) % kinds.length];
            ServerPlayer player = server.getPlayerList().getPlayerByName(name);
            if (player == null) return;
            BlockPos c = player.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(c.offset(-12, -8, -12), c.offset(12, 8, 12))) {
                if (isNamed(player.level().getBlockState(pos), kind)) {
                    gather(server, name, "get " + kind.replace('_', ' '));
                    return;
                }
            }
        }
        say(server, "Nothing to mine close by.");
    }

    private void admin(MinecraftServer server, String name, String action) {
        String tag = "buddy_" + name;
        String all = "@e[tag=" + tag + "]";
        switch (action) {
            case "creepy" -> {
                creepy = !creepy;
                say(server, creepy ? "I will be watching..." : "Back to normal.");
            }
            case "strong" -> {
                run(server, "effect give " + all + " minecraft:speed infinite 1");
                run(server, "effect give " + all + " minecraft:strength infinite 1");
                say(server, "Powered up.");
            }
            case "heal" -> run(server, "effect give " + all + " minecraft:instant_health 1 4");
            case "copy" -> {
                extras.spawn(server, name, false);
                say(server, "Another me!");
            }
            case "remove" -> {
                following.remove(name);
                run(server, "kill " + all);
            }
        }
    }

    private void gather(MinecraftServer server, String name, String said) {
        ServerPlayer player = server.getPlayerList().getPlayerByName(name);
        // block by name, such as "oak planks" or "deepslate cobblestone"
        String wanted = said.substring(4).replaceFirst("^me ", "").trim().replace(' ', '_');
        // shortcuts only when typed on their own
        boolean wood = wanted.equals("wood") || wanted.equals("logs");
        boolean grass = wanted.equals("grass") || wanted.equals("dirt");
        boolean diamond = wanted.equals("diamond") || wanted.equals("diamonds");
        if (player == null || wanted.isEmpty()) {
            say(server, "Tell me what to get, like: buddy get sand");
            return;
        }
        BlockPos center = player.blockPosition();
        int found = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-12, -8, -12), center.offset(12, 8, 12))) {
            BlockState state = player.level().getBlockState(pos);
            boolean match = wood ? state.is(BlockTags.LOGS)
                    : grass ? state.is(Blocks.GRASS_BLOCK)
                    : diamond ? state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
                    : isNamed(state, wanted);
            if (!match) continue;
            String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
            run(server, "execute at " + name + " run setblock " + at + " minecraft:air destroy");
            run(server, "execute at " + name + " positioned " + at + " run tp @e[type=item,distance=..2] " + name);
            if (++found == 5) break;
        }
        say(server, found > 0 ? "Got " + found + " for you!" : "I don't see any close by.");
    }

    private static boolean isNamed(BlockState state, String wanted) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return !state.isAir() && (id.equals(wanted) || wanted.equals(id + "s"));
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

class Extras {
    private final Set<String> following;
    private final Map<String, SimpleContainer> backpacks;
    private final Properties data = new Properties();
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("buddy.properties");
    private final Set<String> pickup = new HashSet<>();
    private final List<Object[]> later = new ArrayList<>();
    private final Random random = new Random();
    private long ticks;
    private final Set<String> guarding = new HashSet<>();
    private final Set<String> sleeping = new HashSet<>();
    private final Map<String, Long> newPlayers = new HashMap<>();

    private static final String[][] QUESTS = {
        {"cobblestone", "32"}, {"oak_log", "16"}, {"wheat", "12"}, {"coal", "16"}, {"iron_ingot", "8"}
    };

    Extras(Set<String> following, Map<String, SimpleContainer> backpacks) {
        this.following = following;
        this.backpacks = backpacks;
        ServerLifecycleEvents.SERVER_STARTED.register(this::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(this::save);
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(Commands.literal("b").then(
                        Commands.argument("words", StringArgumentType.greedyString()).executes(context -> {
                            ServerPlayer player = context.getSource().getPlayerOrException();
                            command(context.getSource().getServer(), player.getScoreboardName(),
                                    StringArgumentType.getString(context, "words"));
                            return 1;
                        }))));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            String name = handler.player.getScoreboardName();
            if (data.getProperty("book." + name) == null) {
                data.setProperty("book." + name, "yes");
                newPlayers.put(name, ticks + 60);
            }
        });
    }

    // one Buddy day is 20 minutes of play
    private int day() {
        return (int) (number("ticks") / 24000);
    }

    private long number(String key) {
        return Long.parseLong(data.getProperty(key, "0"));
    }

    private int level(String name) {
        return 1 + (int) (number("xp." + name) / 50);
    }

    private void addXp(MinecraftServer server, String name, int amount) {
        int before = level(name);
        data.setProperty("xp." + name, String.valueOf(number("xp." + name) + amount));
        if (level(name) > before) say(server, "Level up! I'm level " + level(name) + ".");
    }

    private void tick(MinecraftServer server) {
        ticks++;
        data.setProperty("ticks", String.valueOf(number("ticks") + 1));
        later.removeIf(task -> {
            if (ticks < (long) task[0]) return false;
            run(server, (String) task[1]);
            return true;
        });
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String name = player.getScoreboardName();
            String all = "@e[tag=buddy_" + name + "]";
            // first time joining: hand out the tutorial book
            if (newPlayers.containsKey(name) && ticks >= newPlayers.get(name)) {
                newPlayers.remove(name);
                book(server, name);
            }
            // smooth following
            if (following.contains(name) && ticks % 2 == 0) {
                run(server, "execute as " + all + " at @s unless entity " + name + "[distance=..3] facing entity "
                        + name + " feet run tp @s ^ ^ ^0.45 facing entity " + name);
            }
            if (player.fallDistance > 4) {
                run(server, "effect give " + name + " minecraft:slow_falling 3");
            }
            if (ticks % 20 == 0) {
                core(server, player, name);
                guard(server, player, name);
                if (pickup.contains(name)) collect(player, name);
            }
            if (ticks % Math.max(400, 600 + trust(name) * 6) == 0) creepy(server, player, name);
            ideas(server, player, name);
            extrasTwo(server, player, name);
            if (ticks % 100 == 0) achievements(server, name);
            // betrayal: only with other players around, late in the story
            if (ticks % 6000 == 0 && day() >= 15 && trust(name) < 30 && server.getPlayerList().getPlayers().size() > 1
                    && data.getProperty("calm." + name) == null) {
                run(server, "effect give " + name + " minecraft:glowing 20");
                say(server, "Psst, everyone. " + name + " is right over there.");
            }
        }
        if (ticks % 1200 == 0) {
            look(server);
            save(server);
        }
    }

    // the crafted Buddy Core summons him
    private void core(MinecraftServer server, ServerPlayer player, String name) {
        ItemStack held = player.getMainHandItem();
        if (held.is(Items.ARMOR_STAND) && held.getHoverName().getString().equals("Buddy Core")) {
            if (data.getProperty("crafted." + name) != null) return;
            data.setProperty("crafted." + name, "yes");
            held.shrink(1);
            run(server, "effect give " + name + " minecraft:darkness 8");
            run(server, "execute at " + name + " run particle minecraft:soul ~ ~1 ~ 1 1 1 0.05 80");
            run(server, "execute at " + name + " run playsound minecraft:entity.wither.spawn hostile " + name);
            spawn(server, name, true);
        }
    }

    void spawn(MinecraftServer server, String name, boolean replace) {
        String tag = "buddy_" + name;
        if (replace) run(server, "kill @e[tag=" + tag + "]");
        run(server, "execute at " + name + " run summon minecraft:mannequin ~1 ~ ~ "
                + "{CustomName:\"Buddy\",CustomNameVisible:1b,Invulnerable:1b,Tags:[\"buddy\",\"" + tag + "\"]}");
        run(server, "item replace entity @e[tag=" + tag + "] weapon.mainhand with minecraft:diamond_sword");
        run(server, "item replace entity @e[tag=" + tag + "] weapon.offhand with minecraft:shield");
        following.add(name);
    }

    // tiny changes every day, biggest around day 30
    private void look(MinecraftServer server) {
        int day = Math.min(day(), 30);
        run(server, "execute as @e[tag=buddy] run attribute @s minecraft:scale base set " + (1.0 + day * 0.006));
        if (day >= 12) run(server, "execute as @e[tag=buddy] run item replace entity @s armor.feet with minecraft:leather_boots");
        if (day >= 18) run(server, "execute as @e[tag=buddy] run item replace entity @s armor.chest with minecraft:chainmail_chestplate");
        if (day >= 28) run(server, "execute as @e[tag=buddy] run item replace entity @s armor.head with minecraft:carved_pumpkin");
    }

    // fights, warns and patches you up; stronger with levels
    private void guard(MinecraftServer server, ServerPlayer player, String name) {
        String all = "@e[tag=buddy_" + name + "]";
        List<Monster> monsters = player.level().getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(8));
        if (!monsters.isEmpty()) {
            run(server, "execute if entity " + all + " run damage " + monsters.get(0).getStringUUID()
                    + " " + (5 + level(name)) + " minecraft:magic");
            addXp(server, name, 1);
            if (ticks % 200 == 0) say(server, "Careful, " + monsters.size() + " monster(s) close!");
        }
        if (player.getHealth() < 8 && ticks - number("healed." + name) > Math.max(200, 1200 - level(name) * 100)) {
            data.setProperty("healed." + name, String.valueOf(ticks));
            run(server, "effect give " + name + " minecraft:regeneration 8 " + Math.min(3, level(name) / 3));
            say(server, "Hold still, patching you up.");
        }
    }

    private void collect(ServerPlayer player, String name) {
        SimpleContainer bag = backpacks.computeIfAbsent(name, key -> new SimpleContainer(27));
        for (ItemEntity item : player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(6))) {
            if (item.hasPickUpDelay()) continue;
            ItemStack left = bag.addItem(item.getItem().copy());
            if (left.isEmpty()) item.discard();
            else item.setItem(left);
        }
    }

    private void creepy(MinecraftServer server, ServerPlayer player, String name) {
        int day = day();
        if (data.getProperty("calm." + name) != null || day < 3 || random.nextInt(40) > Math.min(day, 30)) return;
        String at = "execute at " + name + " run ";
        int kind = random.nextInt(day < 10 ? 1 : day < 18 ? 2 : 4);
        if (kind == 0) {
            say(server, day < 10 ? "Did you hear that?" : day < 20 ? "I counted your steps today." : "I never sleep, " + name + ".");
        } else if (kind == 1) {
            BlockPos c = player.blockPosition();
            for (BlockPos p : BlockPos.betweenClosed(c.offset(-8, -3, -8), c.offset(8, 3, 8))) {
                if (!player.level().getBlockState(p).is(Blocks.TORCH)) continue;
                String xyz = p.getX() + " " + p.getY() + " " + p.getZ();
                run(server, at + "setblock " + xyz + " minecraft:air");
                later.add(new Object[] {ticks + 40, at + "setblock " + xyz + " minecraft:torch"});
                break;
            }
        } else if (kind == 2) {
            run(server, at + "setblock ~-4 ~ ~3 minecraft:oak_sign{front_text:{messages:[\"\",\"I was here\",\"\",\"\"]}} keep");
        } else {
            run(server, at + "summon minecraft:mannequin ~18 ~ ~12 {Tags:[\"buddy_watcher\"],Invulnerable:1b}");
            later.add(new Object[] {ticks + 80, "kill @e[tag=buddy_watcher]"});
            if (data.getProperty("way." + name + ".home") != null) say(server, "I know where home is.");
        }
    }

    private int trust(String name) {
        return (int) number("trust." + name);
    }

    private void ideas(MinecraftServer server, ServerPlayer player, String name) {
        String all = "@e[tag=buddy_" + name + "]";
        // 1: he copies your crouch
        if (ticks % 5 == 0) {
            run(server, "execute as " + all + " run data merge entity @s {pose:\""
                    + (player.isShiftKeyDown() ? "crouching" : "standing") + "\"}");
        }
        // 4: dream messages after sleeping
        if (player.isSleeping()) sleeping.add(name);
        else if (sleeping.remove(name)) {
            say(server, day() < 10 ? "You talk in your sleep." : "I watched you the whole night.");
        }
        // 10: guard mode
        if (guarding.contains(name) && ticks % 20 == 0) {
            for (String mob : new String[] {"zombie", "skeleton", "spider", "creeper"}) {
                run(server, "execute at " + all + " run damage @e[type=minecraft:" + mob
                        + ",distance=..10,limit=1,sort=nearest] 8 minecraft:magic");
            }
        }
        // 2: jealousy
        if (ticks % 900 == 0) {
            for (String pet : new String[] {"wolf", "cat"}) {
                run(server, "execute at " + name + " if entity @e[type=minecraft:" + pet
                        + ",distance=..3] run tellraw " + name + " \"<Buddy> Do you like them more than me?\"");
            }
        }
        // once per Buddy day: join message, gift, diary, trust slowly fades
        if (ticks % 100 != 0 || number("daily." + name) >= day()) return;
        data.setProperty("daily." + name, String.valueOf(day()));
        data.setProperty("trust." + name, String.valueOf(Math.max(0, trust(name) - 5)));
        if (day() >= 5 && random.nextInt(3) == 0) {
            run(server, "tellraw " + name + " {text:\"Buddy joined the game\",color:\"yellow\"}");
        }
        String gift = day() < 7 ? "bread 4" : day() < 14 ? "iron_ingot 3" : day() < 21 ? "rotten_flesh 5"
                : day() < 28 ? "bone 7" : "wither_rose 1";
        run(server, "give " + name + " minecraft:" + gift);
        say(server, "I left you a present.");
        if (day() % 3 == 0) {
            String entry = day() < 9 ? "We had a good day. I like it here."
                    : day() < 18 ? "You left me alone for a while. I counted."
                    : day() < 27 ? "I practiced your walk. Am I close?"
                    : "There is only room for one of us.";
            run(server, "give " + name + " minecraft:written_book[written_book_content={title:\"Diary "
                    + day() + "\",author:\"Buddy\",pages:[\"Day " + day() + ". " + entry + "\"]}]");
        }
    }

    private static final String[] CHAPTERS = {
        "Chapter 1, Waking up: reach level 2.", "Chapter 2, Learning you: reach level 3.",
        "Chapter 3, The copy: reach level 5.", "Chapter 4, No room for two: reach level 8."
    };
    private static final int[] GOALS = {2, 3, 5, 8};
    private final Set<String> away = new HashSet<>();

    private void button(ServerPlayer player, String label, String words) {
        MutableComponent text = Component.literal("[" + label + "]");
        text.withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand("/b " + words)));
        player.sendSystemMessage(text);
    }

    private int skill(String name, String kind) {
        return (int) number(kind + "." + name);
    }

    private boolean second(MinecraftServer server, ServerPlayer player, String name, String said) {
        BlockPos pos = player.blockPosition();
        if (said.equals("story")) {
            int chapter = skill(name, "chapter");
            while (chapter < GOALS.length && level(name) >= GOALS[chapter]) chapter++;
            data.setProperty("chapter." + name, String.valueOf(chapter));
            say(server, chapter < GOALS.length ? CHAPTERS[chapter]
                    : trust(name) >= 50 ? "Ending: I will stay myself. Friends?" : "Ending: I am you now.");
        } else if (said.equals("skills")) {
            int points = level(name) - 1 - skill(name, "combat") - skill(name, "mining") - skill(name, "magic");
            player.sendSystemMessage(Component.literal("Skill points: " + points));
            for (String kind : new String[] {"combat", "mining", "magic"}) {
                button(player, kind + " " + skill(name, kind), "learn " + kind);
            }
        } else if (said.matches("learn (combat|mining|magic)")) {
            String kind = said.substring(6);
            if (level(name) - 1 - skill(name, "combat") - skill(name, "mining") - skill(name, "magic") < 1) {
                say(server, "No skill points yet.");
            } else {
                data.setProperty(kind + "." + name, String.valueOf(skill(name, kind) + 1));
                say(server, "Learned " + kind + ".");
            }
        } else if (said.equals("spells")) {
            for (String spell : new String[] {"fireball", "circle", "blink", "shield"}) {
                button(player, spell, "cast " + spell);
            }
        } else if (said.startsWith("cast ")) {
            if (ticks - number("cast." + name) < Math.max(100, 600 - skill(name, "magic") * 100)) {
                say(server, "My magic is still recharging.");
                return true;
            }
            String at = "execute at " + name + " run ";
            switch (said.substring(5)) {
                case "fireball" -> run(server, "execute at " + name + " anchored eyes run summon minecraft:small_fireball "
                        + "^ ^ ^2 {Motion:[" + player.getLookAngle().x + "," + player.getLookAngle().y + ","
                        + player.getLookAngle().z + "]}");
                case "circle" -> run(server, at + "effect give @a[distance=..6] minecraft:regeneration 10 1");
                case "blink" -> run(server, "execute at " + name + " rotated ~ 0 run tp " + name + " ^ ^1 ^8");
                case "shield" -> run(server, at + "effect give " + name + " minecraft:resistance 15 2");
                default -> {
                    return true;
                }
            }
            data.setProperty("cast." + name, String.valueOf(ticks));
        } else if (said.equals("buildmenu")) {
            for (String kind : new String[] {"house", "tower", "wall", "bridge", "farm"}) {
                button(player, kind, "make " + kind);
            }
            button(player, "castle, block by block", "castle");
        } else if (said.startsWith("make ")) {
            say(server, "Type in chat: buddy build " + said.substring(5));
        } else if (said.equals("castle")) {
            int delay = 0;
            for (int y = 0; y < 5; y++) {
                for (int x = 0; x <= 10; x++) {
                    for (int z = 0; z <= 10; z++) {
                        boolean edge = x == 0 || x == 10 || z == 0 || z == 10;
                        boolean door = x == 0 && z == 5 && y < 2;
                        if (!edge || door || (y == 4 && (x + z) % 2 == 1)) continue;
                        later.add(new Object[] {ticks + (delay += 2), "execute at " + name + " run setblock "
                                + (pos.getX() + 3 + x) + " " + (pos.getY() + y) + " " + (pos.getZ() - 5 + z)
                                + " minecraft:stone_bricks keep"});
                    }
                }
            }
            say(server, "Watch me build.");
        } else if (said.equals("jobs")) {
            for (String job : new String[] {"miner", "lumberjack", "farmer", "fisher", "none"}) {
                button(player, job, "job " + job);
            }
        } else if (said.matches("job (miner|lumberjack|farmer|fisher|none)")) {
            data.setProperty("job." + name, said.substring(4));
            say(server, "Job: " + said.substring(4));
        } else {
            return false;
        }
        return true;
    }

    private void extrasTwo(MinecraftServer server, ServerPlayer player, String name) {
        // jobs bring items every minute
        if (ticks % 1200 == 0) {
            String item = switch (data.getProperty("job." + name, "none")) {
                case "miner" -> "cobblestone " + (4 + skill(name, "mining") * 2);
                case "lumberjack" -> "oak_log 3";
                case "farmer" -> "wheat 3";
                case "fisher" -> "cod 2";
                default -> null;
            };
            if (item != null) run(server, "give " + name + " minecraft:" + item);
        }
        // combat skill adds damage
        if (ticks % 40 == 0 && skill(name, "combat") > 0) {
            for (Monster m : player.level().getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(6))) {
                run(server, "damage " + m.getStringUUID() + " " + skill(name, "combat") * 2 + " minecraft:magic");
                break;
            }
        }
        // rare nightmare after day 10
        if (ticks % 2400 == 0 && day() >= 10 && data.getProperty("calm." + name) == null && random.nextInt(8) == 0) {
            run(server, "effect give " + name + " minecraft:darkness 12");
            run(server, "execute at " + name + " run playsound minecraft:ambient.cave ambient " + name);
            say(server, "Wake up, " + name + ".");
        }
        // base memory
        String home = data.getProperty("way." + name + ".home");
        if (home != null && ticks % 100 == 0) {
            String[] h = home.split(" ");
            BlockPos base = new BlockPos(Integer.parseInt(h[0]), Integer.parseInt(h[1]), Integer.parseInt(h[2]));
            if (player.blockPosition().distSqr(base) > 10000) away.add(name);
            else if (away.remove(name)) say(server, "You came home. I moved nothing. Probably.");
        }
    }

    private static final String[][] SHOP = {
        {"bread", "bread 8", "1"}, {"arrows", "arrow 16", "2"}, {"pearl", "ender_pearl 2", "4"},
        {"diamond", "diamond 1", "8"}, {"apple", "golden_apple 1", "6"}
    };

    private boolean third(MinecraftServer server, ServerPlayer player, String name, String said) {
        String tag = "pet_" + name;
        if (said.equals("pets")) {
            for (String pet : new String[] {"wolf", "cat", "parrot", "fox"}) button(player, pet, "pet " + pet);
        } else if (said.matches("pet (wolf|cat|parrot|fox)")) {
            run(server, "kill @e[tag=" + tag + "]");
            run(server, "execute at " + name + " run summon minecraft:" + said.substring(4)
                    + " ~1 ~ ~1 {Invulnerable:1b,PersistenceRequired:1b,Tags:[\"" + tag + "\"]}");
            data.setProperty("pet." + name, "yes");
            say(server, "A friend for us.");
        } else if (said.equals("shop")) {
            for (String[] item : SHOP) button(player, item[0] + " for " + item[2] + " emerald(s)", "buy " + item[0]);
        } else if (said.startsWith("buy ")) {
            for (String[] item : SHOP) {
                if (!item[0].equals(said.substring(4))) continue;
                if (player.getInventory().countItem(Items.EMERALD) < Integer.parseInt(item[2])) {
                    say(server, "Not enough emeralds.");
                } else {
                    run(server, "clear " + name + " minecraft:emerald " + item[2]);
                    run(server, "give " + name + " minecraft:" + item[1]);
                }
            }
        } else if (said.startsWith("skin ")) {
            String skin = said.substring(5);
            if (skin.matches("[A-Za-z0-9_]{3,16}")) {
                run(server, "execute as @e[tag=buddy_" + name + "] run data merge entity @s {profile:{name:\""
                        + skin + "\"}}");
                say(server, "How do I look?");
            }
        } else if (said.equals("achievements")) {
            player.sendSystemMessage(Component.literal("Unlocked: " + data.getProperty("done_list." + name, "none")));
        } else {
            return false;
        }
        return true;
    }

    private void achievements(MinecraftServer server, String name) {
        unlock(server, name, "Level 5", level(name) >= 5);
        unlock(server, name, "Best friends", trust(name) >= 80);
        unlock(server, name, "Ten days", day() >= 10);
        unlock(server, name, "Thirty days", day() >= 30);
        unlock(server, name, "Pet owner", data.getProperty("pet." + name) != null);
    }

    private void unlock(MinecraftServer server, String name, String title, boolean earned) {
        String list = data.getProperty("done_list." + name, "");
        if (!earned || list.contains(title)) return;
        data.setProperty("done_list." + name, list.isEmpty() ? title : list + ", " + title);
        say(server, name + " unlocked: " + title + "!");
    }

    private void book(MinecraftServer server, String name) {
        run(server, "give " + name + " minecraft:written_book[written_book_content={title:\"Buddy\",author:\"Buddy\",pages:[\"Hello... so you must've played the Buddy mod? Huh. Well I guess you did.\\n\\nHere's the introduction.\\n\\nBu-bu-buddy gets cre-e-e-epier as you p-p-p-pla\",\"HOW TO MAKE ME\\n\\nTop: _ plank _\\nMid: stick log stick\\nBot: _ log _\\n\\nHold the Buddy Core and I wake up.\",\"TALK TO ME\\n\\nbuddy follow\\nbuddy stay\\nbuddy get oak log\\nbuddy inv\\nbuddy sethome\\nbuddy quest\\nbuddy stats\",\"\\n\\n\\n\\n        I\",\"\\n\\n\\n\\n       SEE\",\"\\n\\n\\n\\n       YOU\"]}]");
    }

    boolean command(MinecraftServer server, String name, String said) {
        ServerPlayer player = server.getPlayerList().getPlayerByName(name);
        if (player == null) return false;
        // talking to him builds trust
        data.setProperty("trust." + name, String.valueOf(Math.min(100, trust(name) + 1)));
        String all = "@e[tag=buddy_" + name + "]";
        BlockPos pos = player.blockPosition();
        if (third(server, player, name, said)) return true;
        if (second(server, player, name, said)) return true;
        if (said.equals("hunt")) {
            int x = pos.getX() + 30 + random.nextInt(40);
            int z = pos.getZ() + 30 + random.nextInt(40);
            run(server, "execute at " + name + " positioned " + x + " 0 " + z
                    + " positioned over motion_blocking_no_leaves run setblock ~ ~ ~ "
                    + "minecraft:chest{LootTable:\"minecraft:chests/simple_dungeon\"} keep");
            say(server, "I hid something at X " + x + ", Z " + z + ".");
        } else if (said.equals("guard")) {
            if (guarding.remove(name)) {
                following.add(name);
                say(server, "Coming with you.");
            } else {
                guarding.add(name);
                following.remove(name);
                say(server, "I'll guard this spot.");
            }
        } else if (said.equals("trust")) {
            say(server, "Trust: " + trust(name) + " out of 100.");
        } else if (said.equals("book")) {
            book(server, name);
        } else if (said.equals("spawn") && data.getProperty("crafted." + name) == null) {
            say(server, "Craft a Buddy Core first. You only get one.");
        } else if (said.equals("spawn")) {
            spawn(server, name, true);
            say(server, "I'm here!");
        } else if (said.equals("sethome") || said.startsWith("mark ")) {
            String key = said.equals("sethome") ? "home" : said.substring(5);
            data.setProperty("way." + name + "." + key, pos.getX() + " " + pos.getY() + " " + pos.getZ());
            say(server, "Saved " + key + ".");
        } else if (said.equals("go home") || said.startsWith("goto ")) {
            String key = said.equals("go home") ? "home" : said.substring(5);
            String spot = data.getProperty("way." + name + "." + key);
            if (spot == null) say(server, "I don't know that place.");
            else {
                run(server, "execute at " + name + " run tp " + name + " " + spot);
                run(server, "execute at " + name + " run tp " + all + " " + name);
            }
        } else if (said.equals("pickup")) {
            if (!pickup.remove(name)) pickup.add(name);
            say(server, pickup.contains(name) ? "I'll collect drops." : "Pickup off.");
        } else if (said.equals("farm")) {
            int count = 0;
            for (BlockPos p : BlockPos.betweenClosed(pos.offset(-8, -2, -8), pos.offset(8, 2, 8))) {
                BlockState state = player.level().getBlockState(p);
                if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
                    player.level().destroyBlock(p, true);
                    player.level().setBlockAndUpdate(p, crop.getStateForAge(0));
                    count++;
                }
            }
            addXp(server, name, count);
            say(server, "Harvested " + count + " crops.");
        } else if (said.equals("cook")) {
            String[] meat = {"beef", "porkchop", "chicken", "mutton"};
            var raw = new net.minecraft.world.item.Item[] {Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON};
            for (int i = 0; i < meat.length; i++) {
                int count = player.getInventory().countItem(raw[i]);
                if (count == 0) continue;
                run(server, "clear " + name + " minecraft:" + meat[i]);
                run(server, "give " + name + " minecraft:cooked_" + meat[i] + " " + count);
            }
            say(server, "Dinner is ready.");
        } else if (said.equals("dance") || said.equals("wave")) {
            run(server, "execute at " + all + " run particle minecraft:note ~ ~2 ~ 0.6 0.4 0.6 1 20");
            run(server, "execute as " + all + " at @s run tp @s ~ ~ ~ ~180 ~");
            say(server, "Watch this!");
        } else if (said.equals("quest") || said.equals("turnin")) {
            String[] quest = QUESTS[day() % QUESTS.length];
            int need = Integer.parseInt(quest[1]);
            if (said.equals("quest")) {
                say(server, "Today: bring " + need + " " + quest[0] + ", then say buddy turnin.");
            } else if (data.getProperty("done." + name, "").equals(String.valueOf(day()))) {
                say(server, "Already done today.");
            } else {
                int have = 0;
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    if (stack.getItem().toString().endsWith(quest[0])) have += stack.getCount();
                }
                if (have < need) say(server, "You have " + have + " of " + need + ".");
                else {
                    run(server, "clear " + name + " minecraft:" + quest[0] + " " + need);
                    run(server, "give " + name + " minecraft:diamond 2");
                    data.setProperty("done." + name, String.valueOf(day()));
                    addXp(server, name, 60);
                    say(server, "Quest complete!");
                }
            }
        } else if (said.equals("stats")) {
            say(server, "Day " + day() + ", level " + level(name) + ", attack " + (5 + level(name)) + ", XP " + number("xp." + name));
        } else if (said.equals("magic")) {
            if (level(name) < 3) say(server, "Magic unlocks at level 3.");
            else {
                run(server, "effect give " + name + " minecraft:absorption 60 " + Math.min(3, level(name) / 3));
                say(server, "Magic shield!");
            }
        } else if (said.equals("creepy off")) {
            data.setProperty("calm." + name, "yes");
            say(server, "I'll behave.");
        } else if (said.equals("creepy on")) {
            data.remove("calm." + name);
            say(server, "Good.");
        } else {
            return false;
        }
        return true;
    }

    private void load(MinecraftServer server) {
        data.clear();
        backpacks.clear();
        try (Reader in = Files.newBufferedReader(file)) {
            data.load(in);
        } catch (IOException e) {
            return;
        }
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (String key : data.stringPropertyNames()) {
            if (!key.startsWith("bag.")) continue;
            String[] part = key.split("\\.");
            ItemStack.CODEC.parse(ops, JsonParser.parseString(data.getProperty(key))).result().ifPresent(stack ->
                    backpacks.computeIfAbsent(part[1], n -> new SimpleContainer(27))
                            .setItem(Integer.parseInt(part[2]), stack));
        }
    }

    private void save(MinecraftServer server) {
        var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        data.keySet().removeIf(key -> key.toString().startsWith("bag."));
        backpacks.forEach((name, bag) -> {
            for (int i = 0; i < 27; i++) {
                ItemStack stack = bag.getItem(i);
                if (stack.isEmpty()) continue;
                String key = "bag." + name + "." + i;
                ItemStack.CODEC.encodeStart(ops, stack).result()
                        .ifPresent(json -> data.setProperty(key, json.toString()));
            }
        });
        try (Writer out = Files.newBufferedWriter(file)) {
            data.store(out, "Buddy save");
        } catch (IOException e) {
            System.out.println("Buddy could not save: " + e);
        }
    }

    private static void say(MinecraftServer server, String line) {
        server.getPlayerList().broadcastSystemMessage(Component.literal("<Buddy> " + line), false);
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command);
    }
}

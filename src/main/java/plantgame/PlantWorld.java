package plantgame;

import com.google.gson.Gson;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.*;

/** Everything that happens on real farmland: items, crops and harvesting. */
public final class PlantWorld {
    private PlantWorld() {}
    private static final Gson GSON = new Gson();
    private static final String SEED = "plantgame_seed", FERT = "plantgame_fert";

    // ---- items ----
    private static String tag(ItemStack stack, String key) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getStringOr(key, "");
    }

    private static ItemStack item(net.minecraft.world.item.Item type, String key, String value,
                                  Component name, List<Component> lore) {
        ItemStack stack = new ItemStack(type);
        CompoundTag nbt = new CompoundTag();
        nbt.putString(key, value);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(nbt));
        stack.set(DataComponents.CUSTOM_NAME, name);
        stack.set(DataComponents.LORE, new ItemLore(lore));
        return stack;
    }

    private static ItemStack seedItem(Game.Seed s) {
        List<Component> lore = new ArrayList<>();
        lore.add(PlantMenu.text(describe(s), 0xBBBBBB));
        lore.add(PlantMenu.text("Big " + s.big + "  Small " + s.small, 0xBBBBBB));
        lore.add(PlantMenu.text("Yield boost +" + Math.round((s.yieldMult - 1) * 100) + "%", 0xBBBBBB));
        for (String m : s.mutations) lore.add(PlantMenu.text(m, mutationColor(m)));
        ItemStack stack = item(Items.WHEAT_SEEDS, SEED, GSON.toJson(s),
                PlantMenu.text(s.name() + " seed", PlantMenu.COLOR[s.rarity]), lore);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("plantgame", Crops.id(s.type)));
        if (!s.mutations.isEmpty()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    private static String describe(Game.Seed s) {
        return Game.RARITY[s.rarity] + (s.hybrid ? " hybrid" : "") + ", gen " + s.gen;
    }

    private static int mutationColor(String m) {
        return switch (m) {
            case "Gilded" -> 0xCC921D;
            case "Warped" -> 0xAA44FF;
            case "MASSIVE" -> 0xC49A6C;
            case "Fertilized" -> 0x90EE90;
            case "Chance" -> 0x55FFFF;
            default -> 0xAAAAAA;
        };
    }

    public static String takeSeeds(ServerPlayer player, Game.Player p, List<Game.Seed> chosen) {
        int n = 0;
        for (Game.Seed s : chosen) {
            if (player.getInventory().getFreeSlot() < 0) break;
            if (!p.seeds.remove(s)) continue;
            player.getInventory().add(seedItem(s));
            n++;
        }
        return "Took " + n + " seed(s).";
    }

    public static String takeFertiliser(ServerPlayer player, Game.Player p, int tier) {
        if (p.fert[tier] <= 0) return "You have none of that fertiliser.";
        ItemStack stack = item(Items.BONE_MEAL, FERT, Integer.toString(tier),
                PlantMenu.text(Game.FERT[tier] + " fertiliser", PlantMenu.COLOR[tier == 4 ? 5 : tier == 5 ? 6 : tier]),
                List.of(PlantMenu.text("Right-click a Plant Game crop", 0xBBBBBB)));
        if (!player.getInventory().add(stack)) return "Your inventory is full.";
        p.fert[tier]--;
        return "Took 1 " + Game.FERT[tier] + " fertiliser.";
    }

    public static String store(ServerPlayer player, Game.Player p) {
        Inventory inventory = player.getInventory();
        int n = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            String seed = tag(stack, SEED), fert = tag(stack, FERT);
            if (!seed.isEmpty() && p.seeds.size() + stack.getCount() <= Game.MAX_SEEDS) {
                for (int k = 0; k < stack.getCount(); k++) p.seeds.add(GSON.fromJson(seed, Game.Seed.class));
            } else if (!fert.isEmpty()) {
                p.fert[Integer.parseInt(fert)] += stack.getCount();
            } else continue;
            n += stack.getCount();
            inventory.setItem(i, ItemStack.EMPTY);
        }
        return "Stored " + n + " item(s).";
    }

    // ---- blocks ----
    private static PlantCropBlock crop(Game.Seed s) { return Crops.of(s.type); }

    private static String dim(Level level) { return level.dimension().identifier().toString(); }
    private static BlockPos pos(Game.Plant pl) { return new BlockPos(pl.x, pl.y, pl.z); }

    private static Level level(MinecraftServer server, String dim) {
        for (Level level : server.getAllLevels()) if (dim(level).equals(dim)) return level;
        return null;
    }

    private static Game.Plant at(Game.Player p, Level level, BlockPos pos) {
        for (Game.Plant pl : p.plants)
            if (pl.x == pos.getX() && pl.y == pos.getY() && pl.z == pos.getZ() && dim(level).equals(pl.dim)) return pl;
        return null;
    }

    private static boolean plant(ServerPlayer player, Level level, BlockPos soil, ItemStack stack) {
        Game.Player p = PlantGameMod.data(player);
        BlockPos above = soil.above();
        if (!level.getBlockState(soil).is(Blocks.FARMLAND) || !level.getBlockState(above).isAir()
                || p.plants.size() >= Game.MAX_PLANTS) return false;
        Game.Seed s = GSON.fromJson(tag(stack, SEED), Game.Seed.class);
        for (Game.Player other : PlantGameMod.everyone()) { // clear a stale record left on this spot
            Game.Plant old = at(other, level, above);
            if (old == null) continue;
            other.plants.remove(old);
            other.seeds.add(old.seed);
            remove(player.level().getServer(), old);
        }
        Game.Plant pl = Game.grow(p, s);
        pl.dim = dim(level);
        pl.x = above.getX();
        pl.y = above.getY();
        pl.z = above.getZ();
        level.setBlock(above, crop(s).stateFor(pl), 3);
        stack.shrink(1);
        showParents(player.level().getServer(), pl);
        return true;
    }

    private static void remove(MinecraftServer server, Game.Plant pl) {
        Level level = level(server, pl.dim);
        if (level != null && level.getBlockState(pos(pl)).is(crop(pl.seed))) level.setBlock(pos(pl), Blocks.AIR.defaultBlockState(), 3);
        run(server, pl, "kill @e[type=minecraft:item_display,tag=pg_" + pl.id + "]");
    }

    private static String harvest(MinecraftServer server, Game.Player p, Game.Plant pl) {
        int rarity = pl.fruitRarity();
        long y = Game.harvest(p, pl);
        remove(server, pl);
        return "Harvested " + pl.seed.name() + ": " + y + " " + Game.RARITY[rarity] + " fruit.";
    }

    public static String harvestAll(ServerPlayer player, Game.Player p) {
        MinecraftServer server = player.level().getServer();
        int n = 0;
        for (Game.Plant pl : new ArrayList<>(p.plants)) {
            Level level = level(server, pl.dim);
            if (!pl.ready() || level == null || !level.isLoaded(pos(pl))) continue;
            harvest(server, p, pl);
            n++;
        }
        return "Harvested " + n + " plant(s).";
    }

    private static void run(MinecraftServer server, Game.Plant pl, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "execute in " + pl.dim + " run " + command);
    }

    /** Hybrids carry a small copy of each other parent's fruit, using vanilla item displays. */
    private static void showParents(MinecraftServer server, Game.Plant pl) {
        Game.Seed s = pl.seed;
        if (!s.hybrid) return;
        double[][] spot = {{0.18, 0.3}, {0.82, 0.7}, {0.75, 0.18}};
        int n = 0;
        for (String chunk : s.chunks) for (String[] tier : Game.TYPES) for (String type : tier) {
            String start = switch (type) {
                case "Watermelon" -> "melon";
                case "Carolina Reaper" -> "reaper";
                case "Eggplant" -> "egg";
                default -> Game.chunk(type);
            };
            if (n >= 3 || !start.equals(chunk) || type.equals(s.type)) continue;
            run(server, pl, "summon minecraft:item_display " + (pl.x + spot[n][0]) + " " + (pl.y + 0.55) + " "
                    + (pl.z + spot[n][1]) + " {Tags:[\"pg_" + pl.id + "\"],billboard:\"vertical\","
                    + "item:{id:\"minecraft:wheat_seeds\",count:1,components:{\"minecraft:item_model\":\"plantgame:"
                    + Crops.id(type) + "\"}},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
                    + "translation:[0f,0f,0f],scale:[0.35f,0.35f,0.35f]}}");
            n++;
        }
    }

    /** Once a second: grow the blocks and notice destroyed crops. */
    public static void update(ServerPlayer player, Game.Player p) {
        MinecraftServer server = player.level().getServer();
        for (Game.Plant pl : new ArrayList<>(p.plants)) {
            if (pl.dim == null) { // plant from version 1, which had no farmland position
                p.plants.remove(pl);
                p.seeds.add(pl.seed);
                continue;
            }
            Level level = level(server, pl.dim);
            if (level == null || !level.isLoaded(pos(pl))) continue;
            PlantCropBlock block = crop(pl.seed);
            BlockState state = level.getBlockState(pos(pl));
            if (!state.is(block) || !level.getBlockState(pos(pl).below()).is(Blocks.FARMLAND)) { // trampled, flooded or blown up: the seed returns to storage
                p.plants.remove(pl);
                p.seeds.add(pl.seed);
                remove(server, pl);
                continue;
            }
            BlockState wanted = block.stateFor(pl);
            if (state != wanted) level.setBlock(pos(pl), wanted, 2);
        }
    }

    // ---- player actions ----
    public static void register() {
        UseBlockCallback.EVENT.register((user, level, hand, hit) -> {
            if (!(user instanceof ServerPlayer player)) // stops the client guessing that wheat was planted
                return tag(user.getItemInHand(hand), SEED).isEmpty() ? InteractionResult.PASS : InteractionResult.SUCCESS;
            if (player.isSpectator()) return InteractionResult.PASS;
            ItemStack stack = player.getItemInHand(hand);
            BlockPos clicked = hit.getBlockPos();
            Game.Player p = PlantGameMod.data(player);
            Game.Plant pl = at(p, level, clicked);
            if (pl == null) pl = at(p, level, clicked.above()); // clicked the farmland under a plant
            String fert = tag(stack, FERT);
            InteractionResult result;
            if (!fert.isEmpty()) {
                if (pl != null) {
                    if (Game.fertilise(p, pl, Integer.parseInt(fert))) stack.shrink(1);
                    result = InteractionResult.SUCCESS;
                } else if (level.getBlockState(clicked.below()).is(Blocks.FARMLAND)) {
                    result = InteractionResult.FAIL;
                } else return InteractionResult.PASS;
            } else if (pl != null) {
                if (hand == InteractionHand.MAIN_HAND) player.sendSystemMessage(Component.literal(
                        pl.ready() ? harvest(player.level().getServer(), p, pl)
                                : pl.seed.name() + " (" + describe(pl.seed) + ") " + String.join(", ", pl.seed.mutations)
                                + " ready in " + pl.remaining + "s"));
                result = InteractionResult.SUCCESS;
            } else if (!tag(stack, SEED).isEmpty() && level.getBlockState(clicked).is(Blocks.FARMLAND)) {
                result = plant(player, level, clicked, stack) ? InteractionResult.SUCCESS : InteractionResult.FAIL;
                if (player.isShiftKeyDown()) plantNearby(player, level, clicked);
            } else return InteractionResult.PASS;
            player.containerMenu.sendAllDataToRemote();
            return result;
        });

        PlayerBlockBreakEvents.BEFORE.register((level, user, pos, state, blockEntity) -> {
            if (!(user instanceof ServerPlayer player) || !(state.getBlock() instanceof PlantCropBlock)) return true;
            Game.Player mine = PlantGameMod.data(player);
            Game.Plant pl = at(mine, level, pos);
            if (pl == null) return !PlantGameMod.ownedByAnyone(p -> at(p, level, pos) != null);
            MinecraftServer server = player.level().getServer();
            if (pl.ready()) player.sendSystemMessage(Component.literal(harvest(server, mine, pl)));
            else if (player.isShiftKeyDown()) { // dig it up and get the seed back
                mine.plants.remove(pl);
                mine.seeds.add(pl.seed);
                remove(server, pl);
                player.sendSystemMessage(Component.literal("Dug up. The seed is back in storage."));
            } else player.sendSystemMessage(Component.literal("Still growing. Sneak and break to dig it up."));
            return false;
        });
    }

    private static void plantNearby(ServerPlayer player, Level level, BlockPos centre) {
        Inventory inventory = player.getInventory();
        List<ItemStack> seeds = new ArrayList<>();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if (!tag(inventory.getItem(i), SEED).isEmpty()) seeds.add(inventory.getItem(i));
        for (BlockPos soil : BlockPos.betweenClosed(centre.offset(-4, 0, -4), centre.offset(4, 0, 4))) {
            seeds.removeIf(ItemStack::isEmpty);
            if (seeds.isEmpty()) return;
            plant(player, level, soil.immutable(), seeds.get(0));
        }
    }
}

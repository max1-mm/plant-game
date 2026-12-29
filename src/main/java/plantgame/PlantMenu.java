package plantgame;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.*;

/** A double-chest screen used as the game's GUI. Items are buttons and can never be taken out. */
public class PlantMenu extends ChestMenu {
    private enum Page { MAIN, SEEDS, GARDEN, FERT, EGGS, PETS, AUTO }

    private static final int PER_PAGE = 36;
    static final int[] COLOR = {0xAAAAAA, 0x55FF55, 0x55FFFF, 0xFFAA00, 0xCC66FF, 0xCC2222, 0xAA3355};
    static final Item[][] CROPS = {
        {Items.POTATO, Items.CARROT, Items.APPLE, Items.BEETROOT, Items.POISONOUS_POTATO, Items.BROWN_MUSHROOM},
        {Items.SWEET_BERRIES, Items.GLOW_BERRIES, Items.SWEET_BERRIES, Items.APPLE, Items.WHEAT_SEEDS},
        {Items.MELON_SLICE, Items.PUMPKIN, Items.BAKED_POTATO, Items.WHEAT_SEEDS},
        {Items.CHORUS_FRUIT, Items.BAMBOO, Items.MELON_SLICE},
        {Items.CHORUS_FRUIT, Items.BROWN_MUSHROOM},
        {Items.BLAZE_POWDER, Items.GOLDEN_APPLE},
        {Items.WITHER_ROSE}};

    private final ServerPlayer owner;
    private final SimpleContainer view;
    private final Map<Integer, Click> buttons = new HashMap<>();
    private final Set<Game.Seed> selected = new LinkedHashSet<>();
    private Game.Pet selectedPet;
    private Page page = Page.MAIN;
    private int offset = 0, tool = -1;
    private String message = "Welcome to Plant Game";

    private interface Click { void run(boolean right); }

    private PlantMenu(int id, Inventory inventory, ServerPlayer owner, SimpleContainer view) {
        super(MenuType.GENERIC_9x6, id, inventory, view, 6);
        this.owner = owner;
        this.view = view;
        redraw();
    }

    public static void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) ->
                new PlantMenu(id, inventory, player, new SimpleContainer(54)), Component.literal("Plant Game")));
    }

    @Override
    public void clicked(int slotId, int clickData, ContainerInput input, Player player) {
        // super is deliberately not called, so nothing can be moved.
        Click click = buttons.get(slotId);
        if (click != null && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE)) {
            click.run(clickData == 1);
            redraw();
        }
        sendAllDataToRemote();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }

    static Component text(String value, int color) {
        return Component.literal(value).withColor(color).withStyle(style -> style.withItalic(false));
    }

    private void button(int slot, Item item, String name, int color, Click click, String... lore) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, text(name, color));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) lines.add(text(line, 0xBBBBBB));
        stack.set(DataComponents.LORE, new ItemLore(lines));
        view.setItem(slot, stack);
        if (click != null) buttons.put(slot, click);
    }

    private void model(int slot, String type) {
        view.getItem(slot).set(DataComponents.ITEM_MODEL,
                Identifier.fromNamespaceAndPath("plantgame", Crops.id(type)));
    }

    private void go(Page next) {
        page = next;
        offset = 0;
        tool = -1;
        selected.clear();
        selectedPet = null;
    }

    public void redraw() {
        Game.Player p = PlantGameMod.data(owner);
        view.clearContent();
        buttons.clear();
        selected.retainAll(p.seeds);
        button(4, Items.EMERALD, "Credits: " + p.credits, 0x55FF55, null, message);
        if (page != Page.MAIN) button(0, Items.ARROW, "Back", 0xFFFFFF, r -> go(Page.MAIN));
        switch (page) {
            case MAIN -> main(p);
            case SEEDS -> seeds(p);
            case GARDEN -> garden(p);
            case FERT -> fertiliser(p, false, 45);
            case EGGS -> eggs(p);
            case PETS -> pets(p);
            case AUTO -> autoDelete(p);
        }
    }

    private void paging(int size) {
        offset = Math.max(0, Math.min(offset, Math.max(0, (size - 1) / PER_PAGE)));
        if (offset > 0) button(1, Items.FEATHER, "Previous page", 0xFFFFFF, r -> offset--);
        if ((offset + 1) * PER_PAGE < size) button(7, Items.FEATHER, "Next page", 0xFFFFFF, r -> offset++);
    }

    private void main(Game.Player p) {
        button(19, Items.WHEAT_SEEDS, "Seeds", 0xF1B35F, r -> go(Page.SEEDS), p.seeds.size() + " seeds");
        button(21, Items.COMPOSTER, "Garden", 0xA5DFE6, r -> go(Page.GARDEN), p.plants.size() + " plants");
        button(23, Items.BONE_MEAL, "Fertiliser", 0xB7DC85, r -> go(Page.FERT));
        button(25, Items.EGG, "Eggs", 0xD9A9EF, r -> go(Page.EGGS), p.incubating.size() + " incubating");
        button(29, Items.BONE, "Pets", 0xD9A9EF, r -> go(Page.PETS), p.pets.size() + " pets");
        List<String> fruit = new ArrayList<>();
        for (int i = 0; i < 7; i++) if (p.fruit[i] > 0)
            fruit.add(Game.RARITY[i] + ": " + p.fruit[i] + " x " + Game.fruitValue(p, i));
        button(31, Items.CHEST, "Sell all fruit", 0xFFFF55, r -> message = Game.sellAll(p), fruit.toArray(String[]::new));
        button(33, Items.NETHER_STAR, p.won ? "Game complete!" : "Win the game", 0xFFDD77,
                r -> message = Game.win(p), "Cost: " + Game.WIN_COST);
    }

    private void seeds(Game.Player p) {
        List<Game.Seed> list = new ArrayList<>(p.seeds);
        list.sort(Comparator.<Game.Seed>comparingInt(s -> -s.rarity).thenComparingDouble(s -> -s.big));
        paging(list.size());
        for (int i = offset * PER_PAGE, slot = 9; i < list.size() && slot < 45; i++, slot++) {
            Game.Seed s = list.get(i);
            boolean on = selected.contains(s);
            button(slot, on ? Items.SLIME_BALL : CROPS[s.rarity][index(s)], (on ? "[x] " : "") + s.name(),
                    COLOR[s.rarity], r -> { if (!selected.remove(s)) selected.add(s); },
                    Game.RARITY[s.rarity] + (s.hybrid ? " hybrid" : "") + ", gen " + s.gen,
                    "Big " + s.big + "  Small " + s.small,
                    "Yield boost +" + Math.round((s.yieldMult - 1) * 100) + "%",
                    s.mutations.isEmpty() ? "No mutations" : String.join(", ", s.mutations));
            if (!on) model(slot, s.type);
        }
        long price = Game.price(p, Game.PACK_COST);
        button(2, Items.PAPER, "Buy 1 seed pack", 0xFFFFFF, r -> message = Game.buyPacks(p, 1), price + " credits, 5 seeds");
        button(3, Items.BOOK, "Buy 10 seed packs", 0xFFFFFF, r -> message = Game.buyPacks(p, 10));
        button(5, Items.CHEST, "Buy max packs", 0xFFFFFF, r -> message = Game.buyPacks(p, Long.MAX_VALUE),
                "Seed limit: " + Game.MAX_SEEDS);
        button(6, Items.LAVA_BUCKET, "Auto delete", 0xFF5555, r -> go(Page.AUTO));
        button(45, Items.COMPOSTER, "Take selected seeds", 0x55FF55, r -> {
            message = PlantWorld.takeSeeds(owner, p, new ArrayList<>(selected));
            selected.retainAll(p.seeds);
        }, "Then right-click farmland to plant", "Sneak + right-click plants nearby farmland");
        button(46, Items.HOPPER, "Store held items", 0x55FF55, r -> message = PlantWorld.store(owner, p),
                "Puts seed and fertiliser items back");
        button(47, Items.ANVIL, "Breed selected", 0xFFFF55, r -> used(Game.breed(p, new ArrayList<>(selected))),
                "Same plant. 3+ seeds are folded together.");
        button(48, Items.END_CRYSTAL, "Hybridise selected", 0x55FFFF, r -> used(Game.hybridise(p, new ArrayList<>(selected))),
                "Pairs of the same rarity, in the order picked");
        button(49, Items.WITHER_ROSE, "Harmonise", 0xAA3355, r -> used(Game.harmonise(p, new ArrayList<>(selected))),
                p.balanced ? "5 Secret hybrids" : "10 Secret, 5 Mythic, 3 hybrids",
                Game.HARMONISE_COST + " credits");
        button(51, Items.BUCKET, "Clear selection", 0xFFFFFF, r -> selected.clear(), selected.size() + " selected");
        button(53, Items.BARRIER, "Delete selected", 0xFF5555, r -> {
            if (!r) { message = "Right-click to confirm deleting " + selected.size() + " seed(s)."; return; }
            p.seeds.removeAll(selected);
            message = "Deleted.";
            selected.clear();
        }, "Right-click to confirm");
    }

    private void used(String result) {
        message = result;
        selected.retainAll(PlantGameMod.data(owner).seeds);
    }

    static int index(Game.Seed s) {
        return Math.max(0, Arrays.asList(Game.TYPES[s.rarity]).indexOf(s.type));
    }

    private void garden(Game.Player p) {
        paging(p.plants.size());
        for (int i = offset * PER_PAGE, slot = 9; i < p.plants.size() && slot < 45; i++, slot++) {
            Game.Plant plant = p.plants.get(i);
            Game.Seed s = plant.seed;
            button(slot, CROPS[s.rarity][index(s)], s.name() + (plant.ready() ? " (ready)" : ""), COLOR[s.rarity], null,
                    plant.ready() ? "Ready" : "Ready in " + plant.remaining + "s",
                    "At " + plant.x + ", " + plant.y + ", " + plant.z,
                    plant.dim);
            model(slot, s.type);
        }
        button(8, Items.CHEST, "Harvest all", 0x55FF55, r -> message = PlantWorld.harvestAll(owner, p),
                "Only plants in loaded areas");
    }

    private void fertiliser(Game.Player p, boolean egg, int row) {
        long[] inventory = egg ? p.eggFert : p.fert;
        button(egg ? 3 : 2, Items.BONE_MEAL, egg ? "Buy egg fertiliser" : "Buy fertiliser", 0xFFFFFF,
                r -> message = Game.buyFert(p, egg, r ? 10 : 1),
                Game.price(p, Game.FERT_COST) + " credits each", "Right-click buys 10");
        for (int t = 0; t < 6; t++) {
            int tier = t;
            String name = Game.FERT[t] + (egg ? " egg fertiliser" : " fertiliser");
            Click click = egg ? r -> { if (r && tier > 0) message = Game.craft(p, true, tier); else tool = tool == tier ? -1 : tier; }
                    : r -> {
                    if (r) message = PlantWorld.takeFertiliser(owner, p, tier);
                    else if (tier > 0) message = Game.craft(p, false, tier);
                };
            button(row + t, Items.BONE_MEAL, (egg && tool == t ? "[x] " : "") + name, COLOR[t == 4 ? 5 : t == 5 ? 6 : t], click,
                    "Owned: " + inventory[t],
                    t > 0 ? (egg ? "Right-click" : "Click") + " to craft from " + Game.CRAFT[t] + " " + Game.FERT[t - 1] : "Lowest tier",
                    egg ? "Click, then click an egg to use" : "Right-click: take one, then use it on a crop");
        }
    }

    private void eggs(Game.Player p) {
        paging(p.incubating.size());
        for (int i = offset * PER_PAGE, slot = 9; i < p.incubating.size() && slot < 45; i++, slot++) {
            Game.Egg e = p.incubating.get(i);
            button(slot, Items.EGG, Game.RARITY[e.rarity] + " egg", COLOR[e.rarity], r -> {
                if (tool >= 0) message = Game.fertilise(p, e, tool) ? "Fertilised." : "Cannot fertilise that.";
            }, e.remaining <= 0 ? "Ready to hatch" : "Hatches in " + e.remaining + "s");
        }
        button(2, Items.EGG, "Buy a pet egg", 0xFFFFFF, r -> message = Game.buyEgg(p), Game.price(p, Game.EGG_COST) + " credits");
        button(5, Items.HOPPER, "Incubate all", 0xFFFFFF, r -> message = Game.incubateAll(p),
                "Waiting eggs: " + Arrays.stream(p.eggs).sum());
        button(6, Items.CHEST, "Hatch all ready", 0x55FF55, r -> message = Game.hatchReady(p));
        fertiliser(p, true, 46);
    }

    private void pets(Game.Player p) {
        List<Game.Pet> list = new ArrayList<>(p.pets);
        list.sort(Comparator.<Game.Pet, String>comparing(x -> x.species).thenComparingDouble(x -> -x.weight));
        paging(list.size());
        for (int i = offset * PER_PAGE, slot = 9; i < list.size() && slot < 45; i++, slot++) {
            Game.Pet pet = list.get(i);
            button(slot, pet == selectedPet ? Items.SLIME_BALL : Items.NAME_TAG, pet.species, COLOR[pet.rarity], r -> {
                if (selectedPet == null) selectedPet = pet;
                else if (selectedPet == pet) selectedPet = null;
                else {
                    message = Game.breedPets(p, selectedPet, pet);
                    selectedPet = null;
                }
            }, Game.RARITY[pet.rarity] + ", gen " + pet.gen + ", weight " + pet.weight,
                    "+" + Math.round(pet.bonus() * 1000) / 10.0 + "% " + Game.PET_EFFECT[pet.rarity],
                    "Click two of a species to breed");
        }
    }

    private void autoDelete(Game.Player p) {
        for (int i = 0; i < 6; i++) {
            int r = i;
            button(19 + i, p.autoDelete[i] ? Items.BARRIER : Items.PAPER,
                    Game.RARITY[i] + ": " + (p.autoDelete[i] ? "DELETE" : "keep"), COLOR[i], right -> {
                        p.autoDelete[r] = !p.autoDelete[r];
                        Game.applyAutoDelete(p);
                    }, "Deleted seeds pay a few credits");
        }
        button(30, Items.CLOCK, "Big gene minimum: " + (p.geneThreshold == 0 ? "off" : p.geneThreshold), 0xFFFFFF, right -> {
            p.geneThreshold = right || p.geneThreshold >= 800 ? 0 : p.geneThreshold == 0 ? 25 : p.geneThreshold * 2;
            Game.applyAutoDelete(p);
        }, "Click to raise, right-click to turn off");
        button(32, Items.NETHER_STAR, "Keep mutated seeds: " + (p.keepMutated ? "yes" : "no"), 0xFFDD77, right -> {
            p.keepMutated = !p.keepMutated;
            Game.applyAutoDelete(p);
        });
    }
}

package plantgame;

import java.util.*;

/** All game rules, ported from the Python version. No Minecraft imports, so it can be tested alone. */
public final class Game {
    private Game() {}
    public static final Random R = new Random();

    public static final String[] RARITY = {"Common", "Uncommon", "Rare", "Legendary", "Mythic", "Secret", "Divine"};
    public static final int SECRET = 5, DIVINE = 6;
    public static final String[][] TYPES = {
        {"Potato", "Carrot", "Tomato", "Beetroot", "Onion", "Mushrooms"},
        {"Strawberry", "Blueberry", "Blackberry", "Pepper", "Garlic"},
        {"Watermelon", "Pumpkin", "Sweet Potato", "Olives"},
        {"Eggplant", "Bamboo", "Kiwi"},
        {"Dragon Fruit", "Coconut"},
        {"Carolina Reaper", "Pineapple"},
        {"Thelmathorn"}};
    static final double[] PACK_WEIGHT = {0.6, 0.25, 0.089, 0.041, 0.015, 0.005, 0};
    static final int[] FRUIT_VALUE = {15, 35, 50, 100, 1000, 9999, 3500};
    static final int[] GROW = {10, 25, 50, 120, 300, 600, 626};
    static final int[] DELETE_VALUE = {5, 10, 25, 45, 150, 1000, 0};
    static final int[] HYBRID_COST = {100, 175, 250, 750, 1500, 2500};
    public static final long PACK_COST = 100, FERT_COST = 900, EGG_COST = 7500,
            HARMONISE_COST = 162_000, WIN_COST = 10_000_000_000L;
    public static final int MAX_SEEDS = 10_000, MAX_PLANTS = 500, MAX_PETS = 1_000;

    public static final String[] FERT = {"Common", "Uncommon", "Rare", "Legendary", "Secret", "Divine"};
    static final double[] FERT_WEIGHT = {69, 20, 7.5, 4.25, 0.25, 0};
    /** How many of the tier below make one of each tier (your crafting grid patterns). */
    public static final int[] CRAFT = {0, 3, 5, 4, 5, 9};

    static final double[] EGG_WEIGHT = {55, 25, 10, 7.5, 2.4, 0.1};
    static final int[] HATCH = {120, 180, 300, 600, 1200, 1800};
    public static final String[][] SPECIES = {
        {"Dog", "Cat", "Rabbit", "Mouse", "Goldfish", "Pigeon"},
        {"Gerbil", "Quail", "Guinea Pig", "Chicken", "Dove"},
        {"Snake", "Ferret", "Hedgehog", "Finch"},
        {"Bearded Dragon", "Macaw", "Opossum"},
        {"Fennec Fox", "Sugar Glider"},
        {"Olive"}};
    static final double[] PET_BASE = {0.015, 0.125, 0.015, 0.005, 0.05, 0.50};
    static final double[] PET_PER = {0.003, 0.015, 0.003, 0.0025, 0.005, 0.05};
    static final int[] PET_STEP = {35, 35, 35, 30, 50, 45};
    public static final String[] PET_EFFECT = {"faster growth", "fertiliser strength", "fruit value",
        "seed mutation chance", "shop discount", "Secret luck"};

    static final String[] MUTATIONS = {"Big", "Chance", "Fertilized", "Gilded", "MASSIVE", "Warped"};
    static final double[] MUTATION_WEIGHT = {55, 20, 20, 4.5, 0.4, 0.1};

    public static class Seed {
        public String type, hybridName;
        public double big, small, yieldMult = 1, fertMult = 1;
        public int gen = 1, rarity;
        public boolean hybrid;
        public List<String> chunks = new ArrayList<>();
        public TreeSet<String> mutations = new TreeSet<>();
        public boolean has(String m) { return mutations.contains(m); }
        public String name() { return hybrid ? hybridName : type; }
    }

    public static class Plant {
        public Seed seed;
        public double size;
        public long remaining, total;
        public String id, dim;              // where the crop stands in the world
        public int x, y, z;
        public boolean ready() { return remaining <= 0; }
        public int fruitRarity() { return seed.has("Warped") && seed.rarity != DIVINE ? seed.rarity + 1 : seed.rarity; }
        public long yield() { return Game.yield(seed, size); }
    }

    public static class Egg { public int rarity; public long remaining; }

    public static class Pet {
        public int rarity, gen = 1;
        public String species;
        public double big, small, weight;
        public double bonus() {
            double b = PET_BASE[rarity] + Math.floor(Math.max(0, weight - 100) / PET_STEP[rarity]) * PET_PER[rarity];
            return rarity == 4 ? Math.min(b, 0.90) : b;
        }
    }

    public static class Player {
        public long credits = 100;
        public List<Seed> seeds = new ArrayList<>();
        public List<Plant> plants = new ArrayList<>();
        public long[] fruit = new long[7];
        public long[] fert = new long[6], eggFert = new long[6], eggs = new long[6];
        public List<Egg> incubating = new ArrayList<>();
        public List<Pet> pets = new ArrayList<>();
        public boolean balanced, won;
        public boolean[] autoDelete = new boolean[6];
        public double geneThreshold = 0;
        public boolean keepMutated = true;
    }

    static double round(double v) { return Math.round(v * 100) / 100.0; }
    static double between(double a, double b) { return a + R.nextDouble() * (b - a); }
    static long add(long a, long b) { long s = a + b; return s < 0 ? Long.MAX_VALUE : s; }

    static int weighted(double[] weights) {
        double total = 0;
        for (double w : weights) total += w;
        double roll = R.nextDouble() * total;
        for (int i = 0; i < weights.length; i++) {
            roll -= weights[i];
            if (roll < 0 && weights[i] > 0) return i;
        }
        return 0;
    }

    // ---- pet bonuses ----
    static double petMultiplier(Player p, int rarity) {
        double m = 1;
        for (Pet pet : p.pets) if (pet.rarity == rarity)
            m *= rarity == 0 ? Math.max(0.01, 1 - pet.bonus()) : 1 + pet.bonus();
        return m;
    }
    static double mutationChance(Player p) {
        double c = 0.015;
        for (Pet pet : p.pets) if (pet.rarity == 3) c += pet.bonus();
        return Math.min(1, c);
    }
    public static long price(Player p, long base) {
        double m = 1;
        for (Pet pet : p.pets) if (pet.rarity == 4) m *= Math.max(0.10, 1 - pet.bonus());
        return Math.max(1, Math.round(base * (1 - Math.min(0.90, 1 - m))));
    }
    public static long fruitValue(Player p, int rarity) { return Math.round(FRUIT_VALUE[rarity] * petMultiplier(p, 2)); }

    // ---- seeds ----
    static void applyMutations(Seed s) {
        if (s.has("Big")) { s.big *= 1.2; s.small *= 0.925; }
        if (s.has("Chance")) { s.big += between(-100, 125); s.small += between(-100, 125); }
        if (s.has("MASSIVE")) s.big += between(262, 3462);
        s.big = round(s.big);
        s.small = round(s.small);
    }

    static Seed newSeed(Player p) {
        Seed s = new Seed();
        s.rarity = weighted(PACK_WEIGHT);
        s.type = TYPES[s.rarity][R.nextInt(TYPES[s.rarity].length)];
        s.big = round(between(0, 100));
        s.small = round(between(0, 100));
        if (R.nextDouble() <= mutationChance(p)) s.mutations.add(MUTATIONS[weighted(MUTATION_WEIGHT)]);
        applyMutations(s);
        return s;
    }

    static boolean unwanted(Player p, Seed s) {
        if (s.rarity == DIVINE || (p.keepMutated && !s.mutations.isEmpty())) return false;
        return (!s.hybrid && p.autoDelete[s.rarity]) || (p.geneThreshold > 0 && s.big < p.geneThreshold);
    }

    public static int applyAutoDelete(Player p) {
        int before = p.seeds.size();
        p.seeds.removeIf(s -> {
            if (!unwanted(p, s)) return false;
            p.credits = add(p.credits, DELETE_VALUE[s.rarity]);
            return true;
        });
        return before - p.seeds.size();
    }

    public static String buyPacks(Player p, long packs) {
        long cost = price(p, PACK_COST);
        packs = Math.min(packs, Math.min(p.credits / cost, (MAX_SEEDS - p.seeds.size()) / 5));
        if (packs <= 0) return p.credits < cost ? "Not enough credits." : "Seed inventory is full.";
        p.credits -= packs * cost;
        for (long i = 0; i < packs * 5; i++) p.seeds.add(newSeed(p));
        int deleted = applyAutoDelete(p);
        return "Opened " + packs + " pack(s)" + (deleted > 0 ? ", auto-deleted " + deleted : "") + ".";
    }

    static long yield(Seed s, double size) {
        long y = Math.max(1, (long) Math.floor(size / 8));
        if (s.yieldMult != 1) y = Math.max(1, (long) (y * s.yieldMult + 0.5));
        if (s.has("Gilded")) y = Math.max(1, (long) (y * 3.0 + 0.5));
        if (s.has("Warped") && s.rarity == DIVINE) y = Math.max(1, (long) (y * 2.5 + 0.5));
        if (s.fertMult != 1) y = Math.max(1, (long) (y * s.fertMult + 0.5));
        return y;
    }

    /** Starts a seed growing. The caller places the crop and has already taken the seed. */
    public static Plant grow(Player p, Seed s) {
        Plant pl = new Plant();
        pl.id = UUID.randomUUID().toString().replace("-", "");
        pl.seed = s;
        pl.size = Math.max(1, round(s.big - 0.5 * s.small + between(-5, 5)));
        double time = s.rarity == DIVINE ? 626
                : GROW[s.rarity] * Math.pow(between(1.005, 1.05), Math.min(pl.yield(), 45));
        long t = Math.max(1, Math.round(time));
        if (s.has("Fertilized")) t = Math.max(1, Math.round(t * 0.45));
        t = Math.max(1, Math.round(t * petMultiplier(p, 0)));
        pl.total = pl.remaining = t;
        p.plants.add(pl);
        return pl;
    }

    public static long harvest(Player p, Plant pl) {
        if (!pl.ready() || !p.plants.remove(pl)) return 0;
        long y = pl.yield();
        p.fruit[pl.fruitRarity()] = add(p.fruit[pl.fruitRarity()], y);
        return y;
    }

    public static String sellAll(Player p) {
        long total = 0;
        for (int i = 0; i < 7; i++) {
            double v = (double) p.fruit[i] * fruitValue(p, i);
            total = add(total, (long) v);
            p.fruit[i] = 0;
        }
        p.credits = add(p.credits, total);
        return "Sold fruit for " + total + " credits.";
    }

    // ---- breeding, hybrids, harmonise ----
    static TreeSet<String> inherit(Seed a, Seed b, boolean hybrid) {
        TreeSet<String> out = new TreeSet<>(), all = new TreeSet<>(a.mutations);
        all.addAll(b.mutations);
        for (String m : all) {
            double chance = switch (m) {
                case "Big" -> hybrid ? 0.75 : 0.55;
                case "Fertilized" -> 0.975;
                case "Gilded" -> hybrid ? 0.99 : 0.85;
                case "Warped" -> 1.0;
                default -> 0;
            };
            if (R.nextDouble() < chance) out.add(m);
        }
        return out;
    }

    static String chunk(String name) {
        String c = name.replace(" ", "").toLowerCase(Locale.ROOT);
        return c.length() <= 4 ? c : c.substring(0, 4);
    }

    static List<String> chunks(Seed a, Seed b) {
        if (a.type.equals(b.type)) return new ArrayList<>(List.of(chunk(a.type), chunk(b.type)));
        LinkedHashSet<String> set = new LinkedHashSet<>();
        set.addAll(a.hybrid ? a.chunks : List.of(chunk(a.type)));
        set.addAll(b.hybrid ? b.chunks : List.of(chunk(b.type)));
        List<String> out = new ArrayList<>(set);
        Set<String> parents = Set.of(a.type, b.type);
        if (parents.contains("Pineapple")) { out.remove("pine"); out.add(0, "pine"); }
        if (parents.contains("Eggplant")) { out.remove("eggp"); out.remove("egg"); out.add(0, "egg"); }
        if (parents.contains("Watermelon")) { out.remove("wate"); out.remove("melon"); out.add("melon"); }
        if (parents.contains("Carolina Reaper")) { out.remove("caro"); out.remove("reaper"); out.add("reaper"); }
        return out;
    }

    static Seed divine(Seed a, Seed b) {
        Seed s = new Seed();
        s.type = "Thelmathorn";
        s.rarity = DIVINE;
        s.big = round((a.big + b.big) * 2);
        s.small = round((a.small + b.small) * 0.05);
        s.gen = Math.max(a.gen, b.gen) + 1;
        s.yieldMult = round(1 + Math.max(0, a.yieldMult - 1) + Math.max(0, b.yieldMult - 1));
        s.mutations = inherit(a, b, false);
        return s;
    }

    public static boolean canBreed(Seed a, Seed b) {
        if (a.rarity == DIVINE || b.rarity == DIVINE) return a.rarity == b.rarity;
        if (a.hybrid || b.hybrid) return a.hybrid && b.hybrid && a.rarity == b.rarity;
        return a.type.equals(b.type);
    }

    static Seed child(Seed a, Seed b) {
        if (a.rarity == DIVINE) return divine(a, b);
        Seed s = new Seed();
        s.type = a.type;
        s.rarity = a.rarity;
        double diff = round(Math.abs(a.small - b.small));
        s.small = round(diff + diff / 10);
        double sum = round(a.big + b.big);
        s.big = round(sum - sum / 10);
        s.gen = Math.max(a.gen, b.gen) + 1;
        s.mutations = inherit(a, b, false);
        applyMutations(s);
        if (a.hybrid) {
            s.hybrid = true;
            s.chunks = chunks(a, b);
            s.hybridName = String.join("", s.chunks);
            s.yieldMult = round((a.yieldMult + b.yieldMult) / 2);
        }
        return s;
    }

    /** Folds the chosen seeds together one at a time. With two seeds this is a normal breed. */
    public static String breed(Player p, List<Seed> chosen) {
        if (chosen.size() < 2) return "Select at least 2 seeds.";
        for (Seed s : chosen) if (!canBreed(chosen.get(0), s))
            return "Breed the same plant (or hybrids of the same rarity).";
        Seed current = chosen.get(0);
        for (int i = 1; i < chosen.size(); i++) current = child(current, chosen.get(i));
        p.seeds.removeAll(chosen);
        p.seeds.add(current);
        return "Bred " + current.name() + " (gen " + current.gen + ", big " + current.big + ").";
    }

    static Seed cross(Seed a, Seed b) {
        Seed s = new Seed();
        s.type = R.nextBoolean() ? a.type : b.type;
        s.rarity = a.rarity;
        s.hybrid = true;
        s.big = round(a.big + b.big);
        s.small = round(Math.abs(a.small - b.small));
        s.mutations = inherit(a, b, true);
        applyMutations(s);
        if (a.hybrid || b.hybrid) {
            double boost = between(0.70, 1.55);
            if (a.hybrid) boost += Math.max(0, a.yieldMult - 1);
            if (b.hybrid) boost += Math.max(0, b.yieldMult - 1);
            s.yieldMult = round(1 + boost);
        } else s.yieldMult = round(between(1.70, 2.55));
        s.gen = Math.max(a.gen, b.gen) + 1;
        s.chunks = chunks(a, b);
        s.hybridName = String.join("", s.chunks);
        return s;
    }

    /** Hybridises the chosen seeds in pairs, in the order picked. */
    public static String hybridise(Player p, List<Seed> chosen) {
        if (chosen.size() < 2 || chosen.size() % 2 != 0) return "Select an even number of seeds.";
        int rarity = chosen.get(0).rarity;
        for (Seed s : chosen) if (s.rarity != rarity) return "Seeds must share a rarity.";
        long cost = rarity == DIVINE ? 0 : (long) HYBRID_COST[rarity] * (chosen.size() / 2);
        if (p.credits < cost) return "That costs " + cost + " credits.";
        p.credits -= cost;
        Seed last = null;
        for (int i = 0; i < chosen.size(); i += 2) {
            last = rarity == DIVINE ? divine(chosen.get(i), chosen.get(i + 1)) : cross(chosen.get(i), chosen.get(i + 1));
            p.seeds.add(last);
        }
        p.seeds.removeAll(chosen);
        return "Created " + chosen.size() / 2 + " seed(s), last: " + last.name() + ". Cost " + cost + ".";
    }

    public static String harmonise(Player p, List<Seed> chosen) {
        long secret = chosen.stream().filter(s -> !s.hybrid && s.rarity == SECRET).count();
        long mythic = chosen.stream().filter(s -> !s.hybrid && s.rarity == 4).count();
        long hybrid = chosen.stream().filter(s -> s.hybrid && s.rarity != DIVINE).count();
        long secretHybrid = chosen.stream().filter(s -> s.hybrid && s.rarity == SECRET).count();
        boolean ok = p.balanced ? chosen.size() == 5 && secretHybrid == 5
                : chosen.size() == 18 && secret == 10 && mythic == 5 && hybrid == 3;
        if (!ok) return p.balanced ? "Needs exactly 5 Secret hybrids."
                : "Needs exactly 10 Secret, 5 Mythic and 3 hybrid seeds.";
        if (p.credits < HARMONISE_COST) return "Harmonise costs " + HARMONISE_COST + " credits.";
        p.credits -= HARMONISE_COST;
        Seed s = new Seed();
        s.type = "Thelmathorn";
        s.rarity = DIVINE;
        double big = 0, small = 0, boost = 0;
        for (Seed c : chosen) {
            big += c.big;
            small += c.small;
            s.gen = Math.max(s.gen, c.gen + 1);
            if (c.hybrid) boost += Math.max(0, c.yieldMult - 1);
        }
        s.big = round(big * 2);
        s.small = round(small * 0.05);
        s.yieldMult = round(1 + boost);
        p.seeds.removeAll(chosen);
        p.seeds.add(s);
        p.balanced = true;
        return "The realms harmonise. A Thelmathorn seed appears.";
    }

    // ---- fertiliser and eggs ----
    public static String buyFert(Player p, boolean egg, long count) {
        long cost = price(p, FERT_COST);
        count = Math.min(count, Math.min(p.credits / cost, 10_000));
        if (count <= 0) return "Not enough credits.";
        p.credits -= count * cost;
        double[] w = FERT_WEIGHT.clone();
        w[4] *= petMultiplier(p, 5);
        long[] inventory = egg ? p.eggFert : p.fert;
        for (long i = 0; i < count; i++) inventory[weighted(w)]++;
        return "Bought " + count + " fertiliser(s).";
    }

    public static String craft(Player p, boolean egg, int tier) {
        long[] inventory = egg ? p.eggFert : p.fert;
        if (inventory[tier - 1] < CRAFT[tier]) return "Needs " + CRAFT[tier] + " " + FERT[tier - 1] + ".";
        inventory[tier - 1] -= CRAFT[tier];
        inventory[tier]++;
        return "Crafted 1 " + FERT[tier] + " fertiliser.";
    }

    static long fertilised(Player p, long time, int tier) {
        double power = petMultiplier(p, 1);
        double cut = switch (tier) {
            case 0 -> 10 * power;
            case 1 -> 25 * power;
            case 2 -> time * 0.10 * power;
            case 3 -> time * 0.25 * power;
            default -> time;
        };
        return Math.max(0, time - Math.max(1, Math.round(cut)));
    }

    /** The fertiliser item has already been used up by the caller. */
    public static boolean fertilise(Player p, Plant plant, int tier) {
        if (plant.ready()) return false;
        plant.remaining = fertilised(p, plant.remaining, tier);
        if (tier == 5) plant.seed.fertMult = round(plant.seed.fertMult * 2.5);
        return true;
    }

    public static boolean fertilise(Player p, Egg egg, int tier) {
        if (egg.remaining <= 0 || p.eggFert[tier] <= 0) return false;
        p.eggFert[tier]--;
        egg.remaining = fertilised(p, egg.remaining, tier);
        return true;
    }

    public static String buyEgg(Player p) {
        long cost = price(p, EGG_COST);
        if (p.credits < cost) return "Not enough credits.";
        p.credits -= cost;
        double[] w = EGG_WEIGHT.clone();
        w[5] *= petMultiplier(p, 5);
        int rarity = weighted(w);
        p.eggs[rarity]++;
        return "You got a " + RARITY[rarity] + " egg.";
    }

    public static String incubateAll(Player p) {
        int n = 0;
        for (int r = 0; r < 6; r++)
            for (; p.eggs[r] > 0 && p.incubating.size() < 200; p.eggs[r]--, n++) {
                Egg e = new Egg();
                e.rarity = r;
                e.remaining = HATCH[r];
                p.incubating.add(e);
            }
        return n == 0 ? "No eggs to incubate." : "Incubating " + n + " egg(s).";
    }

    static Pet pet(int rarity, String species, double big, double small, int gen) {
        Pet pet = new Pet();
        pet.rarity = rarity;
        pet.species = species;
        pet.big = round(big);
        pet.small = round(small);
        pet.gen = gen;
        pet.weight = round(Math.max(1, 100 + big - 0.5 * small + between(-5, 5)));
        return pet;
    }

    public static String hatchReady(Player p) {
        int n = 0;
        for (Iterator<Egg> it = p.incubating.iterator(); it.hasNext() && p.pets.size() < MAX_PETS;) {
            Egg e = it.next();
            if (e.remaining > 0) continue;
            String species = SPECIES[e.rarity][R.nextInt(SPECIES[e.rarity].length)];
            p.pets.add(pet(e.rarity, species, between(0, 100), between(0, 100), 1));
            it.remove();
            n++;
        }
        return n == 0 ? "No eggs are ready." : "Hatched " + n + " pet(s).";
    }

    public static String breedPets(Player p, Pet a, Pet b) {
        if (a == b || !a.species.equals(b.species)) return "Pick two pets of the same species.";
        double diff = Math.abs(a.small - b.small), sum = a.big + b.big;
        Pet c = pet(a.rarity, a.species, sum - sum / 10, diff + diff / 10, Math.max(a.gen, b.gen) + 1);
        p.pets.remove(a);
        p.pets.remove(b);
        p.pets.add(c);
        return "Bred a " + c.species + " weighing " + c.weight + ".";
    }

    public static String win(Player p) {
        if (p.credits < WIN_COST) return "Winning costs " + WIN_COST + " credits. BIG PLANT IS ALWAYS WATCHING.";
        p.credits -= WIN_COST;
        p.won = true;
        return "GAME COMPLETE";
    }

    /** Called once a second while the player is online. */
    public static void second(Player p) {
        for (Plant pl : p.plants) if (pl.remaining > 0) pl.remaining--;
        for (Egg e : p.incubating) if (e.remaining > 0) e.remaining--;
    }
}

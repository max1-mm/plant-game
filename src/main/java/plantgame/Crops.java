package plantgame;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public final class Crops {
    private Crops() {}
    private static final Map<String, PlantCropBlock> BLOCKS = new HashMap<>();

    public static String id(String type) { return type.toLowerCase(Locale.ROOT).replace(' ', '_'); }

    public static PlantCropBlock of(String type) { return BLOCKS.get(type); }

    public static void register() {
        for (String[] tier : Game.TYPES) for (String type : tier) {
            ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK,
                    Identifier.fromNamespaceAndPath("plantgame", id(type)));
            BLOCKS.put(type, Registry.register(BuiltInRegistries.BLOCK, key, new PlantCropBlock(
                    BlockBehaviour.Properties.of().noOcclusion().instabreak().noLootTable().setId(key))));
        }
    }
}

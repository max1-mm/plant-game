package plantgame;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.*;
import java.util.HashMap;
import java.util.Map;

public class PlantGameMod implements ModInitializer {
    private static final Logger LOG = LoggerFactory.getLogger("plantgame");
    private static final Gson GSON = new Gson();
    private static Map<String, Game.Player> players = new HashMap<>();
    private static boolean canSave = false;

    public static Game.Player data(ServerPlayer player) {
        return players.computeIfAbsent(player.getStringUUID(), id -> new Game.Player());
    }

    static java.util.Collection<Game.Player> everyone() { return players.values(); }

    static boolean ownedByAnyone(java.util.function.Predicate<Game.Player> test) {
        return players.values().stream().anyMatch(test);
    }

    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT).resolve("plantgame.json");
    }

    private static void load(MinecraftServer server) {
        players = new HashMap<>();
        canSave = true;
        Path path = file(server);
        if (!Files.exists(path)) return;
        try {
            Map<String, Game.Player> loaded = GSON.fromJson(Files.readString(path),
                    new TypeToken<HashMap<String, Game.Player>>() {}.getType());
            if (loaded != null) players = loaded;
        } catch (Exception e) {
            canSave = false; // never overwrite a save that could not be read
            LOG.error("Could not read {}. Progress will not be saved.", path, e);
        }
    }

    private static void save(MinecraftServer server) {
        if (!canSave) return;
        try {
            Path path = file(server), temp = path.resolveSibling("plantgame.json.tmp");
            Files.writeString(temp, GSON.toJson(players));
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.error("Could not save Plant Game data", e);
        }
    }

    @Override
    public void onInitialize() {
        ServerLifecycleEvents.SERVER_STARTED.register(PlantGameMod::load);
        ServerLifecycleEvents.SERVER_STOPPING.register(PlantGameMod::save);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % 20 != 0) return;
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Game.second(data(player));
                PlantWorld.update(player, data(player));
                if (player.containerMenu instanceof PlantMenu menu) menu.redraw();
            }
            if (server.getTickCount() % 1200 == 0) save(server);
        });
        Crops.register();
        PlantWorld.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) ->
                dispatcher.register(Commands.literal("plants").executes(context -> {
                    PlantMenu.open(context.getSource().getPlayerOrException());
                    return 1;
                })));
    }
}

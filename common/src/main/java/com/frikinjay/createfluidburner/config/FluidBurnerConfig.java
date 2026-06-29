package com.frikinjay.createfluidburner.config;

import com.frikinjay.createfluidburner.Constants;
import com.frikinjay.createfluidburner.platform.Services;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.minecraft.resources.Identifier;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.Map;

public class FluidBurnerConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File CONFIG_FILE = new File(Services.PLATFORM.getConfigDir().toFile(), "create_fluid_burner.json");
    private static Map<String, FluidFuelSettings> fluidFuels = new HashMap<>();

    public static void load() {
        if (CONFIG_FILE.exists()) {
            try (FileReader reader = new FileReader(CONFIG_FILE)) {
                Type type = new TypeToken<Map<String, FluidFuelSettings>>() {}.getType();
                fluidFuels = GSON.fromJson(reader, type);
                Constants.LOG.info("Loaded {} fluid fuel configurations.", fluidFuels.size());
            } catch (IOException e) {
                Constants.LOG.error("Failed to load create_fluid_burner.json", e);
            }
        } else {
            Constants.LOG.info("Generating default create_fluid_burner.json");
            fluidFuels.put("minecraft:lava", new FluidFuelSettings(5000, 0, 81000));
            save();
        }
    }

    public static void save() {
        try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
            GSON.toJson(fluidFuels, writer);
        } catch (IOException e) {
            Constants.LOG.error("Failed to save create_fluid_burner.json", e);
        }
    }

    public static FluidFuelSettings getSettings(Identifier fluidId) {
        if (fluidId == null) return null;
        return fluidFuels.get(fluidId.toString());
    }
}
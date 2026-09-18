package net.mineskycustom.custom.crops;

import net.mineskycustom.MineSkyCustom;
import net.mineskycustom.custom.CustomItem;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Tripwire;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.lang.reflect.Constructor;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class CustomCrop {

    private final String id;
    private final CustomItem item;
    private final CustomItem fullItem;

    private final double rareItemChance;
    private final CustomItem rareFullItem;

    private final Map<Integer, StageData> mainStages = new HashMap<>();
    private final Map<Integer, StageData> upStages = new HashMap<>();
    private int maxStage = 0;

    public record StageData(boolean disabled, boolean attached, boolean powered, boolean disarmed,
                            boolean north, boolean south, boolean east, boolean west) {
        public void applyTo(Tripwire wire) {
            wire.setAttached(attached);
            wire.setPowered(powered);
            wire.setDisarmed(disarmed);
            wire.setFace(BlockFace.NORTH, north);
            wire.setFace(BlockFace.SOUTH, south);
            wire.setFace(BlockFace.EAST, east);
            wire.setFace(BlockFace.WEST, west);
        }

        public boolean matches(Block block) {
            if (disabled) {
                return block.getType() == Material.AIR;
            }
            if (block.getType() != Material.TRIPWIRE) {
                return false;
            }
            if (!(block.getBlockData() instanceof Tripwire wire)) {
                return false;
            }
            return wire.isAttached() == attached &&
                    wire.isPowered() == powered &&
                    wire.isDisarmed() == disarmed &&
                    wire.hasFace(BlockFace.NORTH) == north &&
                    wire.hasFace(BlockFace.SOUTH) == south &&
                    wire.hasFace(BlockFace.EAST) == east &&
                    wire.hasFace(BlockFace.WEST) == west;
        }

        public static StageData fromConfig(ConfigurationSection sec) {
            boolean disabled = sec.getBoolean("disabled", false);
            boolean attached = sec.getBoolean("attached", false);
            boolean powered = sec.getBoolean("powered", false);
            boolean disarmed = sec.getBoolean("disarmed", false);
            boolean north = sec.getBoolean("north", false);
            boolean south = sec.getBoolean("south", false);
            boolean east = sec.getBoolean("east", false);
            boolean west = sec.getBoolean("west", false);
            return new StageData(disabled, attached, powered, disarmed, north, south, east, west);
        }
    }

    public CustomCrop(String id) {
        this(id, YamlConfiguration.loadConfiguration(new File(MineSkyCustom.customCropsFolder, id + ".yml")));
    }

    public CustomCrop(String id, YamlConfiguration config) {
        this.id = id;
        this.item = CustomItem.serialize(config.getConfigurationSection("item"));

        ConfigurationSection fullSection = config.getConfigurationSection("full-item");
        if (fullSection == null) {
            fullSection = config.getConfigurationSection("fullItem");
        }
        this.fullItem = CustomItem.serialize(fullSection);

        ConfigurationSection rareSection = config.getConfigurationSection("rare-full-item");
        if (rareSection == null) {
            rareSection = config.getConfigurationSection("rareFullItem");
        }
        this.rareItemChance = (rareSection != null) ? rareSection.getDouble("chance", 0.02) : 0.02;
        this.rareFullItem = CustomItem.serialize(rareSection);

        ConfigurationSection stagesSec = config.getConfigurationSection("stages");
        if (stagesSec != null) {
            for (String key : stagesSec.getKeys(false)) {
                try {
                    int stageIndex = Integer.parseInt(key);
                    ConfigurationSection stageContent = stagesSec.getConfigurationSection(key);
                    if (stageContent != null) {
                        mainStages.put(stageIndex, StageData.fromConfig(stageContent));
                        if (stageIndex > maxStage) {
                            maxStage = stageIndex;
                        }
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        ConfigurationSection upSec = config.getConfigurationSection("up.stages");
        if (upSec != null) {
            for (String key : upSec.getKeys(false)) {
                try {
                    int stageIndex = Integer.parseInt(key);
                    ConfigurationSection stageContent = upSec.getConfigurationSection(key);
                    if (stageContent != null) {
                        upStages.put(stageIndex, StageData.fromConfig(stageContent));
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
    }

    public String getId() {
        return id;
    }

    public CustomItem getItem() {
        return item;
    }

    public double getRareItemChance() {
        return rareItemChance;
    }

    public CustomItem getFullItem() {
        return fullItem;
    }

    public CustomItem getRareFullItem() {
        return rareFullItem;
    }

    public Map<Integer, StageData> getMain() {
        return Collections.unmodifiableMap(mainStages);
    }

    public Map<Integer, StageData> getUp() {
        return Collections.unmodifiableMap(upStages);
    }

    public boolean hasUp() {
        return !upStages.isEmpty();
    }

    public int getMaxStage() {
        return maxStage;
    }

    public int getStageFromBlock(Block block) {
        for (Map.Entry<Integer, StageData> entry : mainStages.entrySet()) {
            if (entry.getValue().matches(block)) {
                return entry.getKey();
            }
        }
        return -1;
    }
}
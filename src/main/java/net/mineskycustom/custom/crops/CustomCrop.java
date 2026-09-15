package net.mineskycustom.custom.crops;

import net.mineskycustom.MineSkyCustom;
import net.mineskycustom.custom.CustomItem;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Tripwire;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class CustomCrop {
    public static final record CropStageProperties(int stage, boolean disabled, boolean attached, boolean powered, boolean disarmed,
                                                   boolean east, boolean north, boolean south, boolean west) {
        public boolean[] getDANSEWP() {
            return new boolean[]{disarmed, attached, north, south, east, west, powered};
        }
    }

    private final String id;

    private final File file;
    private final YamlConfiguration config;

    private final CustomItem item;
    private final CustomItem fullItem;

    private final @NotNull  Set<CropStageProperties> main;
    private final @Nullable Set<CropStageProperties> up;

    public CustomCrop(String plantID) {
        File f = new File(MineSkyCustom.customPlantsFolder, plantID + ".yml");
        YamlConfiguration cs = YamlConfiguration.loadConfiguration(f);

        this.file = f;
        this.id = plantID;
        this.config = cs;

        this.item = CustomItem.serialize(cs.getConfigurationSection("item"));
        this.fullItem = CustomItem.serialize(cs.getConfigurationSection("full-item"));

        this.main = new HashSet<>();

        final ConfigurationSection main = cs.getConfigurationSection("stages");
        if(main == null) {
            this.up = null;
            return;
        }
        initializeStage(this.main, main);

        final ConfigurationSection up = cs.getConfigurationSection("up.stages");
        if(up != null) {
            this.up = new HashSet<>();
            initializeStage(this.up, up);
        } else {
            this.up = null;
        }
    }

    public void initializeStage(Set<CropStageProperties> list, final @NotNull ConfigurationSection stages) {
        for (String key : stages.getKeys(false)) {
            final ConfigurationSection stageSection = stages.getConfigurationSection(key);
            if (stageSection == null)
                continue;

            int id = Integer.parseInt(key);

            list.add(new CropStageProperties(
                    id,
                    stageSection.getBoolean("disabled"),
                    stageSection.getBoolean("attached"), stageSection.getBoolean("powered"), stageSection.getBoolean("disarmed"),
                    stageSection.getBoolean("east"), stageSection.getBoolean("north"), stageSection.getBoolean("south"),
                    stageSection.getBoolean("west")
            ));
        }
    }

    public @NotNull Set<CropStageProperties> getMain() {
        return main;
    }
    public @Nullable Set<CropStageProperties> getUp() {
        return up;
    }

    public String getId() {return id;}
    public File getFile() {return file;}
    public YamlConfiguration getConfig() {return config;}

    public CustomItem getItem() {
        return item;
    }
    public CustomItem getFullItem() {
        return fullItem;
    }

    public boolean isSame(Block t) {
        if(t.getType() != Material.TRIPWIRE)
            return false;

        Tripwire wire = (Tripwire) t.getBlockData();
        final boolean[] DANSEWP = new boolean[]{wire.isDisarmed(), wire.isAttached(), wire.hasFace(BlockFace.NORTH),
                wire.hasFace(BlockFace.SOUTH), wire.hasFace(BlockFace.EAST), wire.hasFace(BlockFace.WEST), wire.isPowered()};

        boolean found = false;
        for(CropStageProperties stage : this.main) {
            if(Arrays.equals(DANSEWP, stage.getDANSEWP())) {
                found = true;
                break;
            }
        }
        return found;
    }
}
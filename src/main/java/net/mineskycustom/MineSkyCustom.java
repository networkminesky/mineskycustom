package net.mineskycustom;

import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import net.mineskycustom.commands.AdminCommands;
import net.mineskycustom.custom.crops.CustomCrop;
import net.mineskycustom.database.CropDatabase;
import net.mineskycustom.events.DispenserEvents;
import net.mineskycustom.gui.CustomGUI;
import net.mineskycustom.custom.blocks.CustomBlock;
import net.mineskycustom.custom.plants.CustomPlant;
import net.mineskycustom.custom.machines.Machine;
import net.mineskycustom.events.InteractEvents;
import net.mineskycustom.events.InventoryEvents;
import net.mineskycustom.events.MMODCreativeTab;
import net.mineskycustom.handler.CropHandler;
import net.mineskycustom.hooks.WorldEditHook;
import net.mineskycustom.utils.Utils;
import org.bukkit.Bukkit;
import org.bukkit.Instrument;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.NoteBlock;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.logging.Logger;

public class MineSkyCustom extends JavaPlugin {

    public static FileConfiguration config;

    public static ProtocolManager protocolManager;

    public static File customBlocksFolder = null;
    public static File customPlantsFolder = null;
    public static File customCropsFolder = null;
    public static File vfxFolder = null;

    public static HashMap<Player, Integer> blockingTicks = new HashMap<>();

    public static YamlConfiguration predefs;
    public static YamlConfiguration vfxGroups;
    public static YamlConfiguration data;

    public static Logger l;
    public static MineSkyCustom instance;
    public static boolean MYTHICMOBS_HOOKED = false;

    public static final PotionEffect slowDiggingPotionEffect = new PotionEffect(PotionEffectType.MINING_FATIGUE, 99999, -1, false, false, false);

    public static ArrayList<CustomBlock> REGISTERED_BLOCKS = new ArrayList<>();
    public static ArrayList<CustomPlant> REGISTERED_PLANTS = new ArrayList<>();
    public static ArrayList<CustomCrop> REGISTERED_CROPS = new ArrayList<>();
    public static ArrayList<Machine> REGISTERED_MACHINES = new ArrayList<>();

    public static MineSkyCustom getInstance() {
        return instance;
    }

    public static double auraSkillsXP = 0.0;

    private static final PotionEffect jumpPadEffect = new PotionEffect(PotionEffectType.JUMP_BOOST, 8, 9);
    private static final PotionEffect upgradedJumpPadEffect = new PotionEffect(PotionEffectType.JUMP_BOOST, 8, 46);

    @Override
    public void onEnable() {
        this.saveDefaultConfig();;
        config = this.getConfig();

        auraSkillsXP = config.getDouble("auraskills-hook.farming-crop-xp", 9.0);

        instance = this;
        l = this.getLogger();

        l.info("\n   ____                 _                       \n" +
                "  / ___|  _   _   ___  | |_    ___    _ __ ___  \n" +
                " | |     | | | | / __| | __|  / _ \\  | '_ ` _ \\ \n" +
                " | |___  | |_| | \\__ \\ | |_  | (_) | | | | | | |\n" +
                "  \\____|  \\__,_| |___/  \\__|  \\___/  |_| |_| |_|\n" +
                "                                                ");
        l.info("Criado por Drawn e feito exclusivamente para o MineSky.");

        protocolManager = ProtocolLibrary.getProtocolManager();

        File file = new File(this.getDataFolder(), "predefs.yml");
        MineSkyCustom.predefs = YamlConfiguration.loadConfiguration(file);
        if (!file.exists()) {
            try {
                l.info("Arquivo predefs.yml criado");
                MineSkyCustom.predefs.save(file);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        File file2 = new File(this.getDataFolder(), "machinerydata.yml");
        MineSkyCustom.data = YamlConfiguration.loadConfiguration(file2);
        if (!file2.exists()) {
            try {
                l.info("Arquivo machinerydata.yml criado");
                MineSkyCustom.data.save(file2);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        if (Bukkit.getPluginManager().getPlugin("MythicMobs") != null) {
            MYTHICMOBS_HOOKED = true;
        }

        File file3 = new File(this.getDataFolder(), "vfxgroups.yml");
        MineSkyCustom.vfxGroups = YamlConfiguration.loadConfiguration(file3);
        if (!file3.exists()) {
            try {
                l.info("Arquivo vfxgroups.yml criado");
                MineSkyCustom.vfxGroups.save(file3);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }

        CropDatabase.getInstance().init();

        Bukkit.getGlobalRegionScheduler().runAtFixedRate(this, (task) -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isBlocking()) {
                    blockingTicks.put(p, blockingTicks.getOrDefault(p, 0) + 1);
                } else {
                    blockingTicks.remove(p);
                }
            }
        }, 20, 1);

        this.getServer().getMessenger().registerIncomingPluginChannel(this, "mineskymod:main", new MMODCreativeTab());

        customBlocksFolder = new File(getDataFolder(), "blocks");
        if (!customBlocksFolder.exists()) {
            customBlocksFolder.mkdir();
            l.info("Pasta blocks criada!");
        }

        customPlantsFolder = new File(getDataFolder(), "plants");
        if (!customPlantsFolder.exists()) {
            customPlantsFolder.mkdir();
            l.info("Pasta plants criada!");
        }

        customCropsFolder = new File(getDataFolder(), "crops");
        if (!customCropsFolder.exists()) {
            customCropsFolder.mkdir();
            l.info("Pasta crops criada!");
        }

        if (customBlocksFolder.exists()) {
            for (File f : customBlocksFolder.listFiles()) {
                final YamlConfiguration config = YamlConfiguration.loadConfiguration(f);
                String ID = f.getName();
                String formatted = ID.split("\\.")[0].trim();

                final int note = config.getInt("block.note", -1);
                final String instrument = config.getString("block.instrument", "");

                if (note == -1 || instrument.isBlank()) {
                    l.severe("[BLOCKS] Não foi possível registrar: " + ID + ", note ou instrument inválido.");
                    continue;
                }

                CustomBlock cb = new CustomBlock(formatted, config, note, instrument);
                l.info("[BLOCKS] Registrando bloco: " + ID + ", Hardness: " + cb.getProperties().getHardness());
                MineSkyCustom.REGISTERED_BLOCKS.add(cb);

                if (cb.getOrientedValues() != null) {
                    for (CustomBlock.OrientedValue value : cb.getOrientedValues().values()) {
                        l.info("| Registrando oriented blocck: " + value.note());
                        CustomBlock oriented = new CustomBlock(formatted, config, value.note(), value.instrument());
                        MineSkyCustom.REGISTERED_BLOCKS.add(oriented);
                    }
                }
            }
        }

        if (customPlantsFolder.exists()) {
            for (File f : customPlantsFolder.listFiles()) {
                String ID = f.getName();
                String formatted = ID.split("\\.")[0].trim();
                CustomPlant cb = new CustomPlant(formatted);
                l.info("[PLANTS] Registrando planta: " + ID + ", Sound: " + cb.getPlantProperties().getSound());
                MineSkyCustom.REGISTERED_PLANTS.add(cb);
            }
        }

        if (customCropsFolder.exists()) {
            for (File f : customCropsFolder.listFiles()) {
                String ID = f.getName();
                String formatted = ID.split("\\.")[0].trim();
                CustomCrop cb = new CustomCrop(formatted);
                l.info("[CROPS] Registrando crop: " + ID + ", estágios principais: " + cb.getMain().size());
                MineSkyCustom.REGISTERED_CROPS.add(cb);
            }
        }

        CropHandler.loadAllFromDatabase();
        CropHandler.initLoadedChunks();

        InteractEvents.registerDigEvent();

        Bukkit.getGlobalRegionScheduler().runAtFixedRate(this, (task) -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.isDead()) continue;

                Bukkit.getRegionScheduler().run(this, p.getLocation(), (regionTask) -> {
                    if (!p.isOnline()) return;

                    boolean resetBreakSpeed = false;
                    if (p.getAttribute(Attribute.BLOCK_BREAK_SPEED).getBaseValue() == 1) {
                        Block target = Utils.rayTraceLoadedSolid(p, 5);
                        resetBreakSpeed = target != null && target.getType() == Material.NOTE_BLOCK;
                    }

                    boolean applyJumpPad = false;
                    int jumpPadNote = -1;
                    Block below = p.getLocation().getBlock().getRelative(BlockFace.DOWN);
                    if (below.getType() == Material.NOTE_BLOCK && below.getBlockData() instanceof NoteBlock nb) {
                        if (nb.getInstrument() == Instrument.BANJO) {
                            int note = nb.getNote().getId();
                            if (note == 8 || note == 9) {
                                applyJumpPad = true;
                                jumpPadNote = note;
                            }
                        }
                    }

                    if (!resetBreakSpeed && !applyJumpPad) return;

                    final boolean shouldResetBreakSpeed = resetBreakSpeed;
                    final boolean shouldApplyJumpPad = applyJumpPad;
                    final int note = jumpPadNote;
                    p.getScheduler().run(this, (entityTask) -> {
                        if (!p.isOnline()) return;
                        if (shouldResetBreakSpeed) {
                            p.getAttribute(Attribute.BLOCK_BREAK_SPEED).setBaseValue(0);
                        }
                        if (shouldApplyJumpPad) {
                            if (note == 8) p.addPotionEffect(jumpPadEffect);
                            if (note == 9) p.addPotionEffect(upgradedJumpPadEffect);
                        }
                    }, null);
                });
            }
        }, 10, 2);

        l.info("Registrando comandos...");
        this.getCommand("cb").setExecutor(new AdminCommands());
        this.getCommand("mscustom").setExecutor(new AdminCommands());

        l.info("Registrando eventos...");
        getServer().getPluginManager().registerEvents(new InteractEvents(), this);
        getServer().getPluginManager().registerEvents(new CustomGUI(), this);
        getServer().getPluginManager().registerEvents(new InventoryEvents(), this);
        getServer().getPluginManager().registerEvents(new DispenserEvents(), this);

        l.info("Registrando packets");
        this.getServer().getMessenger().registerOutgoingPluginChannel(this, "minesky:main");

        if (getServer().getPluginManager().isPluginEnabled("WorldEdit")) {
            WorldEditHook.register();
        }
    }

    @Override
    public void onDisable() {
        this.getServer().getMessenger().unregisterOutgoingPluginChannel(this);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.getAttribute(Attribute.BLOCK_BREAK_SPEED).setBaseValue(1);
        }

        if (protocolManager != null) {
            protocolManager.removePacketListeners(this);
        }

        CropDatabase.getInstance().close();
    }
}
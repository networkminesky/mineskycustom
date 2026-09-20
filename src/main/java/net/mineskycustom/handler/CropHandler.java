package net.mineskycustom.handler;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.mineskycustom.MineSkyCustom;
import net.mineskycustom.custom.CustomItem;
import net.mineskycustom.custom.crops.CustomCrop;
import net.mineskycustom.database.CropDatabase;
import net.mineskycustom.database.CropDatabase.CropData;
import net.mineskycustom.database.CropDatabase.CropPos;
import net.mineskycustom.hooks.AuraHook;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Farmland;
import org.bukkit.block.data.type.Tripwire;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class CropHandler {

    public record ChunkCoord(String world, int x, int z) {}

    private static final Map<ChunkCoord, Map<CropPos, CropData>> CHUNK_CACHE = new ConcurrentHashMap<>();
    private static final Map<ChunkCoord, ScheduledTask> ACTIVE_TASKS = new ConcurrentHashMap<>();

    public static void loadAllFromDatabase() {
        CHUNK_CACHE.clear();
        List<CropData> all = CropDatabase.getInstance().loadAllCrops();
        for (CropData data : all) {
            ChunkCoord coord = new ChunkCoord(data.world(), data.chunkX(), data.chunkZ());
            CHUNK_CACHE.computeIfAbsent(coord, k -> new ConcurrentHashMap<>())
                    .put(new CropPos(data.world(), data.x(), data.y(), data.z()), data);
        }
    }

    public static void initLoadedChunks() {
        for (ChunkCoord coord : CHUNK_CACHE.keySet()) {
            World world = Bukkit.getWorld(coord.world());
            if (world == null) continue;

            Bukkit.getRegionScheduler().run(MineSkyCustom.getInstance(), world, coord.x(), coord.z(), task -> {
                if (world.isChunkLoaded(coord.x(), coord.z())) {
                    ensureChunkTask(world, coord.x(), coord.z());
                }
            });
        }
    }

    public static void onChunkLoad(World world, int chunkX, int chunkZ) {
        ChunkCoord key = new ChunkCoord(world.getName(), chunkX, chunkZ);
        if (CHUNK_CACHE.containsKey(key)) {
            ensureChunkTask(world, chunkX, chunkZ);
        }
    }

    public static void onChunkUnload(World world, int chunkX, int chunkZ) {
        ChunkCoord key = new ChunkCoord(world.getName(), chunkX, chunkZ);
        ScheduledTask task = ACTIVE_TASKS.remove(key);
        if (task != null) {
            task.cancel();
        }
    }

    public static CustomCrop getCropById(String id) {
        for (CustomCrop crop : MineSkyCustom.REGISTERED_CROPS) {
            if (crop.getId().equalsIgnoreCase(id)) {
                return crop;
            }
        }
        return null;
    }

    public static CustomCrop getCropBySeed(ItemStack item) {
        if (item == null || item.getType().isAir()) {
            return null;
        }

        int cmd = 0;
        if (item.hasItemMeta()) {
            ItemMeta meta = item.getItemMeta();
            if (meta.hasCustomModelData()) {
                cmd = meta.getCustomModelData();
            }
        }

        for (CustomCrop crop : MineSkyCustom.REGISTERED_CROPS) {
            CustomItem seed = crop.getItem();
            if (seed == null) continue;

            if (!seed.isMineSkyItem()) {
                if (seed.model() == cmd && item.getType() == seed.spigotMaterial()) {
                    return crop;
                }
            } else {
                net.mineskyitems.entities.item.Item custom = net.mineskyitems.entities.item.ItemHandler.getItemById(seed.mineskyItemId());
                if (custom != null && custom.buildStack().isSimilar(item)) {
                    return crop;
                }
            }
        }
        return null;
    }

    public static CustomCrop getCropFromTripwire(Block block) {
        for (CustomCrop crop : MineSkyCustom.REGISTERED_CROPS) {
            if (crop.getStageFromBlock(block) != -1) {
                return crop;
            }
            if (crop.hasUp()) {
                for (CustomCrop.StageData upStage : crop.getUp().values()) {
                    if (upStage.matches(block)) {
                        return crop;
                    }
                }
            }
        }
        return null;
    }

    public static CropData getCropData(Block block) {
        ChunkCoord key = new ChunkCoord(block.getWorld().getName(), block.getX() >> 4, block.getZ() >> 4);
        Map<CropPos, CropData> map = CHUNK_CACHE.get(key);
        if (map == null) {
            return null;
        }
        return map.get(new CropPos(block.getWorld().getName(), block.getX(), block.getY(), block.getZ()));
    }

    public static boolean canGrowUp(Block baseBlock, CustomCrop crop, int currentStage, int nextStage) {
        if (!crop.hasUp()) {
            return true;
        }
        CustomCrop.StageData nextUp = crop.getUp().get(nextStage);
        if (nextUp == null || nextUp.disabled()) {
            return true;
        }
        Block upBlock = baseBlock.getRelative(BlockFace.UP);
        CustomCrop.StageData curUp = crop.getUp().get(currentStage);
        if (curUp == null || curUp.disabled()) {
            return upBlock.getType().isAir();
        }
        return upBlock.getType() == Material.TRIPWIRE || upBlock.getType().isAir();
    }

    public static boolean plantCrop(Player player, Block farmland, Block placeHere, CustomCrop crop, ItemStack seedItem, EquipmentSlot slot) {
        if (farmland.getType() != Material.FARMLAND) {
            return false;
        }
        if (!placeHere.getType().isAir()) {
            return false;
        }

        if (crop.hasUp()) {
            CustomCrop.StageData stage0Up = crop.getUp().get(0);
            if (stage0Up != null && !stage0Up.disabled()) {
                Block upBlock = placeHere.getRelative(BlockFace.UP);
                if (!upBlock.getType().isAir()) {
                    return false;
                }
            }
        }

        Tripwire wire = (Tripwire) Material.TRIPWIRE.createBlockData();
        CustomCrop.StageData stage0 = crop.getMain().get(0);
        if (stage0 != null) {
            stage0.applyTo(wire);
        }
        placeHere.setBlockData(wire, false);

        if (crop.hasUp()) {
            CustomCrop.StageData stage0Up = crop.getUp().get(0);
            if (stage0Up != null && !stage0Up.disabled()) {
                Block upBlock = placeHere.getRelative(BlockFace.UP);
                Tripwire upWire = (Tripwire) Material.TRIPWIRE.createBlockData();
                stage0Up.applyTo(upWire);
                upBlock.setBlockData(upWire, false);
            }
        }

        CropData data = new CropData(placeHere.getWorld().getName(), placeHere.getX(), placeHere.getY(), placeHere.getZ(), crop.getId(), 0);
        ChunkCoord key = new ChunkCoord(data.world(), data.chunkX(), data.chunkZ());

        CHUNK_CACHE.computeIfAbsent(key, k -> new ConcurrentHashMap<>()).put(new CropPos(data.world(), data.x(), data.y(), data.z()), data);
        CropDatabase.getInstance().saveCropAsync(data);
        ensureChunkTask(placeHere.getWorld(), data.chunkX(), data.chunkZ());

        placeHere.getWorld().playSound(placeHere.getLocation(), Sound.ITEM_CROP_PLANT, 1.0f, 1.0f);
        BlockHandler.armSwingAnimation(player);

        if (player != null && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)) {
            seedItem.setAmount(seedItem.getAmount() - 1);
            player.getInventory().setItem(slot, seedItem);
        }

        return true;
    }

    public static boolean handleBoneMeal(Player player, Block block, ItemStack item, EquipmentSlot slot) {
        if (item == null || item.getType() != Material.BONE_MEAL) {
            return false;
        }

        CropData data = getCropData(block);
        Block mainBlock = block;
        if (data == null) {
            Block below = block.getRelative(BlockFace.DOWN);
            data = getCropData(below);
            if (data != null) {
                mainBlock = below;
            }
        }

        if (data == null) {
            return false;
        }

        CustomCrop crop = getCropById(data.cropId());
        if (crop == null || data.stage() >= crop.getMaxStage()) {
            return false;
        }

        int advance = ThreadLocalRandom.current().nextInt(1, 3);
        int nextStage = Math.min(data.stage() + advance, crop.getMaxStage());

        if (!canGrowUp(mainBlock, crop, data.stage(), nextStage)) {
            return false;
        }

        applyStage(mainBlock, crop, nextStage);
        CropData updated = data.withStage(nextStage);

        ChunkCoord key = new ChunkCoord(updated.world(), updated.chunkX(), updated.chunkZ());
        CHUNK_CACHE.computeIfAbsent(key, k -> new ConcurrentHashMap<>()).put(new CropPos(updated.world(), updated.x(), updated.y(), updated.z()), updated);
        CropDatabase.getInstance().saveCropAsync(updated);

        mainBlock.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, mainBlock.getLocation().add(0.5, 0.5, 0.5), 15, 0.3, 0.3, 0.3);
        mainBlock.getWorld().playSound(mainBlock.getLocation(), Sound.ITEM_BONE_MEAL_USE, 1.0f, 1.0f);
        BlockHandler.armSwingAnimation(player);

        if (player != null && (player.getGameMode() == GameMode.SURVIVAL || player.getGameMode() == GameMode.ADVENTURE)) {
            item.setAmount(item.getAmount() - 1);
            player.getInventory().setItem(slot, item);
        }

        return true;
    }

    public static void applyStage(Block block, CustomCrop crop, int stage) {
        CustomCrop.StageData mainStage = crop.getMain().get(stage);
        if (mainStage != null && !mainStage.disabled()) {
            Tripwire wire = (Tripwire) Material.TRIPWIRE.createBlockData();
            mainStage.applyTo(wire);
            block.setBlockData(wire, false);
        }

        if (crop.hasUp()) {
            Block upBlock = block.getRelative(BlockFace.UP);
            CustomCrop.StageData upStage = crop.getUp().get(stage);
            if (upStage != null) {
                if (upStage.disabled()) {
                    if (upBlock.getType() == Material.TRIPWIRE) {
                        upBlock.setType(Material.AIR, false);
                    }
                } else {
                    if (upBlock.getType().isAir() || upBlock.getType() == Material.TRIPWIRE) {
                        Tripwire upWire = (Tripwire) Material.TRIPWIRE.createBlockData();
                        upStage.applyTo(upWire);
                        upBlock.setBlockData(upWire, false);
                    }
                }
            }
        }
    }

    public static boolean breakCrop(Player player, Block block, boolean drop) {
        CropData data = getCropData(block);
        Block baseBlock = block;

        if (data == null) {
            Block below = block.getRelative(BlockFace.DOWN);
            data = getCropData(below);
            if (data != null) {
                baseBlock = below;
            }
        }

        if (data != null) {
            CustomCrop crop = getCropById(data.cropId());
            removeCropInternal(data.world(), data.x(), data.y(), data.z());

            Location dropLoc = baseBlock.getLocation().add(0.5, 0.3, 0.5);

            if (drop && crop != null && (player == null || player.getGameMode() != GameMode.CREATIVE)) {
                int fortuneLevel = 0;
                if (player != null) {
                    ItemStack hand = player.getInventory().getItemInMainHand();
                    fortuneLevel = hand.getEnchantmentLevel(Enchantment.FORTUNE);
                }

                if (data.stage() >= crop.getMaxStage()) {
                    if (crop.getFullItem() != null) {
                        int fruitAmount = 1;
                        if (fortuneLevel > 0) {
                            int bonus = ThreadLocalRandom.current().nextInt(fortuneLevel + 2) - 1;
                            if (bonus > 0) {
                                fruitAmount += bonus;
                            }
                        }
                        ItemStack dropFruit = crop.getFullItem().toSpigotItem(fruitAmount);
                        baseBlock.getWorld().spawn(dropLoc, Item.class, is -> is.setItemStack(dropFruit));

                        if(crop.getRareFullItem() != null
                        && ThreadLocalRandom.current().nextDouble() <= crop.getRareItemChance()) {
                            ItemStack dropRareFruit = crop.getRareFullItem().toSpigotItem(1);
                            baseBlock.getWorld().spawn(dropLoc, Item.class, is -> is.setItemStack(dropRareFruit));
                        }
                    }
                    if (crop.getItem() != null) {
                        int seedBonus = (fortuneLevel > 0) ? ThreadLocalRandom.current().nextInt(fortuneLevel + 1) : 0;
                        int seedAmount = 1 + seedBonus;
                        ItemStack dropSeed = crop.getItem().toSpigotItem(seedAmount);
                        baseBlock.getWorld().spawn(dropLoc, Item.class, is -> is.setItemStack(dropSeed));
                    }

                    AuraHook.giveCropXP(player, crop, block);
                } else if (crop.getItem() != null) {
                    ItemStack dropSeed = crop.getItem().toSpigotItem(1);
                    baseBlock.getWorld().spawn(dropLoc, Item.class, is -> is.setItemStack(dropSeed));
                }
            }

            baseBlock.setType(Material.AIR, false);
            if (crop != null && crop.hasUp()) {
                Block upBlock = baseBlock.getRelative(BlockFace.UP);
                if (upBlock.getType() == Material.TRIPWIRE) {
                    upBlock.setType(Material.AIR, false);
                }
            }

            baseBlock.getWorld().playSound(dropLoc, Sound.BLOCK_CROP_BREAK, 1.0f, 1.0f);
            return true;
        }

        CustomCrop unloggedCrop = getCropFromTripwire(block);
        if (unloggedCrop != null) {
            Location dropLoc = block.getLocation().add(0.5, 0.3, 0.5);
            int stage = unloggedCrop.getStageFromBlock(block);

            if (drop && (player == null || player.getGameMode() != GameMode.CREATIVE)) {
                int fortuneLevel = 0;
                if (player != null) {
                    ItemStack hand = player.getInventory().getItemInMainHand();
                    fortuneLevel = hand.getEnchantmentLevel(Enchantment.FORTUNE);
                }

                if (stage >= unloggedCrop.getMaxStage()) {
                    if (unloggedCrop.getFullItem() != null) {
                        int fruitAmount = 1;
                        if (fortuneLevel > 0) {
                            int bonus = ThreadLocalRandom.current().nextInt(fortuneLevel + 2) - 1;
                            if (bonus > 0) {
                                fruitAmount += bonus;
                            }
                        }
                        ItemStack dropFruit = unloggedCrop.getFullItem().toSpigotItem(fruitAmount);
                        block.getWorld().spawn(dropLoc, Item.class, is -> is.setItemStack(dropFruit));

                        if(unloggedCrop.getRareFullItem() != null
                                && ThreadLocalRandom.current().nextDouble() <= unloggedCrop.getRareItemChance()) {
                            ItemStack dropRareFruit = unloggedCrop.getRareFullItem().toSpigotItem(1);
                            baseBlock.getWorld().spawn(dropLoc, Item.class, is -> is.setItemStack(dropRareFruit));
                        }
                    }
                    if (unloggedCrop.getItem() != null) {
                        int seedBonus = (fortuneLevel > 0) ? ThreadLocalRandom.current().nextInt(fortuneLevel + 1) : 0;
                        int seedAmount = 1 + seedBonus;
                        ItemStack dropSeed = unloggedCrop.getItem().toSpigotItem(seedAmount);
                        block.getWorld().spawn(dropLoc, Item.class, is -> is.setItemStack(dropSeed));
                    }
                } else if (unloggedCrop.getItem() != null) {
                    ItemStack dropSeed = unloggedCrop.getItem().toSpigotItem(1);
                    block.getWorld().spawn(dropLoc, Item.class, is -> is.setItemStack(dropSeed));
                }
            }

            block.setType(Material.AIR, false);
            if (unloggedCrop.hasUp()) {
                Block up = block.getRelative(BlockFace.UP);
                if (up.getType() == Material.TRIPWIRE) {
                    up.setType(Material.AIR, false);
                }
                Block down = block.getRelative(BlockFace.DOWN);
                if (down.getType() == Material.TRIPWIRE) {
                    down.setType(Material.AIR, false);
                }
            }
            block.getWorld().playSound(dropLoc, Sound.BLOCK_CROP_BREAK, 1.0f, 1.0f);
            return true;
        }

        return false;
    }

    public static void removeCropInternal(String world, int x, int y, int z) {
        ChunkCoord key = new ChunkCoord(world, x >> 4, z >> 4);
        Map<CropPos, CropData> map = CHUNK_CACHE.get(key);
        if (map != null) {
            map.remove(new CropPos(world, x, y, z));
            if (map.isEmpty()) {
                CHUNK_CACHE.remove(key);
                ScheduledTask task = ACTIVE_TASKS.remove(key);
                if (task != null) {
                    task.cancel();
                }
            }
        }
        CropDatabase.getInstance().deleteCropAsync(world, x, y, z);
    }

    public static void ensureChunkTask(World world, int chunkX, int chunkZ) {
        ChunkCoord key = new ChunkCoord(world.getName(), chunkX, chunkZ);
        if (ACTIVE_TASKS.containsKey(key)) {
            return;
        }

        ScheduledTask task = Bukkit.getRegionScheduler().runAtFixedRate(MineSkyCustom.getInstance(), world, chunkX, chunkZ, t -> {
            tickChunk(world, chunkX, chunkZ, t);
        }, 100L, 100L);

        ACTIVE_TASKS.put(key, task);
    }

    private static void tickChunk(World world, int chunkX, int chunkZ, ScheduledTask currentTask) {
        ChunkCoord key = new ChunkCoord(world.getName(), chunkX, chunkZ);
        Map<CropPos, CropData> crops = CHUNK_CACHE.get(key);

        if (crops == null || crops.isEmpty()) {
            currentTask.cancel();
            ACTIVE_TASKS.remove(key);
            return;
        }

        if (!world.isChunkLoaded(chunkX, chunkZ)) {
            return;
        }

        for (CropData data : new ArrayList<>(crops.values())) {
            Block block = world.getBlockAt(data.x(), data.y(), data.z());

            if (block.getType() != Material.TRIPWIRE) {
                removeCropInternal(data.world(), data.x(), data.y(), data.z());
                continue;
            }

            Block below = block.getRelative(BlockFace.DOWN);
            if (below.getType() != Material.FARMLAND) {
                breakCrop(null, block, true);
                continue;
            }

            CustomCrop crop = getCropById(data.cropId());
            if (crop == null) {
                removeCropInternal(data.world(), data.x(), data.y(), data.z());
                continue;
            }

            if (data.stage() >= crop.getMaxStage()) {
                continue;
            }

            if (block.getLightLevel() < 8) {
                continue;
            }

            int nextStage = data.stage() + 1;
            if (!canGrowUp(block, crop, data.stage(), nextStage)) {
                continue;
            }

            int moisture = 0;
            if (below.getBlockData() instanceof Farmland farmland) {
                moisture = farmland.getMoisture();
            }

            double growthChance;
            if (moisture >= 7) {
                growthChance = 0.024;
            } else if (moisture > 0) {
                growthChance = 0.018;
            } else {
                growthChance = 0.012;
            }

            if (ThreadLocalRandom.current().nextDouble() >= growthChance) {
                continue;
            }

            applyStage(block, crop, nextStage);

            CropData updated = data.withStage(nextStage);
            crops.put(new CropPos(data.world(), data.x(), data.y(), data.z()), updated);
            CropDatabase.getInstance().saveCropAsync(updated);
        }
    }
}
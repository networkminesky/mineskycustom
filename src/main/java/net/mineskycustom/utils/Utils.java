package net.mineskycustom.utils;

import net.md_5.bungee.api.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;
import org.jetbrains.annotations.Nullable;
import org.yaml.snakeyaml.external.biz.base64Coder.Base64Coder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.List;

public class Utils {

    public static String c(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    public static List<BlockFace> blockfaces = Arrays.asList(BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST, BlockFace.UP, BlockFace.DOWN);

    public static String energyBarFormatter(double i, double max) {

        float f = ((float)i / (float)max) * (float)1;
        int stage = (int) (f * 10.0f);

        if(stage == 0) {
            return "௵";
        }
        if(stage == 1) {
            return "༗";
        }
        if(stage == 2) {
            return "௷";
        }
        if(stage == 3) {
            return "௸";
        }
        if(stage == 4) {
            return "௺";
        }
        if(stage == 5) {
            return "౿";
        }
        if(stage == 6) {
            return "൏";
        }
        if(stage == 7) {
            return "൹";
        }
        if(stage == 8) {
            return "༁";
        }
        if(stage == 9) {
            return "༂";
        }
        if(stage == 10) {
            return "༃";
        }

        return "௵";

    }

    public static String itemStackToBase64(ItemStack itemStack) {
        try {
            final ByteArrayOutputStream arrayOutputStream = new ByteArrayOutputStream();
            final BukkitObjectOutputStream objectOutputStream = new BukkitObjectOutputStream(arrayOutputStream);
            objectOutputStream.writeObject(itemStack);
            return Base64Coder.encodeLines(arrayOutputStream.toByteArray());
        } catch (final Exception exception) {
            throw new RuntimeException("Error turning ItemStack into base64", exception);
        }
    }

    public static String formatBase64(String s) {
        s = s.replace("\n", "").replace("\r", "");
        s = s.replaceAll("[^\\x00-\\x7F]", "");

        s = s.trim();
        s = s.strip();

        return s;
    }

    public static ItemStack itemStackFromBase64(String base64) {
        try {
            final ByteArrayInputStream arrayInputStream = new ByteArrayInputStream(Base64Coder.decodeLines(base64));
            final BukkitObjectInputStream objectInputStream = new BukkitObjectInputStream(arrayInputStream);
            return (ItemStack) objectInputStream.readObject();
        } catch (final Exception exception) {
            throw new RuntimeException("Error turning base64 into ItemStack", exception);
        }
    }

    public static double getPercent(double i, double max) {
        float f = ((float)i / (float)max) * (float)1;
        int stage = (int) (f * 10.0f);

        return stage * 10;
    }

    public static boolean isInteractable(@Nullable final Material material) {
        if (material == null || !material.isBlock()) return false;

        @SuppressWarnings("deprecation")
        final boolean baseInteractable = material.isInteractable();
        if (!baseInteractable) return false;

        final String name = material.name();

        if (name.endsWith("_STAIRS")) return false;

        if (name.endsWith("_FENCE") && !name.endsWith("_GATE")) return false;

        switch (material) {
            case PISTON:
            case STICKY_PISTON:
            case PISTON_HEAD:
            case MOVING_PISTON:
            case REDSTONE_ORE:
            case TRIPWIRE:
            case NOTE_BLOCK:
            case DEEPSLATE_REDSTONE_ORE:
            case REDSTONE_WIRE:
            case PUMPKIN:
            case CARVED_PUMPKIN:
                return false;
            default:
                return true;
        }
    }

    /**
     * Folia-safe substitute for {@link Player#getTargetBlock(java.util.Set, int)} that never
     * accesses unloaded chunks, avoiding sync chunk loads off the region thread.
     */
    public static @Nullable Block rayTraceLoadedSolid(Player player, int maxDistance) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        World world = player.getWorld();
        int steps = maxDistance * 10;

        for (int i = 1; i <= steps; i++) {
            Location check = eye.clone().add(direction.clone().multiply(i * 0.1));
            int chunkX = check.getBlockX() >> 4;
            int chunkZ = check.getBlockZ() >> 4;
            if (!world.isChunkLoaded(chunkX, chunkZ)) {
                return null;
            }
            Block block = check.getBlock();
            if (!block.isPassable()) {
                return block;
            }
        }
        return null;
    }
}

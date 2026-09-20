package net.mineskycustom.events;

import dev.aurelium.auraskills.api.AuraSkillsApi;
import dev.aurelium.auraskills.api.AuraSkillsBukkit;
import io.papermc.paper.event.block.BlockPreDispenseEvent;
import net.mineskycustom.MineSkyCustom;
import net.mineskycustom.custom.CustomObject;
import net.mineskycustom.custom.blocks.CustomBlock;
import net.mineskycustom.custom.crops.CustomCrop;
import net.mineskycustom.custom.plants.CustomPlant;
import net.mineskycustom.handler.BlockHandler;
import net.mineskycustom.handler.CropHandler;
import net.mineskycustom.handler.InstrumentConverter;
import net.william278.huskclaims.api.BukkitHuskClaimsAPI;
import net.william278.huskclaims.claim.Claim;
import net.william278.huskclaims.position.Position;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Note;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.NoteBlock;
import org.bukkit.block.data.type.Tripwire;
import org.bukkit.entity.FallingBlock;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class DispenserEvents implements Listener {

    private static final Set<Location> processing = ConcurrentHashMap.newKeySet();

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPreDispense(BlockPreDispenseEvent e) {
        final Block b = e.getBlock();
        final ItemStack stack = e.getItemStack();

        if (b.getType() != Material.DISPENSER) return;

        if(hasVanilla(stack))
            return;

        if (!processing.add(b.getLocation())) {
            e.setCancelled(true);
            return;
        }

        try {
            org.bukkit.block.data.type.Dispenser dispenser = (org.bukkit.block.data.type.Dispenser) b.getBlockData();
            Block relative = b.getRelative(dispenser.getFacing());

            if (stack.getType().name().endsWith("_BUCKET") && stack.getType() != Material.BUCKET) {
                if (relative.getType() == Material.TRIPWIRE) {
                    Position originalPos = BukkitHuskClaimsAPI.getInstance().getPosition(b.getLocation());
                    Position relativePos = BukkitHuskClaimsAPI.getInstance().getPosition(relative.getLocation());
                    Claim originalClaim = BukkitHuskClaimsAPI.getInstance().getClaimAt(originalPos).orElse(null);
                    Claim relativeClaim = BukkitHuskClaimsAPI.getInstance().getClaimAt(relativePos).orElse(null);

                    if (originalClaim != relativeClaim) {
                        e.setCancelled(true);
                        return;
                    }

                    if (!CropHandler.breakCrop(null, relative, true)) {
                        CustomPlant plant = BlockHandler.getCustomPlant(relative);
                        if (plant != null) {
                            BlockHandler.breakCustomPlant(null, relative, plant);
                        } else {
                            relative.setType(Material.AIR, false);
                        }
                    }
                }
                return;
            }

            CustomObject object = BlockHandler.getCustomObjectFromItemStack(stack);
            if (!stack.getType().isBlock()) {
                if (object == null) return;
                else if (object.isCustomBlock() && (object.getObject() instanceof CustomBlock cb && cb.getOrientedValues() != null)) {
                    return;
                }
            }

            if (!relative.getType().isAir()) {
                e.setCancelled(true);
                return;
            }

            Position originalPos = BukkitHuskClaimsAPI.getInstance().getPosition(b.getLocation());
            Position relativePos = BukkitHuskClaimsAPI.getInstance().getPosition(relative.getLocation());
            Claim originalClaim = BukkitHuskClaimsAPI.getInstance().getClaimAt(originalPos).orElse(null);
            Claim relativeClaim = BukkitHuskClaimsAPI.getInstance().getClaimAt(relativePos).orElse(null);

            if (originalClaim != relativeClaim) {
                e.setCancelled(true);
                return;
            }

            e.setCancelled(true);

            BlockState liveState = b.getState(false);
            if (liveState instanceof org.bukkit.block.Dispenser disp) {
                ItemStack inSlot = disp.getInventory().getItem(e.getSlot());
                if (inSlot == null || inSlot.getType() == Material.AIR) {
                    return;
                }

                ItemStack copy = inSlot.clone();
                copy.setAmount(copy.getAmount() - 1);

                if (copy.getAmount() > 0) {
                    disp.getInventory().setItem(e.getSlot(), copy);
                } else {
                    disp.getInventory().setItem(e.getSlot(), null);
                }

                disp.update(true, false);
            } else {
                return;
            }

            if (object != null && object.isCustomCrop()) {
                CustomCrop crop = (CustomCrop) object.getObject();
                Block below = relative.getRelative(BlockFace.DOWN);
                if (below.getType() == Material.FARMLAND && relative.getType().isAir()) {
                    CropHandler.plantCrop(null, below, relative, crop, stack, null);
                }
                return;
            }

            Material base = (object == null) ? stack.getType() :
                    (object.isCustomBlock() ? Material.NOTE_BLOCK : Material.TRIPWIRE);

            if (object != null) {
                relative.setType(base, false);
                AuraSkillsBukkit.get().getRegions().addPlacedBlock(relative);

                BlockData baseData = base.createBlockData();

                if (object.isCustomBlock()) {
                    CustomBlock cb = (CustomBlock) object.getObject();
                    NoteBlock nb = (NoteBlock) baseData;
                    nb.setInstrument(InstrumentConverter.fromMinecraft(cb.getInstrument()));
                    nb.setNote(new Note(cb.getNote()));
                    relative.setBlockData(nb, false);
                    relative.getWorld().playSound(relative.getLocation(), cb.getProperties().getSound() + ".place", 1, 0.8F);
                } else if (object.isCustomPlant()) {
                    CustomPlant cb = (CustomPlant) object.getObject();
                    Tripwire tr = (Tripwire) baseData;
                    BlockHandler.modifyTripwire(tr, cb);
                    relative.setBlockData(tr, false);
                    relative.getWorld().playSound(relative.getLocation(), cb.getPlantProperties().getSound() + ".place", 1, cb.getPlantProperties().getSoundPitch());
                }
            } else {
                if (base.hasGravity()) {
                    Block below = relative.getRelative(BlockFace.DOWN);
                    if (!below.getType().isSolid()) {
                        FallingBlock fb = relative.getWorld().spawnFallingBlock(
                                relative.getLocation().add(0.5, 0, 0.5),
                                base.createBlockData()
                        );
                        fb.setDropItem(true);
                    } else {
                        relative.setType(base, false);
                    }
                } else {
                    relative.setType(base, true);
                }
                AuraSkillsBukkit.get().getRegions().addPlacedBlock(relative);

                relative.getWorld().playSound(b.getLocation(), relative.getBlockSoundGroup().getPlaceSound(), 1, 0.8f);
            }

        } finally {
            processing.remove(b.getLocation());
        }
    }

    public static boolean hasVanilla(final ItemStack stack) {
        final Material type = stack.getType();
        final String name = type.name();
        return type == Material.TNT || name.contains("MINECART") || name.contains("SHULKER") || name.contains("ARMOR")
                || type == Material.ENDER_PEARL || type == Material.WIND_CHARGE || name.contains("SPAWN_EGG") || name.contains("BUCKET")
                || name.contains("FLINT") || name.contains("BOTTLE");
    }
}
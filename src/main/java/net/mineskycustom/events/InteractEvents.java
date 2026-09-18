package net.mineskycustom.events;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.BlockPosition;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.destroystokyo.paper.event.player.PlayerElytraBoostEvent;
import io.papermc.paper.event.block.BlockBreakBlockEvent;
import io.papermc.paper.event.player.PlayerPickBlockEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.mineskycustom.MineSkyCustom;
import net.mineskycustom.custom.CustomObject;
import net.mineskycustom.custom.blocks.CustomBlock;
import net.mineskycustom.custom.crops.CustomCrop;
import net.mineskycustom.custom.plants.CustomPlant;
import net.mineskycustom.custom.plants.CustomPlantProperties;
import net.mineskycustom.database.CropDatabase;
import net.mineskycustom.handler.ActionHandler;
import net.mineskycustom.handler.BlockHandler;
import net.mineskycustom.handler.CropHandler;
import net.mineskycustom.utils.Utils;
import net.mineskyitems.entities.item.ItemHandler;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.*;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.util.Vector;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class InteractEvents implements Listener {

    private static ArrayList<UUID> duplicateFixer = new ArrayList<>();
    public static final SoundGroup WOOD = Material.OAK_LOG.createBlockData().getSoundGroup();

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent e) {
        CropHandler.onChunkLoad(e.getWorld(), e.getChunk().getX(), e.getChunk().getZ());
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent e) {
        CropHandler.onChunkUnload(e.getWorld(), e.getChunk().getX(), e.getChunk().getZ());
    }

    @EventHandler
    public void onNotePlay(NotePlayEvent e) {
        e.setCancelled(true);
    }

    @EventHandler
    public void onLeave(PlayerQuitEvent e) {
        BlockHandler.hasblocksregistered.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    private void onBlockPhysics(BlockPhysicsEvent event) {
        Block b = event.getBlock(),
                topBlock = b.getRelative(BlockFace.UP),
                bottomBlock = b.getRelative(BlockFace.DOWN);

        if (BlockHandler.canBlockBeCustom(b) || b.getType() == Material.TRIPWIRE_HOOK) {
            event.setCancelled(true);
        }

        if (topBlock.getType() == Material.NOTE_BLOCK) {
            updateAndCheck(b.getLocation());
            if (Tag.DOORS.isTagged(b.getType()) && b.getBlockData() instanceof Door data) {
                if (!data.getHalf().equals(Bisected.Half.TOP)) return;
                Door d = (Door) bottomBlock.getBlockData();
                d.setOpen(data.isOpen());
                bottomBlock.setBlockData(d);
                bottomBlock.getState().update(true, false);
            }
            event.setCancelled(true);
            if (!Tag.SIGNS.isTagged(b.getType()) && !b.getType().equals(Material.LECTERN) && !b.getType().toString().contains("BEE")) {
                b.getState().update(true, false);
            }
        }
    }

    @EventHandler
    public void onPower(BlockRedstoneEvent e) {
        if (BlockHandler.canBlockBeCustom(e.getBlock())) {
            e.setNewCurrent(e.getOldCurrent());
        }
    }

    public void updateAndCheck(Location loc) {
        Block b = loc.getBlock().getRelative(BlockFace.UP);
        if (b.getType() == Material.NOTE_BLOCK) {
            b.getState().update(true, true);
        }
        Block nextBlock = b.getRelative(BlockFace.UP);
        if (nextBlock.getType() == Material.NOTE_BLOCK) {
            updateAndCheck(b.getLocation());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBlockDropItem(BlockDropItemEvent e) {
        if (e.getBlockState().getType() == Material.TRIPWIRE) {
            e.getItems().removeIf(item -> item.getItemStack().getType() == Material.STRING);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onItemSpawn(ItemSpawnEvent e) {
        final Item item = e.getEntity();
        if (item.getItemStack().getType() == Material.STRING && item.getThrower() == null) {
            Material mat = item.getLocation().getBlock().getType();
            if (mat == Material.WATER || mat == Material.TRIPWIRE || mat == Material.AIR || mat == Material.POWDER_SNOW) {
                e.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent e) {
        Block b = e.getBlock();
        if (b.getType() == Material.TRIPWIRE) {
            if (!CropHandler.breakCrop(null, b, true)) {
                CustomPlant plant = BlockHandler.getCustomPlant(b);
                if (plant != null) {
                    BlockHandler.breakCustomPlant(null, b, plant);
                } else {
                    b.setType(Material.AIR, false);
                }
            }
        }

        Block clicked = e.getBlockClicked();
        if (clicked.getType() == Material.TRIPWIRE) {
            if (!CropHandler.breakCrop(null, clicked, true)) {
                CustomPlant plant = BlockHandler.getCustomPlant(clicked);
                if (plant != null) {
                    BlockHandler.breakCustomPlant(null, clicked, plant);
                } else {
                    clicked.setType(Material.AIR, false);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void blockFrom(BlockFromToEvent e) {
        final Block to = e.getToBlock();
        if (to.getType() == Material.TRIPWIRE) {
            if (!CropHandler.breakCrop(null, to, true)) {
                CustomPlant plant = BlockHandler.getCustomPlant(to);
                if (plant != null) {
                    BlockHandler.breakCustomPlant(null, to, plant);
                } else {
                    to.setType(Material.AIR, false);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTrample(PlayerInteractEvent e) {
        if (e.getAction() == Action.PHYSICAL && e.getClickedBlock() != null) {
            Block b = e.getClickedBlock();
            if (b.getType() == Material.FARMLAND) {
                Block above = b.getRelative(BlockFace.UP);
                if (above.getType() == Material.TRIPWIRE) {
                    CropHandler.breakCrop(e.getPlayer(), above, true);
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityTrample(EntityInteractEvent e) {
        Block b = e.getBlock();
        if (b.getType() == Material.FARMLAND) {
            Block above = b.getRelative(BlockFace.UP);
            if (above.getType() == Material.TRIPWIRE) {
                CropHandler.breakCrop(null, above, true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreakBlock(BlockBreakBlockEvent e) {
        e.getDrops().removeIf(item -> item.getType() == Material.STRING);

        final Block b = e.getBlock();
        if (b.getType() == Material.TRIPWIRE) {
            e.getDrops().clear();
            if (!CropHandler.breakCrop(null, b, true)) {
                CustomPlant plant = BlockHandler.getCustomPlant(b);
                if (plant != null) {
                    BlockHandler.breakCustomPlant(null, b, plant);
                } else {
                    b.setType(Material.AIR, false);
                }
            }
        }
    }

    public static void generateFruit(Block b) {
        if (ThreadLocalRandom.current().nextInt(100) != 0)
            return;

        String fruitId = switch (b.getType()) {
            case BIRCH_LEAVES -> "laranja";
            case JUNGLE_LEAVES -> "banana";
            case ACACIA_LEAVES -> "limao";
            case MANGROVE_LEAVES -> "coco";
            default -> "";
        };

        if(fruitId.isEmpty())
            return;

        net.mineskyitems.entities.item.Item item = ItemHandler.getItemById(fruitId);
        if(item != null) {
            b.getWorld().playSound(b.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.5f, 0.8f);
            b.getWorld().spawn(b.getLocation().clone().add(0.5, 0.5, 0.5), Item.class, stack -> {
                stack.setItemStack(item.buildStack());
                stack.setPickupDelay(15);
            });
        }
    }

    @EventHandler
    public void onBlockLoot(BlockDispenseLootEvent event) {
        if (event.getBlock().getType().name().endsWith("_LEAVES")) {
            event.getDispensedLoot().removeIf(item -> item.getType() == Material.APPLE);
        }
    }

    @EventHandler
    public void onDecay(LeavesDecayEvent e) {
        if(e.isCancelled())
            return;

        final Block b = e.getBlock();
        generateFruit(b);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBreak(BlockBreakEvent e) {
        final Block b = e.getBlock();
        final Player p = e.getPlayer();

        if (e.isCancelled()) return;

        if(b.getType().name().contains("LEAVES")) {
            generateFruit(b);
        }

        boolean canDrop = e.isDropItems() && (p == null || p.getGameMode() != GameMode.CREATIVE);

        Block above = b.getRelative(BlockFace.UP);
        if (above.getType() == Material.TRIPWIRE && b.getType() == Material.FARMLAND) {
            CropHandler.breakCrop(p, above, canDrop);
        }

        if (b.getType() == Material.NOTE_BLOCK && p.getGameMode() == GameMode.CREATIVE) {
            final CustomBlock customBlock = BlockHandler.getCustomBlock((NoteBlock) b.getBlockData());
            if (customBlock != null) {
                BlockHandler.breakOrientedValues(customBlock, b, b.getLocation());
                return;
            }
        }

        if (b.getType() == Material.NOTE_BLOCK && e.isDropItems() && p.getGameMode() != GameMode.CREATIVE) {
            e.setCancelled(true);
            return;
        }

        if (b.getType() == Material.BARRIER && p.getGameMode() == GameMode.CREATIVE) {
            BlockHandler.BlockEntry custom = BlockHandler.findCustomBlockFromFake(b.getLocation(), b);
            if (custom != null) {
                BlockHandler.breakCustomBlock(p, e.getPlayer().getInventory().getItemInMainHand(), custom.block(), custom.customBlock(), true, false);
            }
            return;
        }

        if (b.getType() == Material.TRIPWIRE) {
            e.setDropItems(false);

            if (CropHandler.breakCrop(p, b, canDrop)) {
                return;
            }

            for (CustomPlant rb : MineSkyCustom.REGISTERED_PLANTS) {
                if (rb.isSame(b)) {
                    BlockHandler.breakCustomPlant(e.getPlayer(), b, rb);
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onBlockPlace(BlockPlaceEvent e) {
        if (e.isCancelled()) return;

        Block b = e.getBlock();

        if (e.getBlockReplacedState().getType() == Material.TRIPWIRE) {
            if (!CropHandler.breakCrop(null, b, true)) {
                CustomPlant plant = BlockHandler.getCustomPlant(b);
                if (plant != null) {
                    BlockHandler.breakCustomPlant(null, b, plant);
                }
            }
        }

        if (b.getType() == Material.LIGHTNING_ROD) {
            LightningRod r = (LightningRod) b.getBlockData();

            for (BlockFace f : Utils.blockfaces) {
                Block bc = b.getRelative(f);
                if (bc.getType() == Material.LIGHTNING_ROD && r.getFacing().getOppositeFace() != f) {
                    LightningRod rod = (LightningRod) bc.getBlockData();
                    Block be = bc.getRelative(rod.getFacing());
                    if (be.getLocation().equals(b.getLocation())) {
                        rod.setPowered(true);
                        bc.setBlockData(rod);
                    }
                }
            }
        }

        if (b.getType() == Material.TRIPWIRE) {
            Tripwire wire = (Tripwire) b.getBlockData();
            wire.getAllowedFaces().forEach(a -> wire.setFace(a, false));
            wire.setDisarmed(false);
            wire.setPowered(false);
            b.setBlockData(wire, false);
        }

        if (b.getType() == Material.TRIPWIRE_HOOK) {
            TripwireHook wire = (TripwireHook) b.getBlockData();
            wire.setAttached(false);
            b.setBlockData(wire);
        }
    }

    @EventHandler
    public void damage(EntityDamageEvent e) {
        if (e.getEntityType() != EntityType.PLAYER) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.FALL) return;

        Block b = e.getEntity().getLocation().getBlock().getRelative(BlockFace.DOWN);

        if (b.getType() == Material.NOTE_BLOCK && b.getBlockData() instanceof NoteBlock nb) {
            if (nb.getInstrument() == Instrument.BANJO) {
                int note = nb.getNote().getId();
                final float calculated = (e.getEntity().getFallDistance());
                if (note == 8 || note == 9) {
                    e.setCancelled(true);
                    e.getEntity().setFallDistance(calculated);
                    b.getWorld().playSound(b.getLocation(), "block.slime_block.fall", 1, 0f);
                    e.getEntity().setVelocity(new Vector(0, (calculated / 10f), 0));
                }
            }
        }
    }

    @EventHandler
    public void onPick(PlayerPickBlockEvent e) {
        final Player p = e.getPlayer();
        final Block b = e.getBlock();

        ItemStack spigotItem = null;

        if (b.getType() == Material.NOTE_BLOCK) {
            final CustomBlock customBlock = BlockHandler.getCustomBlock((NoteBlock) b.getBlockData());
            if (customBlock != null) {
                spigotItem = customBlock.getItem().toSpigotItem();
            }
        } else if (b.getType() == Material.TRIPWIRE) {
            CropDatabase.CropData cropData = CropHandler.getCropData(b);
            if (cropData == null) {
                cropData = CropHandler.getCropData(b.getRelative(BlockFace.DOWN));
            }

            if (cropData != null) {
                CustomCrop crop = CropHandler.getCropById(cropData.cropId());
                if (crop != null && crop.getItem() != null) {
                    spigotItem = crop.getItem().toSpigotItem();
                }
            } else {
                CustomCrop unloggedCrop = CropHandler.getCropFromTripwire(b);
                if (unloggedCrop != null && unloggedCrop.getItem() != null) {
                    spigotItem = unloggedCrop.getItem().toSpigotItem();
                }
            }

            if (spigotItem == null) {
                for (CustomPlant cp : MineSkyCustom.REGISTERED_PLANTS) {
                    if (cp.isSame(b)) {
                        spigotItem = cp.getItem().toSpigotItem();
                    }
                }
            }
        }

        if (spigotItem != null) {
            e.setCancelled(true);
            final PlayerInventory inventory = p.getInventory();

            if (inventory.containsAtLeast(spigotItem, 1)) {
                for (int i = 0; i < 9; i++) {
                    final ItemStack itemStack = inventory.getItem(i);
                    if (itemStack != null && itemStack.isSimilar(spigotItem)) {
                        p.getInventory().setHeldItemSlot(i);
                        return;
                    }
                }
            }

            if (p.getGameMode() != GameMode.CREATIVE) return;

            p.getInventory().setHeldItemSlot(e.getTargetSlot());
            p.getInventory().setItem(e.getTargetSlot(), spigotItem);
        }
    }

    @EventHandler
    public void onBreak(BlockExplodeEvent e) {
        if (e.getBlock().getType().equals(Material.NOTE_BLOCK)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onBreak(EntityExplodeEvent e) {
        if (!e.getExplosionResult().name().contains("DESTROY")) return;
        if (e.isCancelled()) return;

        e.blockList().removeIf((b) -> {
            boolean is = b.getType() == Material.NOTE_BLOCK || b.getType() == Material.TRIPWIRE;
            if (b.getType() == Material.NOTE_BLOCK) {
                CustomBlock custom = BlockHandler.getCustomBlock(b);
                if (custom == null) return false;

                if (custom.getProperties().getHardness() > 120) {
                    return true;
                }

                b.setType(Material.AIR, true);
                BlockHandler.breakCustomBlock(null, null, b, custom, true, true);
            }
            if (b.getType() == Material.TRIPWIRE) {
                if (CropHandler.breakCrop(null, b, true)) {
                    return true;
                }

                CustomPlant custom = BlockHandler.getCustomPlant(b);
                if (custom == null) return false;

                b.setType(Material.AIR, true);
                BlockHandler.breakCustomPlant(null, b, custom);
            }
            return is;
        });
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPiston(BlockPistonExtendEvent e) {
        if (e.isCancelled()) return;

        for (Block block : e.getBlocks()) {
            if (block.getType() == Material.TRIPWIRE) {
                if (CropHandler.breakCrop(null, block, true)) {
                    continue;
                }
                CustomPlant plant = BlockHandler.getCustomPlant(block);
                if (plant != null) {
                    BlockHandler.breakCustomPlant(null, block, plant);
                }
            }

            if (block.getType() == Material.NOTE_BLOCK) {
                CustomBlock custom = BlockHandler.getCustomBlock(block);
                if (custom != null && custom.getOrientedValues() != null) {
                    e.setCancelled(true);
                    return;
                }
            }
        }
    }

    @EventHandler
    public void onElytraBoost(PlayerElytraBoostEvent event) {
        Player player = event.getPlayer();

        if (player.getCooldown(Material.FIREWORK_ROCKET) > 0) {
            event.setCancelled(true);
            return;
        }

        if (player.isGliding()) {
            player.setVelocity(new Vector(0, 0, 0));
            player.setCooldown(Material.FIREWORK_ROCKET, 90);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent e) {
        final @Nullable ItemStack item = e.getItem();
        final Action action = e.getAction();
        final Player p = e.getPlayer();

        if (!e.hasBlock()) return;

        final Block clickedBlock = e.getClickedBlock();
        if (clickedBlock == null) return;

        final EquipmentSlot hand = e.getHand();
        final boolean canBeCustom = BlockHandler.canBlockBeCustom(clickedBlock);

        if (canBeCustom) {
            if (hand == EquipmentSlot.OFF_HAND || action == Action.PHYSICAL) {
                e.setCancelled(true);
                return;
            }
        }

        if (hand != EquipmentSlot.HAND) return;

        if (action == Action.RIGHT_CLICK_BLOCK) {
            if(e.isCancelled())
                return;

            if (clickedBlock.getType() == Material.TRIPWIRE && item != null && item.getType().name().endsWith("BUCKET") && item.getType() != Material.BUCKET) {
                if (!CropHandler.breakCrop(null, clickedBlock, true)) {
                    CustomPlant plant = BlockHandler.getCustomPlant(clickedBlock);
                    if (plant != null) {
                        BlockHandler.breakCustomPlant(null, clickedBlock, plant);
                    } else {
                        clickedBlock.setType(Material.AIR, false);
                    }
                }
            }

            if (clickedBlock.getType() == Material.TRIPWIRE && item != null && item.getType() == Material.BONE_MEAL) {
                if (!e.isCancelled()) {
                    if (CropHandler.handleBoneMeal(p, clickedBlock, item, hand)) {
                        e.setCancelled(true);
                        return;
                    }
                }
            }

            if (clickedBlock.getType() == Material.NOTE_BLOCK) {
                final CustomBlock customBlock = BlockHandler.getCustomBlock((NoteBlock) clickedBlock.getBlockData());

                if (customBlock != null && !customBlock.getProperties().getAction().isEmpty()) {
                    if (item == null || (!p.isSneaking())) {
                        if (duplicateFixer(p)) return;
                        e.setCancelled(true);
                        ActionHandler.executeAction(p, customBlock.getProperties().getAction(), clickedBlock, customBlock);
                        return;
                    }
                }
            }

            if (clickedBlock.getType() == Material.BARRIER) {
                if (p.isSneaking()) return;

                BlockHandler.BlockEntry entry = BlockHandler.findCustomBlockFromFake(clickedBlock.getLocation(), clickedBlock);
                if (entry != null && !entry.customBlock().getProperties().getAction().isEmpty()) {
                    e.setCancelled(true);
                    BlockHandler.armSwingAnimation(p);
                    ActionHandler.executeAction(p, entry.customBlock().getProperties().getAction(), clickedBlock, entry.customBlock());
                    return;
                }
            }

            if (item != null) {
                if (BlockHandler.getCustomObjectFromItemStack(item) != null && duplicateFixer(p)) {
                    e.setCancelled(true);
                    return;
                }

                final Block placeBl = clickedBlock.getRelative(e.getBlockFace());

                if (clickedBlock.getType() == Material.NOTE_BLOCK) {
                    if (!item.getType().isBlock()) {
                        e.setCancelled(true);
                    }

                    if (item.getType().isBlock()) {
                        boolean hasNearbyEntities = !p.getWorld().getNearbyEntities(
                                placeBl.getLocation().add(0.5, 0.5, 0.5), 0.5, 0.5, 0.5
                        ).isEmpty();

                        if (!p.isSneaking() && !hasNearbyEntities && placeBl.getType().isAir()) {
                            p.setSneaking(true);
                            p.getScheduler().runDelayed(MineSkyCustom.getInstance(), (task) -> p.setSneaking(false), null, 2);

                            clickedBlock.getWorld().playSound(
                                    clickedBlock.getLocation(),
                                    item.getType().createBlockData().getSoundGroup().getPlaceSound(),
                                    1.0F,
                                    0.8F
                            );
                        }
                    } else {
                        e.setCancelled(true);
                    }
                }

                if (clickedBlock.getType() != Material.NOTE_BLOCK && clickedBlock.getType().getHardness() != 0.0F) {
                    p.getAttribute(Attribute.BLOCK_BREAK_SPEED).setBaseValue(1.0);
                }

                if (Utils.isInteractable(clickedBlock.getType()) && !p.isSneaking()) return;

                final CustomObject object = BlockHandler.getCustomObjectFromItemStack(item);
                if (object == null) return;

                if (object.isCustomCrop()) {
                    if (clickedBlock.getType() != Material.FARMLAND || e.getBlockFace() != BlockFace.UP) {
                        e.setCancelled(true);
                        return;
                    }

                    e.setCancelled(true);
                    CropHandler.plantCrop(p, clickedBlock, placeBl, (CustomCrop) object.getObject(), item, hand);
                    return;
                }

                final Material pm = placeBl.getType();
                final boolean canPlace = pm.isAir() || (!pm.isSolid() && !pm.isBlock() && !pm.isOccluding() && !Utils.isInteractable(pm));
                if (!canPlace) return;

                if (object.isCustomBlock()) {
                    boolean hasLivingEntity = false;
                    for (Entity en : placeBl.getWorld().getNearbyEntities(placeBl.getLocation().add(0.5, 0.0, 0.5), 0.5, 1.0, 0.5)) {
                        if (en instanceof LivingEntity) {
                            hasLivingEntity = true;
                            break;
                        }
                    }

                    if (hasLivingEntity) return;

                    if (clickedBlock.getType() != Material.NOTE_BLOCK) {
                        BlockHandler.armSwingAnimation(p);
                    }

                    e.setCancelled(true);
                    BlockHandler.placeCustomBlock(p, (CustomBlock) object.getObject(), clickedBlock, placeBl, item, hand);
                    return;
                } else if (object.isCustomPlant()) {
                    final Block below = placeBl.getRelative(BlockFace.DOWN);
                    final CustomPlant cp = (CustomPlant) object.getObject();
                    final CustomPlantProperties cpp = cp.getPlantProperties();

                    Tag<Material> tag = Tag.DIRT;
                    if (!cpp.getTag().isEmpty()) {
                        tag = Bukkit.getTag("blocks", NamespacedKey.minecraft(cpp.getTag().toLowerCase()), Material.class);
                    }

                    if (tag == null) return;

                    if (!p.isSneaking() && !p.hasPermission("mineskycustom.bypass.light-requirement")) {
                        if (cpp.hasMinLight() || cpp.hasMaxLight()) {
                            final int lightLevel = getNMSLightLevel(placeBl);
                            if (cpp.hasMinLight() && cpp.getMinLight() < lightLevel) return;
                            if (cpp.hasMaxLight() && cpp.getMaxLight() > lightLevel) return;
                        }
                    }

                    if (cpp.canPlaceOnAnyBlock()) {
                        if (!below.getType().isSolid()) return;
                    } else if (!tag.isTagged(below.getType())) {
                        return;
                    }

                    e.setCancelled(true);
                    BlockHandler.placeCustomPlant(p, (CustomPlant) object.getObject(), clickedBlock, placeBl, item, hand);
                    return;
                }
            } else if (canBeCustom) {
                e.setCancelled(true);
            }
        }
    }

    public static boolean duplicateFixer(Player player) {
        boolean contains = duplicateFixer.contains(player.getUniqueId());

        if (!contains) {
            duplicateFixer.add(player.getUniqueId());
            player.getScheduler().runDelayed(MineSkyCustom.getInstance(), (task) -> {
                duplicateFixer.remove(player.getUniqueId());
            }, null, 1);
        }
        return contains;
    }

    public static int getNMSLightLevel(Block b) {
        ServerLevel w = ((CraftWorld) b.getWorld()).getHandle();
        BlockPos pos = new BlockPos(b.getX(), b.getY(), b.getZ());
        return w.getRawBrightness(pos, 0);
    }

    public static void registerDigEvent() {
        MineSkyCustom.protocolManager.addPacketListener(
                new PacketAdapter(MineSkyCustom.getInstance(), ListenerPriority.NORMAL,
                        PacketType.Play.Client.BLOCK_DIG) {
                    @Override
                    public void onPacketReceiving(PacketEvent e) {
                        BlockPosition l = e.getPacket().getBlockPositionModifier().read(0);
                        final Player p = e.getPlayer();
                        final UUID uuid = p.getUniqueId();

                        final Location bdL = new Location(p.getWorld(), l.getX(), l.getY(), l.getZ());
                        Bukkit.getRegionScheduler().run(MineSkyCustom.getInstance(), bdL, (task) -> {
                            Block bd = bdL.getBlock();
                            if (bd.isEmpty() || !p.isOnline() || p.getGameMode() != GameMode.SURVIVAL) return;
                            EnumWrappers.PlayerDigType type = e.getPacket().getPlayerDigTypes().read(0);

                            switch (type) {
                                case STOP_DESTROY_BLOCK:
                                case ABORT_DESTROY_BLOCK: {
                                    BlockHandler.breakingWood.remove(uuid);
                                    BlockHandler.cancelBreaking(p, bd);
                                    break;
                                }
                                case START_DESTROY_BLOCK: {
                                    if (bd.getType() != Material.NOTE_BLOCK) {
                                        p.getScheduler().run(MineSkyCustom.getInstance(), (playerTask) -> {
                                            p.getAttribute(Attribute.BLOCK_BREAK_SPEED).setBaseValue(1);
                                        }, null);

                                        if (bd.getBlockSoundGroup().equals(WOOD)) {
                                            BlockHandler.playerBreakingWood(p, bd);
                                            return;
                                        }

                                        return;
                                    }

                                    NoteBlock noteBlock = (NoteBlock) bd.getBlockData();
                                    CustomBlock customBlock = BlockHandler.getCustomBlock(noteBlock);

                                    if (customBlock != null) {
                                        p.getAttribute(Attribute.BLOCK_BREAK_SPEED).setBaseValue(0);
                                        BlockHandler.playerTryingToBreak(p, e.getPlayer().getInventory().getItemInMainHand(), bd, customBlock);
                                        return;
                                    }

                                    break;
                                }
                                default:
                                    break;
                            }
                        });
                    }
                });
    }
}
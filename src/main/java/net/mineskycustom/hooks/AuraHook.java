package net.mineskycustom.hooks;

import dev.aurelium.auraskills.api.AuraSkillsApi;
import dev.aurelium.auraskills.api.AuraSkillsBukkit;
import dev.aurelium.auraskills.api.skill.Skills;
import dev.aurelium.auraskills.api.user.SkillsUser;
import net.mineskycustom.MineSkyCustom;
import net.mineskycustom.custom.blocks.CustomBlock;
import net.mineskycustom.custom.crops.CustomCrop;
import net.mineskyitems.entities.item.Item;
import net.mineskyitems.entities.item.ItemHandler;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

public class AuraHook {

    public static void giveCropXP(Player p, CustomCrop crop, Block origin) {
        if(p == null)
            return;
        if(AuraSkillsBukkit.get().getRegions().isPlacedBlock(origin))
            return;

        AuraSkillsApi auraSkills = AuraSkillsApi.get();
        SkillsUser user = auraSkills.getUser(p.getUniqueId());

        user.addSkillXp(Skills.FARMING, MineSkyCustom.auraSkillsXP);
    }

    public static void giveOreXP(Player p, CustomBlock block, Block origin) {
        if(p == null)
            return;
        if(!block.getProperties().isOre())
            return;

        if(AuraSkillsBukkit.get().getRegions().isPlacedBlock(origin))
            return;

        AuraSkillsApi auraSkills = AuraSkillsApi.get();
        SkillsUser user = auraSkills.getUser(p.getUniqueId());

        net.mineskyitems.entities.item.Item item = ItemHandler.getItemById(block.getItem().mineskyItemId());
        if(item != null) {
            final double xp = item.getRequiredLevel() * 3.8;
            user.addSkillXp(Skills.MINING, xp);
        }
    }

}

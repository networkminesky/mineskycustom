package net.mineskycustom.hooks;

import dev.aurelium.auraskills.api.AuraSkillsApi;
import dev.aurelium.auraskills.api.skill.Skills;
import dev.aurelium.auraskills.api.user.SkillsUser;
import net.mineskycustom.MineSkyCustom;
import net.mineskycustom.custom.crops.CustomCrop;
import org.bukkit.entity.Player;

public class AuraHook {

    public static void giveCropXP(Player p, CustomCrop crop) {
        if(p == null)
            return;

        AuraSkillsApi auraSkills = AuraSkillsApi.get();
        SkillsUser user = auraSkills.getUser(p.getUniqueId());

        user.addSkillXp(Skills.FARMING, MineSkyCustom.auraSkillsXP);
    }
}

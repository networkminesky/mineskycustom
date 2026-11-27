package net.mineskycustom.custom.machines;

import net.minesky.gameplay.api.MineSkyAPI;
import net.minesky.gameplay.api.advancements.AdvancementsAPI;
import net.mineskycustom.MineSkyCustom;
import net.mineskycustom.utils.Utils;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

public class TinkeringTable {

    public static void openMineSkyItemsGUI(final Player player, Block origin) {
        if(!Bukkit.getPluginManager().isPluginEnabled("MineSkyItems")) {
            player.sendMessage(Utils.c("&cA bancada está temporáriamente indisponível, tente novamente daqui a pouco..."));
            return;
        }

        try {
            net.mineskyitems.gui.tinkering.TinkeringGUI.openGUI(player, origin);

            AdvancementsAPI api = MineSkyAPI.getAdvancements();
            if(api != null) {
                api.grantAsync(player, "minesky:invencao/aprendiz");
            }
        } catch(Exception ex) {
            MineSkyCustom.l.severe("Método TinkeringGUI retornou erro: "+ex.getMessage());
        }
    }

}
package my.reqqpe.rseller.commands;

import my.reqqpe.rseller.Main;
import my.reqqpe.rseller.managers.MenuManager;
import my.reqqpe.rseller.menu.AbstractMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;


public class SellCommand implements CommandExecutor {

    private final Main plugin;

    public SellCommand(Main plugin) {
        this.plugin = plugin;
    }


    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) return true;

        AbstractMenu menu = MenuManager.getMenu("mainGUI");
        if (menu != null) {
            menu.openMenu(player);
        } else {
            player.sendMessage("§cМеню не найдено: mainGUI");
            plugin.getLogger().warning("Menu not found: mainGUI");
        }
        return true;
    }
}

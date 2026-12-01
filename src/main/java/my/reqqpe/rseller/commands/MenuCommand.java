package my.reqqpe.rseller.commands;

import my.reqqpe.rseller.Main;
import my.reqqpe.rseller.managers.MenuManager;
import my.reqqpe.rseller.menu.AbstractMenu;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class MenuCommand implements CommandExecutor, TabCompleter {

    private final Main plugin;
    private final String menuId;

    public MenuCommand(Main plugin, String menuId) {
        this.plugin = plugin;
        this.menuId = menuId;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cЭта команда доступна только игрокам.");
            return true;
        }

        AbstractMenu menu = MenuManager.getMenu(menuId);
        if (menu != null) {
            menu.openMenu(player);
        } else {
            player.sendMessage("§cМеню не найдено: " + menuId);
            plugin.getLogger().warning("Menu not found: " + menuId);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return new ArrayList<>();
    }
}
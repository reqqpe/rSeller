package my.reqqpe.rseller.configs.impl;

import lombok.Getter;
import my.reqqpe.rseller.Main;
import my.reqqpe.rseller.configs.CustomConfig;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Getter
public class MainConfig extends CustomConfig {

    private EconomySection economy;
    private AutoSellSection autosell;
    private NumbersFormatSection numbersFormat;
    private SoundsSection sounds;
    private boolean metrics;
    private boolean updateCheck;
    private Set<String> menusIds;
    private Map<String, List<String>> commandAliases;

    public MainConfig(Main plugin) {
        super(plugin, "config.yml");
    }

    @Override
    protected void load() {
        economy = new EconomySection();
        autosell = new AutoSellSection();
        numbersFormat = new NumbersFormatSection();
        sounds = new SoundsSection();
        metrics = getBoolean("metrics", true);
        updateCheck = getBoolean("update-check", true);
        menusIds = new HashSet<>(getStringList("registered-menus"));
        commandAliases = new java.util.HashMap<>();
        org.bukkit.configuration.ConfigurationSection sec = config.getConfigurationSection("commands");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                commandAliases.put(key, getStringList("commands." + key + ".aliases"));
                if (!commandAliases.get(key).isEmpty()) continue;
                // allow shorthand list
                if (sec.isList(key)) {
                    commandAliases.put(key, sec.getStringList(key));
                }
            }
        }
    }

    public String getCommandName(String key, String def) {
        org.bukkit.configuration.ConfigurationSection sec = config.getConfigurationSection("commands." + key);
        if (sec != null && sec.isString("name")) return sec.getString("name", def);
        // shorthand: commands.<key> could be string name? 
        String s = config.getString("commands." + key, null);
        if (s != null && !s.isBlank()) return s;
        return def;
    }

    public List<String> getCommandAliasesOrSelf(String key, String def) {
        org.bukkit.configuration.ConfigurationSection sec = config.getConfigurationSection("commands." + key);
        List<String> res = new java.util.ArrayList<>();
        if (sec != null) {
            if (sec.isList("aliases")) res.addAll(sec.getStringList("aliases"));
            else if (config.isList("commands." + key + ".aliases")) res.addAll(config.getStringList("commands." + key + ".aliases"));
        }
        if (res.isEmpty()) {
            // fallback to old format
            res.addAll(getCommandAliases(key));
        }
        return res;
    }
    public List<String> getCommandAliases(String name) {
        return commandAliases.getOrDefault(name, java.util.Collections.emptyList());
    }

    @Getter
    public class EconomySection {
        private final String type = getString("economy.type", "VAULT");
        private final String coinsengineCurrency = getString("economy.coinsengine.currency-name", "money");
    }

    @Getter
    public class AutoSellSection {
        private final boolean enabled = getBoolean("autosell.enable", true);
        private final String typeMessage = getString("autosell.message-settings.type", "sell");
        private final String sendType = getString("autosell.message-settings.send-type", "message");
        private final int delayMessage = getInt("autosell.message-settings.task-delay", 5);
        private final String typeSell = getString("autosell.settings.type", "pickup");
        private final boolean sellInventory = getBoolean("autosell.settings.sell-inventory", false);
        private final int taskDelay = getInt("autosell.settings.task-delay", 5);
        private final boolean whitelist = getBoolean("autosell.type-list", false);
        private final List<String> worlds = getStringList("autosell.worlds-list");
        private final String startCategory = getString("autosell.start_category", "example");
    }

    @Getter
    public class NumbersFormatSection {
        private final String points = getString("numbers_format.placeholders.points", "%.2f");
        private final String pointsNeeded = getString("numbers_format.placeholders.points_needed", "%.2f");
        private final String guiSellPrice = getString("numbers_format.mainGUI.sell_price", "%.2f");
        private final String guiSellPoints = getString("numbers_format.mainGUI.sell_points", "%.2f");
    }

    @Getter
    public class SoundsSection {
        private final String sell = getString("sounds.sell", "ENTITY_EXPERIENCE_ORB_PICKUP");
        private final float sellVolume = (float) getDouble("sounds.sell-volume", 1.0);
        private final float sellPitch = (float) getDouble("sounds.sell-pitch", 1.0);

        private final String autosell = getString("sounds.autosell", "");
        private final float autosellVolume = (float) getDouble("sounds.autosell-volume", 1.0);
        private final float autosellPitch = (float) getDouble("sounds.autosell-pitch", 1.0);

        private final String noSell = getString("sounds.no-sell", "");
        private final float noSellVolume = (float) getDouble("sounds.no-sell-volume", 1.0);
        private final float noSellPitch = (float) getDouble("sounds.no-sell-pitch", 1.0);
    }
}
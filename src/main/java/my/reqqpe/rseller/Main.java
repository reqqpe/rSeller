package my.reqqpe.rseller;

import my.reqqpe.rseller.api.rSeller;
import lombok.Getter;
import my.reqqpe.rseller.commands.*;
import my.reqqpe.rseller.configs.MigrateConfig;
import my.reqqpe.rseller.configs.BoosterConfig;
import my.reqqpe.rseller.configs.CustomConfig;
import my.reqqpe.rseller.configs.impl.DataBaseConfig;
import my.reqqpe.rseller.configs.impl.ItemsConfig;
import my.reqqpe.rseller.configs.impl.LevelConfig;
import my.reqqpe.rseller.configs.impl.MainConfig;
import my.reqqpe.rseller.configs.impl.MessageConfig;
import my.reqqpe.rseller.configs.storage.ItemStorage;
import my.reqqpe.rseller.database.DataBaseManager;
import my.reqqpe.rseller.listeners.DatabaseListener;
import my.reqqpe.rseller.database.repositories.PlayerRepository;
import my.reqqpe.rseller.database.repositories.SellLogRepository;
import my.reqqpe.rseller.economy.CoinsEngineEconomyProvider;
import my.reqqpe.rseller.economy.EconomyProvider;
import my.reqqpe.rseller.economy.PlayerPointsEconomyProvider;
import my.reqqpe.rseller.economy.VaultEconomyProvider;
import my.reqqpe.rseller.listeners.MenuListener;
import my.reqqpe.rseller.listeners.PlayerPickupItem;
import my.reqqpe.rseller.managers.*;
import my.reqqpe.rseller.menu.*;
import my.reqqpe.rseller.tasks.AutoSellMessageTask;
import my.reqqpe.rseller.tasks.AutoSellTask;
import my.reqqpe.rseller.tasks.PurgeLogsTask;
import my.reqqpe.rseller.tasks.SavePlayerDataCacheTask;
import my.reqqpe.rseller.updateCheker.UpdateChecker;
import my.reqqpe.rseller.utils.Metrics;
import my.reqqpe.rseller.utils.SellerPlaceholderAPI;
import org.black_ixx.playerpoints.PlayerPoints;
import org.black_ixx.playerpoints.PlayerPointsAPI;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.CommandExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


public final class Main extends JavaPlugin {

    @Getter
    private PlayerRepository playerRepository;
    @Getter
    private SellLogRepository sellLogRepository;

    @Getter
    private ItemsConfig itemsConfig;
    @Getter
    private ItemStorage itemStorage;
    @Getter
    private LevelConfig levelConfig;
    @Getter
    private MessageConfig messageConfig;
    @Getter
    private MainConfig mainConfig;
    @Getter
    private DataBaseConfig dataBaseConfig;

    @Getter
    private BoosterConfig boosterConfig;

    @Getter
    private CustomConfig allSellGUIConfig;
    @Getter
    private CustomConfig autoSellGUIConfig;
    @Getter
    private CustomConfig sellLogGUIConfig;
    @Getter
    private CustomConfig itemListGUIConfig;
    @Getter
    private CustomConfig itemEditGUIConfig;
    @Getter
    private HashMap<String , CustomConfig> menusConfigs = new HashMap<>();

    @Getter
    private ItemManager itemManager;
    @Getter
    private SellManager sellManager;
    @Getter
    private AutoSellManager autoSellManager;
    @Getter
    private NumberFormatManager formatManager;
    @Getter
    private BoosterManager boosterManager;
    @Getter
    private LevelManager levelManager;

    @Getter
    private EconomyProvider economy;

    @Getter
    private ChatInputManager chatInputManager;

    private DataBaseManager dataBaseManager;

    public static boolean useNBTAPI = false;
    private Set<String> blockWorlds = new HashSet<>();

    private final HashMap<String, org.bukkit.command.PluginCommand> registeredMenuCommands = new HashMap<>();
    private org.bukkit.command.CommandMap commandMap;


    @Override
    public void onEnable() {
        rSeller.init(this);

        saveDefaultConfig();
        new MigrateConfig().migrate(this);
        loadConfigs();

        if (!setupEconomy()) return;

        if (getServer().getPluginManager().getPlugin("NBTAPI") != null) {
            useNBTAPI = true;
        }

        formatManager = new NumberFormatManager(this);
        levelManager = new LevelManager(levelConfig);
        boosterManager = new BoosterManager(this);
        itemManager = new ItemManager(itemsConfig, this);
        sellManager = new SellManager(this);
        autoSellManager = new AutoSellManager(this);

        if (getServer().getPluginManager().getPlugin("PlaceHolderAPI") == null) {
            getLogger().severe(messageConfig.getConsolePlaceholderApiNotFound());
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        new SellerPlaceholderAPI(this, autoSellManager).register();

        loadMenus();

        org.bukkit.command.PluginCommand sellCommand = getCommand("sell");
        if (sellCommand != null && sellCommand.getExecutor() == this) {
            sellCommand.setExecutor(new SellCommand(this));
        }

        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new MenuListener(this), this);
        pm.registerEvents(new DatabaseListener(this,playerRepository, autoSellManager), this);
        chatInputManager = new ChatInputManager(this);
        pm.registerEvents(chatInputManager, this);

        // Register core commands dynamically (name + aliases from config)
        registerCoreCommand(
            mainConfig.getCommandName("rseller", "rseller"),
            mainConfig.getCommandAliasesOrSelf("rseller", "rseller"),
            new SellAdminCommand(this), new TabCompleteAdmin());
        registerCoreCommand(
            mainConfig.getCommandName("autosell", "autosell"),
            mainConfig.getCommandAliasesOrSelf("autosell", "autosell"),
            new AutoSellCommand(this, autoSellManager, itemManager),
            new AutoSellTabComplete(autoSellManager, itemManager));

        new SavePlayerDataCacheTask(this, playerRepository, dataBaseConfig);

        if (mainConfig.isMetrics()) {
            new Metrics(this, 25999);
            getLogger().info(getMessageConfig().getConsoleBstatsInitialized());
        }

        if (mainConfig.getAutosell().isEnabled()) {
            setupBlockWorlds();
            setupSettingsAutoSell();
        }

        if (mainConfig.isUpdateCheck()) {
            new UpdateChecker(this).check();
        }
    }

    @Override
    public void onDisable() {
        if (playerRepository != null) playerRepository.saveAll();
        if (dataBaseManager != null) dataBaseManager.close();
    }

    private void loadConfigs() {
        messageConfig = new MessageConfig(this);
        messageConfig.setup();

        mainConfig = new MainConfig(this);
        mainConfig.setup();

        dataBaseConfig = new DataBaseConfig(this);
        dataBaseConfig.setup();

        itemsConfig = new ItemsConfig(this);
        itemsConfig.setup();

        boosterConfig = new BoosterConfig(this);
        boosterConfig.setup();

        levelConfig = new LevelConfig(this);
        levelConfig.setup();

        allSellGUIConfig = new CustomConfig(this, "GUI/allSellGUI.yml") {
            @Override protected void load() {}
        };
        allSellGUIConfig.setup();

        autoSellGUIConfig = new CustomConfig(this, "GUI/autoSellGUI.yml") {
            @Override protected void load() {}
        };
        autoSellGUIConfig.setup();

        sellLogGUIConfig = new CustomConfig(this, "GUI/sellLogGUI.yml") {
            @Override protected void load() {}
        };
        sellLogGUIConfig.setup();

        itemListGUIConfig = new CustomConfig(this, "GUI/itemListGUI.yml") {
            @Override protected void load() {}
        };
        itemListGUIConfig.setup();

        itemEditGUIConfig = new CustomConfig(this, "GUI/itemEditGUI.yml") {
            @Override protected void load() {}
        };
        itemEditGUIConfig.setup();

        itemStorage = new ItemStorage(this);

        dataBaseManager = new DataBaseManager(this, dataBaseConfig);
        playerRepository = new PlayerRepository(dataBaseManager);
        playerRepository.createTable();

        if (dataBaseConfig.isLoggingEnabled()) {
            sellLogRepository = new SellLogRepository(dataBaseManager);
            sellLogRepository.createTable();
            if (dataBaseConfig.getLogPurgeDays() > 0) {
                new PurgeLogsTask(this, sellLogRepository, dataBaseConfig.getLogPurgeDays());
            }
        }

        for (Player pl : Bukkit.getOnlinePlayers()) {
            playerRepository.loadPlayerData(pl.getUniqueId());
        }
    }

    public void setupBlockWorlds() {
        blockWorlds.clear();

        List<String> list = mainConfig.getAutosell().getWorlds();
        boolean whitelist = mainConfig.getAutosell().isWhitelist();
        if (whitelist) {
            for (World world : Bukkit.getWorlds()) {
                String worldName = world.getName();
                if (!list.contains(worldName)) {
                    blockWorlds.add(worldName);
                }
            }
        } else {
            blockWorlds.addAll(list);
        }
    }

    public boolean isBlockedWorld(String world) {
        return blockWorlds.contains(world);
    }

    public void playSound(Player player, String soundName, float volume, float pitch) {
        if (soundName == null || soundName.isBlank()) return;
        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase());
            player.playSound(player.getLocation(), sound, volume, pitch);
        } catch (IllegalArgumentException e) {
            getLogger().warning("Unknown sound: " + soundName);
        }
    }

    public void loadMenus() {
        MenuManager.unRegisterAllMenus();
        menusConfigs.clear();

        registerMenuWithCommands("allSellGUI", new SellMenu(this));
        registerMenuWithCommands("autoSellGUI", new AutoSellMenu(this));
        SellLogMenu sellLogMenu = new SellLogMenu(this);
        registerMenuWithCommands("sellLogGUI", sellLogMenu);
        registerMenuWithCommands("itemListGUI", new ItemListMenu(this));
        registerMenuWithCommands("itemEditGUI", new ItemEditMenu(this));

        for (String name : mainConfig.getMenusIds()) {
            CustomConfig customConfig = new CustomConfig(this, "GUI/" + name +".yml") {
                @Override protected void load() {}
            };
            customConfig.setup();
            menusConfigs.put(name, customConfig);
            registerMenuWithCommands(name, new MainMenu(this, customConfig.getConfig(), name));
        }
    }

    private void registerMenuWithCommands(String menuId, AbstractMenu menu) {
        MenuManager.registerMenu(menuId, menu);
        List<String> commands = menu.getMenuCommands();
        for (String cmd : commands) {
            if (cmd == null || cmd.isBlank()) continue;
            String label = cmd.toLowerCase();
            org.bukkit.command.PluginCommand pluginCommand = getCommand(label);
            if (pluginCommand == null) {
                pluginCommand = registeredMenuCommands.get(label);
            }
            if (pluginCommand == null) {
                org.bukkit.command.CommandMap map = getCommandMap();
                if (map == null) {
                    getLogger().severe("Cannot register menu command '" + label + "': command map unavailable");
                    continue;
                }
                pluginCommand = createPluginCommand(label);
                if (pluginCommand == null) continue;
                map.register(getDescription().getName(), pluginCommand);
                registeredMenuCommands.put(label, pluginCommand);
            }
            MenuCommand menuCommand = new MenuCommand(this, menuId);
            pluginCommand.setExecutor(menuCommand);
            pluginCommand.setTabCompleter(menuCommand);
            getLogger().info("Registered command '" + label + "' for menu '" + menuId + "'");
        }
    }

    private void registerCoreCommand(String name, List<String> aliases, CommandExecutor executor, TabCompleter tabCompleter) {
        org.bukkit.command.PluginCommand pluginCommand = getCommand(name);
        boolean fresh = false;
        if (pluginCommand == null) {
            org.bukkit.command.CommandMap map = getCommandMap();
            if (map == null) {
                getLogger().severe("Cannot register command '" + name + "': command map unavailable");
                return;
            }
            pluginCommand = createPluginCommand(name);
            if (pluginCommand == null) return;
            fresh = true;
        }

        String lowerName = name.toLowerCase();
        List<String> merged = new ArrayList<>();
        if (aliases != null) {
            for (String alias : aliases) {
                if (alias == null) continue;
                String a = alias.toLowerCase();
                if (!a.isBlank() && !a.equals(lowerName) && !merged.contains(a)) merged.add(a);
            }
        }
        for (String existing : pluginCommand.getAliases()) {
            String a = existing.toLowerCase();
            if (!a.equals(lowerName) && !merged.contains(a)) merged.add(a);
        }
        org.bukkit.command.CommandMap map = getCommandMap();
        if (fresh && map == null) return;
        if (!merged.isEmpty()) {
            pluginCommand.setAliases(merged);
            if (map != null) map.register(getDescription().getName(), pluginCommand);
        } else if (fresh && map != null) {
            map.register(getDescription().getName(), pluginCommand);
        }

        pluginCommand.setExecutor(executor);
        if (tabCompleter != null) pluginCommand.setTabCompleter(tabCompleter);
        getLogger().info("Registered command '" + name + "'");
    }

    private org.bukkit.command.CommandMap getCommandMap() {
        if (commandMap != null) return commandMap;
        try {
            java.lang.reflect.Field field = getServer().getClass().getDeclaredField("commandMap");
            field.setAccessible(true);
            commandMap = (org.bukkit.command.CommandMap) field.get(getServer());
        } catch (Exception e) {
            getLogger().severe("Failed to access server command map: " + e.getMessage());
        }
        return commandMap;
    }

    private org.bukkit.command.PluginCommand createPluginCommand(String name) {
        try {
            java.lang.reflect.Constructor<org.bukkit.command.PluginCommand> constructor =
                org.bukkit.command.PluginCommand.class.getDeclaredConstructor(String.class, org.bukkit.plugin.Plugin.class);
            constructor.setAccessible(true);
            return constructor.newInstance(name, this);
        } catch (Exception e) {
            getLogger().warning("Failed to create command '" + name + "': " + e.getMessage());
            return null;
        }
    }

    public boolean setupEconomy() {
        String type = mainConfig.getEconomy().getType();

        switch (type.toUpperCase()) {
            case "VAULT": {
                if (getServer().getPluginManager().getPlugin("Vault") == null) {
                    getLogger().severe(getMessageConfig().getConsoleEconomyNotFound().replace("{type}", "Vault"));
                    getServer().getPluginManager().disablePlugin(this);
                    return false;
                }
                this.economy = new VaultEconomyProvider();
                return true;
            }
            case "COINSENGINE": {
                if (getServer().getPluginManager().getPlugin("ExcellentEconomy") == null) {
                    getLogger().severe(getMessageConfig().getConsoleEconomyNotFound().replace("{type}", "ExcellentEconomy"));
                    getServer().getPluginManager().disablePlugin(this);
                    return false;
                }
                String currency = mainConfig.getEconomy().getCoinsengineCurrency();
                this.economy = new CoinsEngineEconomyProvider(currency);
                return true;
            }
            case "PLAYERPOINTS": {
                if (getServer().getPluginManager().getPlugin("PlayerPoints") == null) {
                    getLogger().severe(getMessageConfig().getConsoleEconomyNotFound().replace("{type}", "PlayerPoints"));
                    getServer().getPluginManager().disablePlugin(this);
                    return false;
                }
                PlayerPointsAPI playerPointsAPI = PlayerPoints.getInstance().getAPI();
                this.economy = new PlayerPointsEconomyProvider(playerPointsAPI);
                return true;
            }
            default: {
                getLogger().severe(getMessageConfig().getConsoleEconomyUnknown().replace("{type}", type));
                getServer().getPluginManager().disablePlugin(this);
                return false;
            }
        }
    }

    private void setupSettingsAutoSell() {
        String type = mainConfig.getAutosell().getTypeSell();

        if (type.equalsIgnoreCase("task")) {
            new AutoSellTask(this, sellManager).startTask();
        } else {
            boolean inventorySell = mainConfig.getAutosell().isSellInventory();
            getServer().getPluginManager().registerEvents(new PlayerPickupItem(this, sellManager, inventorySell), this);
        }

        String messageType = mainConfig.getAutosell().getTypeMessage();

        if (messageType.equalsIgnoreCase("task")) {
            new AutoSellMessageTask(this, formatManager).startTask();
        }
    }

}

package de.aci;

import de.aci.gui.AdminMainMenu;
import de.aci.gui.GuiListener;
import de.aci.gui.RecipeIndexMenu;
import de.aci.gui.Ui;
import de.relicaltar.RelicAltarPlugin;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class AciPlugin extends JavaPlugin implements Listener, TabExecutor {

    private ItemManager items;
    private PackManager pack;
    private ChatPrompt prompts;
    private ShulkerManager shulkers;
    private RelicAltarPlugin relic;

    public RelicAltarPlugin relic() { return relic; }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // Alte ACI-config.yml ohne Relic-Einstellungen (Item-Sperre, Altar, Sense): Standardwerte ergaenzen.
        if (!getConfig().isConfigurationSection("altar")) {
            getConfig().options().copyDefaults(true);
            saveConfig();
        }
        // Existing installations keep their old config.yml; fill the configured server domain
        // when no custom GitHub release URL/public address has been entered yet.
        if (getConfig().getString("resource-pack.url", "").isBlank()
                && getConfig().getString("resource-pack.host.public-address", "").isBlank()) {
            getConfig().set("resource-pack.host.public-address", "neptunsmp.de");
            saveConfig();
        }
        if (!new File(getDataFolder(), "items.yml").exists()) saveResource("items.yml", false);
        new File(getDataFolder(), "textures").mkdirs();

        pack = new PackManager(this);
        items = new ItemManager(this);
        items.migrateCrystalDefaults();
        items.load();
        pack.rebuild();
        pack.start();
        items.registerRecipes();

        prompts = new ChatPrompt(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(this, this);
        pm.registerEvents(items, this);
        pm.registerEvents(prompts, this);
        pm.registerEvents(new GuiListener(), this);
        shulkers = new ShulkerManager(this);
        pm.registerEvents(shulkers, this);

        getCommand("aci").setExecutor(this);
        getCommand("aci").setTabCompleter(this);
        getCommand("ci").setExecutor(this);

        new EffectTask(this).runTaskTimer(this, 20L, 10L);
        new AbilityTask(this).runTaskTimer(this, 20L, 5L);

        // ---- Relic-Modul: Item-Sperre (/lock), Altar + Sense (/relic) ----
        relic = new RelicAltarPlugin(this);
        relic.enable();
        for (String c : new String[]{"lock"}) {
            getCommand(c).setExecutor(this);
            getCommand(c).setTabCompleter(this);
        }
    }

    @Override
    public void onDisable() {
        if (relic != null) relic.disable();
        if (shulkers != null) shulkers.saveAndCloseOpenInventories();
        if (pack != null) pack.stop();
    }

    public ItemManager items() { return items; }
    public PackManager pack() { return pack; }
    public ChatPrompt prompts() { return prompts; }

    /** config.yml, items.yml und Texturen neu einlesen, Pack neu bauen und an alle schicken. */
    public void reloadAll() {
        reloadConfig();
        items.migrateCrystalDefaults();
        items.load();
        pack.rebuild();
        pack.start();
        items.registerRecipes();
        Bukkit.getOnlinePlayers().forEach(p -> {
            items.refreshInventory(p);
            if (getConfig().getBoolean("resource-pack.send-on-join", true)) pack.sendTo(p);
        });
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        items.refreshInventory(p);
        if (getConfig().getBoolean("resource-pack.send-on-join", true)) {
            Bukkit.getScheduler().runTaskLater(this, () -> {
                if (p.isOnline()) pack.sendTo(p);
            }, 20L);
        }
    }

    // ------------------------------------------------------------------ Befehle

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        String cn = cmd.getName().toLowerCase(Locale.ROOT);
        if (cn.equals("lock") || cn.equals("relic") || cn.equals("relics")) return relic.onCommand(s, cmd, label, args);
        if (cmd.getName().equalsIgnoreCase("ci")) {
            if (!(s instanceof Player p)) {
                s.sendMessage("Only available in-game.");
                return true;
            }
            new RecipeIndexMenu(this, 0).open(p);
            return true;
        }

        // /aci
        if (args.length == 0) {
            if (!(s instanceof Player p)) {
                s.sendMessage("Only available in-game. Console: /aci reload | give <id> <player> [amount] | list");
                return true;
            }
            new AdminMainMenu(this, 0).open(p);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                s.sendMessage(Ui.text("&6[ACI] Items: &f" + String.join(", ",
                        items.all().stream().map(c -> c.id).toList())));
            }
            case "altar", "relic" -> {
                if (s instanceof Player pl && pl.hasPermission("aci.admin")) relic.openHub(pl);
                else s.sendMessage(Ui.text("&cNo permission."));
            }
            case "relics" -> {
                if (s instanceof Player pl) relic.openBook(pl);
            }
            case "enchant" -> {
                if (!(s instanceof Player pl) || !pl.hasPermission("aci.admin")) {
                    s.sendMessage(Ui.text("&cNo permission."));
                    return true;
                }
                if (args.length < 2) {
                    s.sendMessage(Ui.text("&c/aci enchant <enchantment> [level]"));
                    return true;
                }
                int lv = 1;
                if (args.length >= 3) {
                    try { lv = Integer.parseInt(args[2]); } catch (NumberFormatException ex) { }
                }
                relic.enchantHeld(pl, args[1], lv);
            }
            case "give" -> {
                if (args.length >= 2 && (args[1].equalsIgnoreCase("scythe") || args[1].equalsIgnoreCase("sense")
                        || args[1].equalsIgnoreCase("altar"))) {
                    return relic.onCommand(s, cmd, label, args);
                }
                if (args.length < 2) {
                    s.sendMessage(Ui.text("&c/aci give <id> [player] [amount]"));
                    return true;
                }
                CustomItem ci = items.get(args[1].toLowerCase(Locale.ROOT));
                if (ci == null) {
                    s.sendMessage(Ui.text("&cUnknown item: " + args[1]));
                    return true;
                }
                Player target = args.length >= 3 ? Bukkit.getPlayerExact(args[2]) : (s instanceof Player pl ? pl : null);
                if (target == null) {
                    s.sendMessage(Ui.text("&cPlayer not found."));
                    return true;
                }
                int amount = 1;
                if (args.length >= 4) {
                    try {
                        amount = Math.max(1, Math.min(2304, Integer.parseInt(args[3])));
                    } catch (NumberFormatException ex) {
                        s.sendMessage(Ui.text("&cInvalid amount."));
                        return true;
                    }
                }
                items.give(target, ci, amount);
                s.sendMessage(Ui.text("&a[ACI] Gave " + amount + "x " + Ui.plain(ci.name) + " to " + target.getName() + "."));
            }
            default -> s.sendMessage(Ui.text("&c/aci [give|list|altar|relics|enchant]"));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        String cn = cmd.getName().toLowerCase(Locale.ROOT);
        if (cn.equals("lock") || cn.equals("relic") || cn.equals("relics")) return relic.onTabComplete(s, cmd, label, args);
        List<String> out = new ArrayList<>();
        if (!cmd.getName().equalsIgnoreCase("aci")) return out;
        if (args.length == 1) {
            for (String o : List.of("give", "list", "altar", "relics", "enchant")) if (o.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(o);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("enchant")) {
            for (String n : relic.enchantNames()) if (n.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(n);
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            for (String n : List.of("scythe", "altar")) if (n.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(n);
            for (CustomItem c : items.all()) if (c.id.startsWith(args[1].toLowerCase(Locale.ROOT))) out.add(c.id);
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            for (Player p : Bukkit.getOnlinePlayers()) if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[2].toLowerCase(Locale.ROOT))) out.add(p.getName());
        }
        return out;
    }
}

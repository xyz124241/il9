package de.relicaltar;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import de.aci.AciPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.Server;
import java.util.logging.Logger;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Relic module (item lock + altar + scythe). Runs INSIDE the ACI plugin; not a JavaPlugin any more. */
public final class RelicAltarPlugin implements Listener {

    private final AciPlugin host;

    public RelicAltarPlugin(AciPlugin host) { this.host = host; }

    public AciPlugin host() { return host; }
    FileConfiguration getConfig() { return host.getConfig(); }
    File getDataFolder() { return host.getDataFolder(); }
    Logger getLogger() { return host.getLogger(); }
    Server getServer() { return host.getServer(); }
    /** Keys/recipes of the relic module keep the namespace "relicaltar". */
    String getName() { return "relicaltar"; }
    void reloadConfig() { host.reloadConfig(); }


    private LockManager locks;
    private LockListener lockListener;
    private SenseItem sense;
    private AciBridge aci;
    private Tokens tokens;
    private AltarManager altars;
    private final Map<UUID, LockMenu> awaitingSearch = new HashMap<>();

    LockManager locks() { return locks; }
    SenseItem sense() { return sense; }
    AciBridge aci() { return aci; }
    Tokens tokens() { return tokens; }
    AltarManager altars() { return altars; }

    // ---- entry points used by the ACI menus / commands ----
    /** Called by ACI after it built the "scythe" / "altar" item: adds the behaviour markers. */
    public void decorate(ItemStack st, String aciId) {
        if (sense == null || altars == null) return;
        if (aciId.equals("scythe")) sense.decorate(st);
        else if (aciId.equals("altar")) altars.decorateAltar(st);
    }

    public ItemStack altarItem() { return altars.createAltarItem(1); }
    public ItemStack scytheItem() { return sense.create(); }
    public void openHub(Player p) { new HubMenu(this, p).open(); }
    public void openLock(Player p) { new LockMenu(this, locks, p).open(); }
    public void openBook(Player p) { new RelicBookMenu(this, p).open(); }

    /** /aci enchant <enchantment> [level]: any sword, axe or mace enchantment on the scythe in the main hand. */
    public void enchantHeld(Player p, String name, int level) {
        ItemStack hand = p.getInventory().getItemInMainHand();
        if (!sense.isSense(hand)) {
            p.sendMessage(Ui.c("&cHold the scythe in your main hand."));
            return;
        }
        org.bukkit.enchantments.Enchantment en = org.bukkit.Registry.ENCHANTMENT.get(
                org.bukkit.NamespacedKey.minecraft(name.toLowerCase(java.util.Locale.ROOT)));
        if (en == null) {
            p.sendMessage(Ui.c("&cUnknown enchantment: " + name));
            return;
        }
        int lvl = Math.max(1, Math.min(255, level));
        hand.addUnsafeEnchantment(en, lvl);
        p.getInventory().setItemInMainHand(hand);
        p.sendMessage(Ui.c("&aApplied &f" + name + " " + lvl + " &ato the scythe."));
    }

    public List<String> enchantNames() {
        List<String> out = new ArrayList<>();
        for (org.bukkit.enchantments.Enchantment e : org.bukkit.Registry.ENCHANTMENT) out.add(e.getKey().getKey());
        return out;
    }

    public void enable() {
        aci = new AciBridge(this);
        sense = new SenseItem(this);
        tokens = new Tokens(this);
        altars = new AltarManager(this);
        locks = new LockManager(this);
        altars.load();
        altars.registerCraftRecipe();

        lockListener = new LockListener(this, locks);
        Bukkit.getPluginManager().registerEvents(lockListener,host);
        Bukkit.getPluginManager().registerEvents(new SenseListener(this, sense),host);
        Bukkit.getPluginManager().registerEvents(new SenseEnchantListener(sense),host);
        Bukkit.getPluginManager().registerEvents(new AltarListener(this, altars),host);
        Bukkit.getPluginManager().registerEvents(new MenuListener(),host);
        Bukkit.getPluginManager().registerEvents(this,host);

        Bukkit.getScheduler().runTaskTimer(host, altars::tick, 20L, 2L);
        Bukkit.getScheduler().runTaskTimer(host, () -> {
            if (!getConfig().getBoolean("remove-locked-items", true)) return;
            for (Player p : Bukkit.getOnlinePlayers()) lockListener.purgePlayer(p);
        }, 40L, 40L);

        // ACI registers its recipes in its own onEnable; remove them after everything is loaded and again periodically (reloads).
        Bukkit.getScheduler().runTaskTimer(host, this::removeAciRecipes, 20L, 200L);

        getLogger().info("RelicAltar active - " + locks.all().size() + " locked items, "
                + altars.recipes().size() + " altar recipes, " + altars.altars().size() + " altars, ACI: " + aci.available());
    }

    public void disable() {
        if (altars != null) {
            altars.unregisterCraftRecipe();
            altars.shutdown();
        }
    }

    // ------------------------------------------------------------------ ACI recipes

    boolean isAciRecipe(Recipe r) {
        return getConfig().getBoolean("block-aci-recipes", true)
                && r instanceof Keyed k && k.getKey().getNamespace().equals("aci")
                && !k.getKey().getKey().startsWith("altar_");
    }

    private void removeAciRecipes() {
        if (!getConfig().getBoolean("block-aci-recipes", true)) return;
        List<NamespacedKey> keys = new ArrayList<>();
        Iterator<Recipe> it = Bukkit.recipeIterator();
        while (it.hasNext()) {
            Recipe r = it.next();
            if (r instanceof Keyed k && k.getKey().getNamespace().equals("aci") && !k.getKey().getKey().startsWith("altar_")) keys.add(k.getKey());
        }
        if (keys.isEmpty()) return;
        for (NamespacedKey key : keys) Bukkit.removeRecipe(key);
        Bukkit.updateRecipes();
        getLogger().info("Removed " + keys.size() + " ACI crafting recipes (ACI items are altar-only now).");
    }

    // ------------------------------------------------------------------ Chat search + resource pack

    void awaitSearch(Player p, LockMenu menu) {
        awaitingSearch.put(p.getUniqueId(), menu);
    }

    @EventHandler
    public void onChat(AsyncChatEvent e) {
        LockMenu menu = awaitingSearch.remove(e.getPlayer().getUniqueId());
        if (menu == null) return;
        e.setCancelled(true);
        String text = Ui.plain(e.message()).trim();
        Bukkit.getScheduler().runTask(host, () -> {
            menu.setSearch(text.equals("-") ? "" : text);
            menu.open();
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        awaitingSearch.remove(e.getPlayer().getUniqueId());
    }

    // ------------------------------------------------------------------ Commands

    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        if (cmd.getName().equalsIgnoreCase("relics")) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Players only.");
                return true;
            }
            new RelicBookMenu(this, p).open();
            return true;
        }
        if (!sender.hasPermission("relicaltar.admin")) {
            sender.sendMessage(Ui.c("&cYou do not have permission."));
            return true;
        }
        if (cmd.getName().equalsIgnoreCase("lock")) return lockCommand(sender, args);
        return relicCommand(sender, args);
    }

    private void reloadAll() {
        reloadConfig();
        locks.load();
        altars.load();
        altars.registerCraftRecipe();
    }

    private boolean lockCommand(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Players only. Console: /lock list | reload");
                return true;
            }
            new LockMenu(this, locks, p).open();
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "list" -> {
                List<String> names = new ArrayList<>();
                for (Material m : locks.all()) names.add(m.name());
                java.util.Collections.sort(names);
                sender.sendMessage(Ui.c("&8[&bItemLock&8] &7Locked (" + names.size() + "): &f" + (names.isEmpty() ? "-" : String.join(", ", names))));
            }
            case "reload" -> {
                reloadAll();
                sender.sendMessage(Ui.c("&8[&bItemLock&8] &aReloaded."));
            }
            default -> sender.sendMessage(Ui.c("&7/lock &8[list|reload]"));
        }
        return true;
    }

    private String tokenArg(String arg) {
        return switch (arg.toLowerCase(Locale.ROOT)) {
            case "altar" -> Tokens.ALTAR;
            case "sense", "scythe" -> Tokens.SENSE;
            default -> arg;
        };
    }

    private boolean relicCommand(CommandSender sender, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player p)) {
                sender.sendMessage("Players only. Console: /relic give|list|reset|reload");
                return true;
            }
            new HubMenu(this, p).open();
            return true;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "give" -> {
                if (args.length < 2) {
                    sender.sendMessage(Ui.c("&7/relic give <altar|scythe|aci:id|mc:MATERIAL> [player] [amount]"));
                    return true;
                }
                String token = tokenArg(args[1]);
                if (!tokens.valid(token)) {
                    sender.sendMessage(Ui.c("&cUnknown item: " + token));
                    return true;
                }
                Player target = args.length >= 3 ? Bukkit.getPlayerExact(args[2]) : (sender instanceof Player p ? p : null);
                if (target == null) {
                    sender.sendMessage(Ui.c("&cPlayer not found."));
                    return true;
                }
                int amount = 1;
                if (args.length >= 4) {
                    try { amount = Math.max(1, Integer.parseInt(args[3])); } catch (NumberFormatException ignored) { }
                }
                ItemStack it = tokens.create(token, amount);
                for (ItemStack rest : target.getInventory().addItem(it).values()) {
                    target.getWorld().dropItemNaturally(target.getLocation(), rest);
                }
                sender.sendMessage(Ui.c("&8[&5Relic&8] &7Gave &f" + tokens.plainName(token) + " &7to &f" + target.getName() + "&7."));
            }
            case "list" -> {
                sender.sendMessage(Ui.c("&8[&5Relic&8] &7Altars (" + altars.altars().size() + "):"));
                for (AltarManager.Altar a : altars.altars()) {
                    sender.sendMessage(Ui.c("&8- &f" + a.world + " " + a.x + " " + a.y + " " + a.z
                            + (a.natural ? " &7(natural)" : " &7(placed)")
                            + (a.busy() ? " &5(forging " + tokens.plainName(a.busyToken) + ")" : "")));
                }
            }
            case "reset" -> {
                if (args.length < 2) {
                    sender.sendMessage(Ui.c("&7/relic reset <scythe|altar|aci:id|mc:MATERIAL>"));
                    return true;
                }
                String token = tokenArg(args[1]);
                altars.limit(token).crafted = 0;
                altars.saveRecipes();
                sender.sendMessage(Ui.c("&8[&5Relic&8] &7Craft counter of &f" + tokens.plainName(token) + " &7was reset."));
            }
            case "removealtar" -> {
                if (!(sender instanceof Player p)) return true;
                Block b = p.getTargetBlockExact(6);
                AltarManager.Altar a = altars.altarAt(b);
                if (a == null) {
                    sender.sendMessage(Ui.c("&cLook at an altar (max. 6 blocks)."));
                    return true;
                }
                altars.removeAltar(a, false);
                b.setType(Material.AIR);
                sender.sendMessage(Ui.c("&8[&5Relic&8] &7Altar removed."));
            }
            case "reload" -> {
                reloadAll();
                sender.sendMessage(Ui.c("&8[&5Relic&8] &aReloaded."));
            }
            default -> sender.sendMessage(Ui.c("&7/relic &8[give|list|reset|removealtar|reload]"));
        }
        return true;
    }

    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String alias, @NotNull String[] args) {
        List<String> out = new ArrayList<>();
        if (cmd.getName().equalsIgnoreCase("lock")) {
            if (args.length == 1) out.addAll(List.of("list", "reload"));
        } else if (cmd.getName().equalsIgnoreCase("relic")) {
            if (args.length == 1) {
                out.addAll(List.of("give", "list", "reset", "removealtar", "reload"));
            } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("reset"))) {
                out.add("altar");
                out.add("scythe");
                for (String id : aci.ids()) out.add("aci:" + id);
            } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
                for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
            }
        }
        String last = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        out.removeIf(s -> !s.toLowerCase(Locale.ROOT).startsWith(last));
        return out;
    }
}

package de.relicaltar;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** List of all altar recipes (admin). */
final class RecipeListMenu extends Menu {

    private static final int PER_PAGE = 45;

    private final RelicAltarPlugin plugin;
    private final Player player;
    private int page = 0;
    private List<AltarManager.Recipe> shown = new ArrayList<>();

    RecipeListMenu(RelicAltarPlugin plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
    }

    void open() {
        inv = Bukkit.createInventory(this, 54, Component.text("Altar Recipes"));
        shown = new ArrayList<>(plugin.altars().recipes());
        int pages = Math.max(1, (int) Math.ceil(shown.size() / (double) PER_PAGE));
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= shown.size()) break;
            AltarManager.Recipe r = shown.get(idx);
            ItemStack it;
            if (r.result == null || !plugin.tokens().valid(r.result)) {
                it = Ui.button(Material.STRUCTURE_VOID, "&7" + r.id + " &8(no result)", "&eClick to edit");
            } else {
                it = plugin.tokens().create(r.result, r.amount);
                ItemMeta meta = it.getItemMeta();
                AltarManager.Limit l = plugin.altars().limit(r.result);
                List<Component> lore = new ArrayList<>(Ui.lore("", "&8Recipe: &7" + r.id,
                        l.mythic ? "&6&lMYTHIC" : "&7Common relic",
                        "&7Limit: &f" + (l.max < 0 ? "unlimited" : l.crafted + " / " + l.max + " crafted"),
                        "&eClick to edit"));
                if (meta.lore() != null) lore.addAll(0, meta.lore());
                meta.lore(lore);
                it.setItemMeta(meta);
            }
            inv.setItem(i, it);
        }
        inv.setItem(45, Ui.button(Material.ARROW, "&e<< Back"));
        inv.setItem(48, Ui.button(Material.COMPASS, "&dMain menu"));
        inv.setItem(49, Ui.button(Material.EMERALD, "&aNew recipe", "&7Create an empty recipe"));
        inv.setItem(50, Ui.button(Material.PAPER, "&fPage " + (page + 1) + " / " + pages));
        inv.setItem(53, Ui.button(Material.ARROW, "&eNext >>"));
        player.openInventory(inv);
    }

    @Override
    void click(InventoryClickEvent e) {
        int slot = e.getRawSlot();
        if (slot < PER_PAGE) {
            int idx = page * PER_PAGE + slot;
            if (idx < shown.size()) new RecipeEditMenu(plugin, player, shown.get(idx)).open();
            return;
        }
        switch (slot) {
            case 45 -> { page--; open(); }
            case 53 -> { page++; open(); }
            case 48 -> new HubMenu(plugin, player).open();
            case 49 -> new RecipeEditMenu(plugin, player, plugin.altars().newRecipe()).open();
            default -> { }
        }
    }
}

package de.aci.gui;

import de.aci.AciPlugin;
import de.aci.CustomItem;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** /aci - overview of all custom items; starting point for creating and editing them. */
public final class AdminMainMenu extends Menu {
    private final int page;
    private final int pages;
    private final List<CustomItem> list;

    public AdminMainMenu(AciPlugin plugin, int page) {
        super(plugin);
        this.list = new ArrayList<>(plugin.items().all());
        this.pages = Math.max(1, (list.size() + 2 + 44) / 45);
        this.page = Math.min(Math.max(page, 0), pages - 1);
        inv = Bukkit.createInventory(this, 54, Ui.text("&8ACI Admin &7(" + (this.page + 1) + "/" + pages + ")"));

        for (int i = 0; i < 45; i++) {
            int idx = this.page * 45 + i;
            if (idx >= list.size() + 2) break;
            if (idx >= list.size()) {
                boolean altar = idx == list.size();
                ItemStack sp = altar ? plugin.relic().altarItem() : plugin.relic().scytheItem();
                Ui.addLore(sp, "", "&8ID: " + (altar ? "altar" : "scythe"), "&eClick: &7get item");
                inv.setItem(i, sp);
                continue;
            }
            CustomItem ci = list.get(idx);
            ItemStack st = plugin.items().create(ci, 1);
            Ui.addLore(st, "", "&8ID: " + ci.id,
                    "&7Recipes: &f" + ci.recipes.size(),
                    "&eLeft click: &7edit",
                    "&eRight click: &7get item");
            inv.setItem(i, st);
        }
        for (int i = 45; i < 54; i++) inv.setItem(i, Ui.pane());
        if (this.page > 0) inv.setItem(45, Ui.button(Material.ARROW, "&ePrevious page"));
        if (this.page < pages - 1) inv.setItem(53, Ui.button(Material.ARROW, "&eNext page"));
        inv.setItem(49, Ui.button(Material.NETHER_STAR, "&aNew custom item",
                "&7Creates a new item and", "&7opens the editor."));

        inv.setItem(51, Ui.button(Material.BOOK, "&6Recipe book (/ci)", "&7What players see."));
        inv.setItem(48, Ui.button(Material.CRYING_OBSIDIAN, "&5Altar & scythe", "&7Altar recipes, craft limits,", "&7mythic relics, get the scythe."));
    }

    @Override
    public void onClick(InventoryClickEvent e) {
        Player p = (Player) e.getWhoClicked();
        int slot = e.getSlot();

        if (slot < 45) {
            int idx = page * 45 + slot;
            if (idx == list.size() || idx == list.size() + 1) {
                ItemStack give = idx == list.size() ? plugin.relic().altarItem() : plugin.relic().scytheItem();
                p.getInventory().addItem(give).values().forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
                return;
            }
            if (idx >= list.size()) return;
            CustomItem ci = list.get(idx);
            if (e.getClick() == ClickType.RIGHT || e.getClick() == ClickType.SHIFT_RIGHT) {
                plugin.items().give(p, ci, e.isShiftClick() ? ci.material.getMaxStackSize() : 1);
            } else {
                new ItemEditorMenu(plugin, ci).open(p);
            }
            return;
        }
        switch (slot) {
            case 45 -> {
                if (page > 0) new AdminMainMenu(plugin, page - 1).open(p);
            }
            case 53 -> {
                if (page < pages - 1) new AdminMainMenu(plugin, page + 1).open(p);
            }
            case 51 -> new RecipeIndexMenu(plugin, 0).open(p);
            case 48 -> plugin.relic().openHub(p);
            case 49 -> plugin.prompts().ask(p,
                    "Enter the ID of the new item (a-z, 0-9, _ only).",
                    text -> {
                        String id = text.toLowerCase(Locale.ROOT);
                        if (!id.matches("[a-z0-9_]{1,32}")) {
                            p.sendMessage(Ui.text("&c[ACI] Invalid ID. Allowed: a-z, 0-9 and _ (max. 32 characters)."));
                            new AdminMainMenu(plugin, page).open(p);
                        } else if (plugin.items().get(id) != null) {
                            p.sendMessage(Ui.text("&c[ACI] That ID already exists."));
                            new AdminMainMenu(plugin, page).open(p);
                        } else {
                            new ItemEditorMenu(plugin, plugin.items().createItem(id)).open(p);
                        }
                    },
                    () -> new AdminMainMenu(plugin, page).open(p));
            default -> { }
        }
    }
}

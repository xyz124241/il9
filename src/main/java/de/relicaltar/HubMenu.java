package de.relicaltar;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

/** Main menu of /relic. */
final class HubMenu extends Menu {

    private final RelicAltarPlugin plugin;
    private final Player player;

    HubMenu(RelicAltarPlugin plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
    }

    void open() {
        inv = Bukkit.createInventory(this, 27, Component.text("Relic Management"));
        inv.setItem(10, Ui.button(Material.BARRIER, "&cItem Lock", "&7Lock / unlock items", "&7(with confirmation)"));
        inv.setItem(12, Ui.button(Material.CRAFTING_TABLE, "&dAltar Recipes", "&7Create and edit recipes", "&7Set craft limits and mythic relics"));
        inv.setItem(14, plugin.altars().createAltarItem(1));
        inv.setItem(16, plugin.tokens().create(Tokens.SENSE, 1));
        inv.setItem(22, Ui.button(Material.OAK_DOOR, "&7Close"));
        player.openInventory(inv);
    }

    @Override
    void click(InventoryClickEvent e) {
        switch (e.getRawSlot()) {
            case 10 -> new LockMenu(plugin, plugin.locks(), player).open();
            case 12 -> new RecipeListMenu(plugin, player).open();
            case 14 -> player.getInventory().addItem(plugin.altars().createAltarItem(1));
            case 16 -> player.getInventory().addItem(plugin.tokens().create(Tokens.SENSE, 1));
            case 22 -> player.closeInventory();
            default -> { }
        }
    }
}

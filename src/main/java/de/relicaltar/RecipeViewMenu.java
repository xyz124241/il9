package de.relicaltar;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/** Read-only view of one altar recipe. */
final class RecipeViewMenu extends Menu {

    private static final int[] GRID = {1, 2, 3, 10, 11, 12, 19, 20, 21};

    private final RelicAltarPlugin plugin;
    private final Player player;
    private final AltarManager.Recipe recipe;

    RecipeViewMenu(RelicAltarPlugin plugin, Player player, AltarManager.Recipe recipe) {
        this.plugin = plugin;
        this.player = player;
        this.recipe = recipe;
    }

    void open() {
        inv = Bukkit.createInventory(this, 27, Component.text("Recipe: " + plugin.tokens().plainName(recipe.result)));
        ItemStack fill = Ui.button(Material.BLACK_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 27; i++) inv.setItem(i, fill);
        for (int i = 0; i < 9; i++) {
            String t = recipe.grid[i];
            inv.setItem(GRID[i], t != null && plugin.tokens().valid(t) ? plugin.tokens().create(t, 1)
                    : Ui.button(Material.LIGHT_GRAY_STAINED_GLASS_PANE, "&8-"));
        }
        inv.setItem(14, Ui.button(Material.ARROW, "&7Forge at an altar"));
        ItemStack res = plugin.tokens().create(recipe.result, recipe.amount);
        res.setAmount(Math.max(1, Math.min(recipe.amount, res.getMaxStackSize())));
        inv.setItem(15, res);
        inv.setItem(23, Ui.button(plugin.altars().isMythic(recipe.result) ? Material.NETHER_STAR : Material.IRON_NUGGET,
                plugin.altars().isMythic(recipe.result) ? "&6&lMYTHIC" : "&7Common relic",
                plugin.altars().isMythic(recipe.result) ? "&7Coordinates are announced when crafted." : "&7No announcement."));
        inv.setItem(26, Ui.button(Material.ARROW, "&e<< Back"));
        player.openInventory(inv);
    }

    @Override
    void click(InventoryClickEvent e) {
        if (e.getRawSlot() == 26) new RelicBookMenu(plugin, player).open();
    }
}

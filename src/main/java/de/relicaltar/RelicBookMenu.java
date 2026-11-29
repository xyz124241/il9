package de.relicaltar;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Relic book for everyone: all relics that can be crafted at an altar, and whether you have the ingredients. */
final class RelicBookMenu extends Menu {

    private static final int PER_PAGE = 45;

    private final RelicAltarPlugin plugin;
    private final Player player;
    private int page = 0;
    private List<AltarManager.Recipe> shown = new ArrayList<>();

    RelicBookMenu(RelicAltarPlugin plugin, Player player) {
        this.plugin = plugin;
        this.player = player;
    }

    private Map<String, Integer> inventoryCounts() {
        Map<String, Integer> counts = new HashMap<>();
        for (ItemStack st : player.getInventory().getContents()) {
            String t = plugin.tokens().tokenOf(st);
            if (t != null) counts.merge(t, st.getAmount(), Integer::sum);
        }
        return counts;
    }

    static boolean hasIngredients(AltarManager.Recipe r, Map<String, Integer> have) {
        Map<String, Integer> need = new HashMap<>();
        for (String t : r.grid) if (t != null) need.merge(t, 1, Integer::sum);
        for (Map.Entry<String, Integer> n : need.entrySet()) {
            if (have.getOrDefault(n.getKey(), 0) < n.getValue()) return false;
        }
        return true;
    }

    void open() {
        inv = Bukkit.createInventory(this, 54, Component.text("Relic Book"));
        shown = new ArrayList<>();
        for (AltarManager.Recipe r : plugin.altars().allRecipes()) {
            if (r.result != null && plugin.tokens().valid(r.result)) shown.add(r);
        }
        shown.sort((a, b) -> Boolean.compare(plugin.altars().isMythic(b.result), plugin.altars().isMythic(a.result)));
        Map<String, Integer> have = inventoryCounts();
        int pages = Math.max(1, (int) Math.ceil(shown.size() / (double) PER_PAGE));
        page = Math.max(0, Math.min(page, pages - 1));
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= shown.size()) break;
            AltarManager.Recipe r = shown.get(idx);
            int left = plugin.altars().left(r.result);
            ItemStack it = plugin.tokens().create(r.result, r.amount);
            it.setAmount(Math.max(1, Math.min(r.amount, it.getMaxStackSize())));
            ItemMeta meta = it.getItemMeta();
            List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lore.add(Component.empty());
            lore.add(Ui.c(plugin.altars().isMythic(r.result) ? "&6&lMYTHIC" : "&7Relic"));
            if (left == 0) lore.add(Ui.c("&c&lSOLD OUT"));
            else lore.add(Ui.c(left < 0 ? "&7Crafts left: &funlimited" : "&7Crafts left: &f" + left));
            if (left != 0) lore.add(Ui.c(hasIngredients(r, have) ? "&a✔ You have all ingredients" : "&7✘ Ingredients missing"));
            lore.add(Ui.c("&eClick to view the recipe"));
            meta.lore(lore);
            it.setItemMeta(meta);
            inv.setItem(i, it);
        }
        inv.setItem(45, Ui.button(Material.SPECTRAL_ARROW, "&e< Previous page"));
        inv.setItem(49, Ui.button(Material.PAPER, "&fPage " + (page + 1) + " / " + pages, "&7" + shown.size() + " relics"));
        inv.setItem(53, Ui.button(Material.ARROW, "&eNext >>"));
        inv.setItem(52, Ui.button(Material.BARRIER, "&cClose"));
        inv.setItem(46, Ui.button(Material.BOOK, "&6Back to recipe book", "&7All other ACI recipes (/ci)."));
        player.openInventory(inv);
    }

    @Override
    void click(InventoryClickEvent e) {
        int slot = e.getRawSlot();
        if (slot < PER_PAGE) {
            int idx = page * PER_PAGE + slot;
            if (idx < shown.size()) new RecipeViewMenu(plugin, player, shown.get(idx)).open();
            return;
        }
        switch (slot) {
            case 45 -> { page--; open(); }
            case 53 -> { page++; open(); }
            case 52 -> player.closeInventory();
            case 46 -> new de.aci.gui.RecipeIndexMenu(plugin.host(), 0).open(player);
            default -> { }
        }
    }
}

package de.relicaltar;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lets the Scythe take every sword, axe and mace enchantment in the anvil (books or tools). */
final class SenseEnchantListener implements Listener {

    private static final List<String> ALLOWED = List.of(
            "sharpness", "smite", "bane_of_arthropods", "knockback", "fire_aspect", "looting", "sweeping_edge",
            "efficiency", "silk_touch", "unbreaking", "mending", "density", "breach", "wind_burst");

    private final SenseItem sense;

    SenseEnchantListener(SenseItem sense) {
        this.sense = sense;
    }

    private static boolean allowed(Enchantment e) {
        return ALLOWED.contains(e.getKey().getKey());
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onAnvil(PrepareAnvilEvent e) {
        AnvilInventory inv = e.getInventory();
        ItemStack first = inv.getFirstItem();
        ItemStack second = inv.getSecondItem();
        if (first == null || second == null || !sense.isSense(first)) return;

        Map<Enchantment, Integer> source = new HashMap<>();
        if (second.getType() == Material.ENCHANTED_BOOK && second.getItemMeta() instanceof EnchantmentStorageMeta em) {
            source.putAll(em.getStoredEnchants());
        } else {
            String n = second.getType().name();
            if (n.endsWith("_SWORD") || n.endsWith("_AXE") || n.equals("MACE")) source.putAll(second.getEnchantments());
        }
        if (source.isEmpty()) return;

        ItemStack result = first.clone();
        int cost = 0;
        for (Map.Entry<Enchantment, Integer> en : source.entrySet()) {
            Enchantment ench = en.getKey();
            if (!allowed(ench)) continue;
            boolean conflict = false;
            for (Enchantment have : result.getEnchantments().keySet()) {
                if (!have.equals(ench) && have.conflictsWith(ench)) conflict = true;
            }
            if (conflict) continue;
            int existing = result.getEnchantmentLevel(ench);
            int level = en.getValue();
            int target = existing == level ? Math.min(ench.getMaxLevel(), level + 1) : Math.max(existing, level);
            if (target > existing) {
                result.addUnsafeEnchantment(ench, target);
                cost += Math.max(1, target) * 2;
            }
        }
        if (cost == 0) return;
        e.setResult(result);
        e.getView().setRepairCost(Math.min(39, cost));
    }
}

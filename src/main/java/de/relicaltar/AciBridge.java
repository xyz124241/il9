package de.relicaltar;

import de.aci.CustomItem;
import de.aci.ItemManager;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

/** Link to ACI. ACI lives in the same plugin now, so direct access (no reflection). */
final class AciBridge {

    private final RelicAltarPlugin plugin;
    private final NamespacedKey idKey = NamespacedKey.fromString("aci:id");

    AciBridge(RelicAltarPlugin plugin) { this.plugin = plugin; }

    private ItemManager items() { return plugin.host().items(); }

    boolean available() { return items() != null; }

    String idOf(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) return null;
        return stack.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    List<String> ids() {
        List<String> out = new ArrayList<>();
        if (items() == null) return out;
        for (CustomItem ci : items().all()) out.add(ci.id);
        return out;
    }

    boolean exists(String id) { return items() != null && items().get(id) != null; }

    String plainName(String id) {
        CustomItem ci = items() == null ? null : items().get(id);
        if (ci == null) return id;
        try { return Ui.plain(Ui.mm(ci.name)); } catch (Exception ex) { return id; }
    }

    ItemStack create(String id, int amount) {
        CustomItem ci = items() == null ? null : items().get(id);
        if (ci == null) return Ui.button(Material.BARRIER, "&cACI item missing: " + id);
        return items().create(ci, Math.max(1, amount));
    }
}

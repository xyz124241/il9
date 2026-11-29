package de.relicaltar;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** The Scythe: sword damage + axe shield break + mace smash. Base item: mace (vanilla smash damage, wind burst, density, breach). */
final class SenseItem {

    private final RelicAltarPlugin plugin;
    private final NamespacedKey idKey;

    SenseItem(RelicAltarPlugin plugin) {
        this.plugin = plugin;
        this.idKey = NamespacedKey.fromString("relicaltar:sense");
    }

    /** The scythe is the ACI item "scythe" (name, lore, base item, attributes ... editable in /aci). */
    ItemStack create() {
        de.aci.CustomItem ci = plugin.host().items() == null ? null : plugin.host().items().get("scythe");
        if (ci != null) return plugin.host().items().create(ci, 1);
        return createLegacy();
    }

    /** Adds the markers that make the item the scythe (called while ACI builds it). */
    void decorate(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.BYTE, (byte) 1);
        int dur = plugin.getConfig().getInt("sense.durability", 500);
        if (dur > 0 && meta instanceof Damageable dm && !dm.hasMaxDamage()) dm.setMaxDamage(dur);
        if (!meta.hasItemModel() && plugin.getConfig().getBoolean("sense.use-custom-model", true)) {
            meta.setItemModel(NamespacedKey.fromString("sensepack:" + plugin.getConfig().getString("sense.model", "sense")));
        }
        item.setItemMeta(meta);
    }

    private ItemStack createLegacy() {
        ItemStack item = new ItemStack(Material.MACE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Ui.c("&f&lScythe"));
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.BYTE, (byte) 1);
        // Sword damage and speed (a bare mace is much slower); the mace smash itself is vanilla.
        meta.addAttributeModifier(org.bukkit.attribute.Attribute.ATTACK_DAMAGE, new org.bukkit.attribute.AttributeModifier(
                NamespacedKey.fromString("relicaltar:sense_damage"), plugin.getConfig().getDouble("sense.attack-damage", 7.0),
                org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER, org.bukkit.inventory.EquipmentSlotGroup.MAINHAND));
        meta.addAttributeModifier(org.bukkit.attribute.Attribute.ATTACK_SPEED, new org.bukkit.attribute.AttributeModifier(
                NamespacedKey.fromString("relicaltar:sense_speed"), plugin.getConfig().getDouble("sense.attack-speed", -2.4),
                org.bukkit.attribute.AttributeModifier.Operation.ADD_NUMBER, org.bukkit.inventory.EquipmentSlotGroup.MAINHAND));
        int dur = plugin.getConfig().getInt("sense.durability", 500);
        if (dur > 0 && meta instanceof Damageable dm) dm.setMaxDamage(dur);
        if (plugin.getConfig().getBoolean("sense.use-custom-model", true)) {
            meta.setItemModel(NamespacedKey.fromString("sensepack:" + plugin.getConfig().getString("sense.model", "sense")));
        }
        item.setItemMeta(meta);
        return item;
    }

    boolean isSense(ItemStack stack) {
        if (stack == null || stack.getType().isAir() || !stack.hasItemMeta()) return false;
        return stack.getItemMeta().getPersistentDataContainer().has(idKey, PersistentDataType.BYTE);
    }
}

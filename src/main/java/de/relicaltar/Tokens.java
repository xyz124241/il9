package de.relicaltar;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Token = unique item id used by recipes and limits:
 * "mc:MATERIAL", "mc:POTION|strong_healing", "mc:ENCHANTED_BOOK|sharpness:5", "aci:id", "relic:sense", "relic:altar".
 */
final class Tokens {
    static final String SENSE = "relic:sense";
    static final String ALTAR = "relic:altar";

    private final RelicAltarPlugin plugin;

    Tokens(RelicAltarPlugin plugin) {
        this.plugin = plugin;
    }

    String tokenOf(ItemStack st) {
        if (st == null || st.getType().isAir()) return null;
        if (plugin.sense().isSense(st)) return SENSE;
        if (plugin.altars().isAltarItem(st)) return ALTAR;
        String id = plugin.aci().idOf(st);
        if (id != null) return "aci:" + id;
        String base = "mc:" + st.getType().name();
        ItemMeta meta = st.getItemMeta();
        if (meta instanceof PotionMeta pm) {
            PotionType type = pm.getBasePotionType();
            if (type != null) return base + "|" + type.getKey().getKey();
        } else if (meta instanceof EnchantmentStorageMeta em && em.hasStoredEnchants()) {
            Map<String, Integer> sorted = new TreeMap<>();
            for (Map.Entry<Enchantment, Integer> en : em.getStoredEnchants().entrySet()) {
                sorted.put(en.getKey().getKey().getKey(), en.getValue());
            }
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, Integer> en : sorted.entrySet()) parts.add(en.getKey() + ":" + en.getValue());
            return base + "|" + String.join(",", parts);
        }
        return base;
    }

    private static String baseOf(String token) {
        String t = token.startsWith("mc:") ? token.substring(3) : token;
        int i = t.indexOf('|');
        return i < 0 ? t : t.substring(0, i);
    }

    private static String variantOf(String token) {
        int i = token.indexOf('|');
        return i < 0 ? "" : token.substring(i + 1);
    }

    ItemStack create(String token, int amount) {
        if (token == null) return new ItemStack(Material.AIR);
        int a = Math.max(1, amount);
        if (token.equals(SENSE)) return plugin.sense().create();
        if (token.equals(ALTAR)) return plugin.altars().createAltarItem(a);
        if (token.startsWith("aci:")) return plugin.aci().create(token.substring(4), a);
        Material m = Material.matchMaterial(baseOf(token));
        if (m == null || !m.isItem()) return Ui.button(Material.BARRIER, "&cInvalid: " + token);
        ItemStack st = new ItemStack(m, Math.min(a, m.getMaxStackSize()));
        String variant = variantOf(token);
        if (!variant.isEmpty()) {
            ItemMeta meta = st.getItemMeta();
            if (meta instanceof PotionMeta pm) {
                PotionType type = Registry.POTION.get(NamespacedKey.minecraft(variant));
                if (type != null) pm.setBasePotionType(type);
                st.setItemMeta(pm);
            } else if (meta instanceof EnchantmentStorageMeta em) {
                for (String part : variant.split(",")) {
                    String[] kv = part.split(":");
                    if (kv.length != 2) continue;
                    Enchantment ench = Registry.ENCHANTMENT.get(NamespacedKey.minecraft(kv[0]));
                    if (ench == null) continue;
                    try {
                        em.addStoredEnchant(ench, Integer.parseInt(kv[1]), true);
                    } catch (NumberFormatException ignored) { }
                }
                st.setItemMeta(em);
            }
        }
        return st;
    }

    String plainName(String token) {
        if (token == null) return "-";
        if (token.equals(SENSE)) return "Scythe";
        if (token.equals(ALTAR)) return "Altar";
        if (token.startsWith("aci:")) return plugin.aci().plainName(token.substring(4));
        String name = Ui.pretty(baseOf(token));
        String variant = variantOf(token);
        if (!variant.isEmpty()) name += " (" + Ui.pretty(variant.replace(':', '_').replace(",", " ")) + ")";
        return name;
    }

    boolean valid(String token) {
        if (token == null) return false;
        if (token.equals(SENSE) || token.equals(ALTAR)) return true;
        if (token.startsWith("aci:")) return plugin.aci().exists(token.substring(4));
        Material m = Material.matchMaterial(baseOf(token));
        return m != null && m.isItem();
    }

    /** true for tokens of custom items (ACI, scythe, altar). */
    static boolean isCustomToken(String token) {
        return token != null && !token.startsWith("mc:");
    }

    /** Custom item = scythe, altar, ACI or any item with its own data / item model. */
    boolean isCustom(ItemStack st) {
        if (st == null || st.getType().isAir()) return false;
        String t = tokenOf(st);
        if (t != null && !t.startsWith("mc:")) return true;
        ItemMeta meta = st.getItemMeta();
        if (meta == null) return false;
        return !meta.getPersistentDataContainer().isEmpty() || meta.hasItemModel();
    }

    List<String> customTokens() {
        List<String> out = new ArrayList<>();
        out.add(SENSE);
        out.add(ALTAR);
        for (String id : plugin.aci().ids()) out.add("aci:" + id);
        return out;
    }
}

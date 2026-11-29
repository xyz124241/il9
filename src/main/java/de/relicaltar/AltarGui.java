package de.relicaltar;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/** The altar GUI: 3x3 grid -> result. Compact 3-row layout, background comes from the resource pack. */
final class AltarGui implements InventoryHolder {

    static final int[] CRAFT = {2, 3, 4, 11, 12, 13, 20, 21, 22};
    static final int RESULT = 15;
    static final int INFO = 8;
    static final int SIZE = 27;

    private final RelicAltarPlugin plugin;
    private final AltarManager.Altar altar;
    private final Player player;
    private Inventory inv;

    AltarGui(RelicAltarPlugin plugin, AltarManager.Altar altar, Player player) {
        this.plugin = plugin;
        this.altar = altar;
        this.player = player;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inv;
    }

    static boolean isCraftSlot(int s) {
        for (int c : CRAFT) if (c == s) return true;
        return false;
    }

    /** With only-aci-ingredients on, vanilla items cannot be placed on the altar. */
    boolean allowed(ItemStack st) {
        if (st == null || st.getType().isAir()) return true;
        if (!plugin.getConfig().getBoolean("altar.only-aci-ingredients", true)) return true;
        return Tokens.isCustomToken(plugin.tokens().tokenOf(st));
    }

    private void denied() {
        player.sendActionBar(Ui.c("&cThis item cannot be used on the altar."));
        player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.6f, 0.7f);
    }

    void open() {
        Component title;
        if (plugin.getConfig().getBoolean("altar.gui-texture", true)) {
            title = Component.text("\uF808\uE000", NamedTextColor.WHITE).font(Key.key("relic", "altar"));
        } else {
            title = Component.text("Altar");
        }
        inv = Bukkit.createInventory(this, SIZE, title);
        ItemStack fill = Ui.filler();
        for (int i = 0; i < SIZE; i++) {
            if (!isCraftSlot(i)) inv.setItem(i, fill);
        }
        refresh();
        player.openInventory(inv);
        player.playSound(player.getLocation(), Sound.BLOCK_ENCHANTMENT_TABLE_USE, 0.8f, 0.8f);
    }

    private String[] cells() {
        String[] t = new String[9];
        for (int i = 0; i < 9; i++) t[i] = plugin.tokens().tokenOf(inv.getItem(CRAFT[i]));
        return t;
    }

    void refresh() {
        inv.setItem(INFO, Ui.filler());

        AltarManager.Recipe r = plugin.altars().match(cells());
        if (r == null) {
            inv.setItem(RESULT, Ui.filler());
            return;
        }
        int left = plugin.altars().left(r.result);
        if (left == 0) {
            inv.setItem(RESULT, Ui.button(Material.BARRIER, "&cSold out",
                    "&7" + plugin.tokens().plainName(r.result) + " cannot be", "&7crafted any more."));
            return;
        }
        if (altar.busy()) {
            inv.setItem(RESULT, Ui.button(Material.BARRIER, "&cAltar is busy", "&7Wait until the relic is finished."));
            return;
        }
        boolean mythic = plugin.altars().isMythic(r.result);
        ItemStack res = plugin.tokens().create(r.result, r.amount);
        res.setAmount(Math.max(1, Math.min(r.amount, res.getMaxStackSize())));
        ItemMeta meta = res.getItemMeta();
        List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
        lore.add(Component.empty());
        lore.add(Ui.c(mythic ? "&6&lMYTHIC &7- coordinates are announced!" : "&7Relic"));
        lore.add(Ui.c("&5&lClick to forge"));
        lore.add(Ui.c(left < 0 ? "&7Craft limit: &funlimited" : "&7Crafts left: &f" + left));
        lore.add(Ui.c("&8Floats over the altar for " + (plugin.altars().delayMillis(mythic) / 1000L) + "s, then drops."));
        meta.lore(lore);
        res.setItemMeta(meta);
        inv.setItem(RESULT, res);
    }

    void click(InventoryClickEvent e) {
        int raw = e.getRawSlot();
        boolean top = raw >= 0 && raw < SIZE;

        if (!top) {
            if (e.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
                e.setCancelled(true);
                return;
            }
            if (e.isShiftClick()) {
                e.setCancelled(true);
                ItemStack cur = e.getCurrentItem();
                if (cur == null || cur.getType().isAir()) return;
                if (!allowed(cur)) {
                    denied();
                    return;
                }
                for (int s : CRAFT) {
                    ItemStack in = inv.getItem(s);
                    if (in == null || in.getType().isAir()) {
                        ItemStack one = cur.clone();
                        one.setAmount(1);
                        inv.setItem(s, one);
                        cur.setAmount(cur.getAmount() - 1);
                        e.setCurrentItem(cur.getAmount() <= 0 ? null : cur);
                        break;
                    }
                }
                schedule();
            }
            return;
        }

        if (raw == INFO) {
            e.setCancelled(true);
            Bukkit.getScheduler().runTask(plugin.host(), () -> new RelicBookMenu(plugin, player).open());
            return;
        }
        if (raw == RESULT) {
            e.setCancelled(true);
            craft();
            return;
        }
        if (!isCraftSlot(raw)) {
            e.setCancelled(true);
            return;
        }
        ItemStack placing;
        if (e.getClick() == ClickType.NUMBER_KEY) placing = player.getInventory().getItem(e.getHotbarButton());
        else if (e.getClick() == ClickType.SWAP_OFFHAND) placing = player.getInventory().getItemInOffHand();
        else placing = e.getCursor();
        if (placing != null && !placing.getType().isAir() && !allowed(placing)) {
            e.setCancelled(true);
            denied();
            return;
        }
        schedule();
    }

    void schedule() {
        Bukkit.getScheduler().runTask(plugin.host(), this::refresh);
    }

    private void craft() {
        if (altar.busy()) {
            player.sendMessage(Ui.c("&8[&5Altar&8] &cThe altar is busy right now."));
            return;
        }
        AltarManager.Recipe r = plugin.altars().match(cells());
        if (r == null) return;
        if (plugin.altars().left(r.result) == 0) {
            player.sendMessage(Ui.c("&8[&5Altar&8] &cThis relic cannot be crafted any more."));
            return;
        }
        for (int s : CRAFT) {
            ItemStack in = inv.getItem(s);
            if (in == null || in.getType().isAir()) continue;
            if (in.getAmount() <= 1) inv.setItem(s, null);
            else {
                in.setAmount(in.getAmount() - 1);
                inv.setItem(s, in);
            }
        }
        plugin.altars().startCraft(altar, player, r);
        player.closeInventory();
    }

    /** Give all grid items back when the GUI closes. */
    void returnItems() {
        for (int s : CRAFT) {
            ItemStack in = inv.getItem(s);
            if (in == null || in.getType().isAir()) continue;
            inv.setItem(s, null);
            for (ItemStack rest : player.getInventory().addItem(in).values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
        }
    }
}

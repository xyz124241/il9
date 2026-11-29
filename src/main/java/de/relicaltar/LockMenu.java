package de.relicaltar;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Admin menu: search items, lock/unlock (always with confirmation). */
final class LockMenu extends Menu {

    private enum View { BROWSE, CONFIRM }

    private static final int PER_PAGE = 45;
    private static List<Material> ALL;

    private static List<Material> allItems() {
        if (ALL == null) {
            List<Material> list = new ArrayList<>();
            for (Material m : Material.values()) {
                if (!m.isLegacy() && m.isItem() && !m.isAir()) list.add(m);
            }
            list.sort(Comparator.comparing(Enum::name));
            ALL = list;
        }
        return ALL;
    }

    private final RelicAltarPlugin plugin;
    private final LockManager locks;
    private final Player player;

    private View view = View.BROWSE;
    private int page = 0;
    private boolean onlyLocked = false;
    private String search = "";
    private Material pending;
    private List<Material> shown = List.of();

    LockMenu(RelicAltarPlugin plugin, LockManager locks, Player player) {
        this.plugin = plugin;
        this.locks = locks;
        this.player = player;
    }

    void setSearch(String s) {
        this.search = s == null ? "" : s.trim();
        this.page = 0;
    }

    void open() {
        if (view == View.BROWSE) buildBrowse(); else buildConfirm();
        player.openInventory(inv);
    }

    private void buildBrowse() {
        inv = Bukkit.createInventory(this, 54, Component.text("Item Lock"));
        String q = search.toLowerCase(Locale.ROOT).replace(' ', '_');
        List<Material> list = new ArrayList<>();
        for (Material m : allItems()) {
            if (onlyLocked && !locks.isLocked(m)) continue;
            if (!q.isEmpty() && !m.name().toLowerCase(Locale.ROOT).contains(q)) continue;
            list.add(m);
        }
        shown = list;
        int pages = Math.max(1, (int) Math.ceil(list.size() / (double) PER_PAGE));
        page = Math.max(0, Math.min(page, pages - 1));

        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= list.size()) break;
            inv.setItem(i, icon(list.get(idx)));
        }
        inv.setItem(45, Ui.button(Material.ARROW, "&e<< Back"));
        inv.setItem(46, Ui.button(onlyLocked ? Material.RED_DYE : Material.LIME_DYE,
                onlyLocked ? "&cFilter: locked only" : "&aFilter: all items", "&7Click to toggle"));
        inv.setItem(47, Ui.button(Material.COMPASS, "&dMain menu"));
        inv.setItem(48, Ui.button(Material.BARRIER, "&cClose"));
        inv.setItem(49, Ui.button(Material.PAPER, "&fPage " + (page + 1) + " / " + pages,
                "&7" + list.size() + " Items", "&7Locked in total: &c" + locks.all().size()));
        inv.setItem(50, Ui.button(Material.OAK_SIGN, "&bSearch",
                search.isEmpty() ? "&7Click, then type a name in chat" : "&7Search: &f" + search,
                "&7Right-click: clear search"));
        inv.setItem(53, Ui.button(Material.ARROW, "&eNext >>"));
    }

    private ItemStack icon(Material m) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        if (meta == null) return it;
        boolean isLocked = locks.isLocked(m);
        meta.lore(Ui.lore(isLocked ? "&c&lLOCKED" : "&a&lAllowed",
                "&7Click to " + (isLocked ? "unlock" : "lock")));
        if (isLocked) meta.setEnchantmentGlintOverride(true);
        it.setItemMeta(meta);
        return it;
    }

    private void buildConfirm() {
        boolean isLocked = locks.isLocked(pending);
        inv = Bukkit.createInventory(this, 27, Component.text(isLocked ? "Confirm unlock" : "Confirm lock"));
        ItemStack show = new ItemStack(pending);
        ItemMeta sm = show.getItemMeta();
        if (sm != null) {
            sm.lore(Ui.lore(isLocked ? "&cCurrently: LOCKED" : "&aCurrently: allowed"));
            show.setItemMeta(sm);
        }
        inv.setItem(13, show);
        inv.setItem(11, Ui.button(Material.LIME_CONCRETE, isLocked ? "&aYES, unlock it" : "&cYES, lock it",
                isLocked ? new String[]{"&7The item can be dropped, found", "&7and crafted again."}
                         : new String[]{"&7Removed from mob drops, loot, vaults, spawners,", "&7trading and vanilla crafting.",
                                        "&7Altar/plugin recipes stay allowed.", "&7Custom items are never affected."}));
        inv.setItem(15, Ui.button(Material.RED_CONCRETE, "&7Cancel"));
    }

    @Override
    void click(InventoryClickEvent e) {
        if (e.getClickedInventory() != inv) return;
        int slot = e.getRawSlot();

        if (view == View.CONFIRM) {
            if (slot == 11) {
                boolean now = locks.toggle(pending);
                player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1f, 1f);
                player.sendMessage(Ui.c("&8[&bItemLock&8] &f" + pending.name() + (now ? " &cwas locked." : " &awas unlocked.")));
                view = View.BROWSE;
                open();
            } else if (slot == 15) {
                view = View.BROWSE;
                open();
            }
            return;
        }

        if (slot < PER_PAGE) {
            int idx = page * PER_PAGE + slot;
            if (idx < shown.size()) {
                pending = shown.get(idx);
                view = View.CONFIRM;
                open();
            }
            return;
        }
        switch (slot) {
            case 45 -> { page--; open(); }
            case 53 -> { page++; open(); }
            case 46 -> { onlyLocked = !onlyLocked; page = 0; open(); }
            case 47 -> new HubMenu(plugin, player).open();
            case 48 -> player.closeInventory();
            case 50 -> {
                if (e.isRightClick()) {
                    setSearch("");
                    open();
                } else {
                    player.closeInventory();
                    plugin.awaitSearch(player, this);
                    player.sendMessage(Ui.c("&8[&bItemLock&8] &7Type the item name in chat (e.g. &fender&7). &8'-' = clear search"));
                }
            }
            default -> { }
        }
    }
}

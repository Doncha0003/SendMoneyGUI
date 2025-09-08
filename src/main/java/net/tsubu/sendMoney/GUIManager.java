package net.tsubu.sendMoney;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.milkbowl.vault.economy.Economy;

import javax.swing.text.StyledEditorKit;
import java.util.*;

public class GUIManager implements Listener {

    private final SendMoneyPlugin plugin;
    private final Map<UUID, Integer> playerPages = new HashMap<>();
    private static final int ITEMS_PER_PAGE = 45; // 54 - 9 (navigation slots)

    public GUIManager(SendMoneyPlugin plugin) {
        this.plugin = plugin;
    }

    public void openGUI(Player player, int page) {
        List<Player> onlinePlayers = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.equals(player)) {
                onlinePlayers.add(p);
            }
        }

        int totalPages = (int) Math.ceil((double) onlinePlayers.size() / ITEMS_PER_PAGE);
        if (totalPages == 0) totalPages = 1;

        page = Math.max(0, Math.min(page, totalPages - 1));
        playerPages.put(player.getUniqueId(), page);

        Inventory gui = Bukkit.createInventory(null, 54,
                Component.text("送金 - ページ " + (page + 1) + "/" + totalPages)
                        .color(NamedTextColor.DARK_GREEN)
                        .decorate(TextDecoration.BOLD));

        int startIndex = page * ITEMS_PER_PAGE;
        int endIndex = Math.min(startIndex + ITEMS_PER_PAGE, onlinePlayers.size());

        for (int i = startIndex; i < endIndex; i++) {
            Player target = onlinePlayers.get(i);
            ItemStack head = createPlayerHead(target);
            gui.setItem(i - startIndex, head);
        }

        if (page > 0) {
            gui.setItem(45, createNavigationItem(Material.ARROW, "前のページ", NamedTextColor.YELLOW));
        }

        if (page < totalPages - 1) {
            gui.setItem(53, createNavigationItem(Material.ARROW, "次のページ", NamedTextColor.YELLOW));
        }

        gui.setItem(49, createNavigationItem(Material.BARRIER, "閉じる", NamedTextColor.RED));

        ItemStack playerSelfHead = createPlayerSelfHead(player);
        gui.setItem(48, playerSelfHead);

        player.openInventory(gui);
    }

    private ItemStack createPlayerHead(Player target) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();

        meta.setOwningPlayer(target);
        meta.displayName(Component.text(target.getName())
                .color(NamedTextColor.GREEN));

        List<Component> lore = Arrays.asList(
                Component.text(target.getName() + "クリック/タップして送金")
                        .color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Component.text("オンライン").color(NamedTextColor.GREEN).decorate(TextDecoration.BOLD)
        );
        meta.lore(lore);

        head.setItemMeta(meta);
        return head;
    }

    private ItemStack createPlayerSelfHead(Player player) {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();

        meta.setOwningPlayer(player);
        meta.displayName(Component.text(player.getName())
                .color(NamedTextColor.AQUA));

        Economy economy = SendMoneyPlugin.getEconomy();
        String balance = "N/A";
        if (economy != null) {
            balance = economy.format(economy.getBalance(player));
        }

        List<Component> lore = Arrays.asList(
                Component.text("所持金: " + balance)
                        .color(NamedTextColor.YELLOW).decorate(TextDecoration.BOLD)
        );
        meta.lore(lore);

        head.setItemMeta(meta);
        return head;
    }

    private ItemStack createNavigationItem(Material material, String name, NamedTextColor color) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.displayName(Component.text(name).color(color));
        });
        return item;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;

        Player player = (Player) event.getWhoClicked();

        Component titleComponent = player.getOpenInventory().title();
        if (titleComponent == null) return;
        String titleText = ((net.kyori.adventure.text.TextComponent) titleComponent).content();
        if (!titleText.startsWith("送金")) return;

        if (event.getClickedInventory().equals(player.getInventory()) &&
                (event.getClick().equals(ClickType.SHIFT_LEFT) || event.getClick().equals(ClickType.SHIFT_RIGHT))) {
            event.setCancelled(true);
            return;
        }
        if (event.getClickedInventory().equals(player.getOpenInventory().getTopInventory())) {
            event.setCancelled(true);

            ItemStack clickedItem = event.getCurrentItem();
            if (clickedItem == null || clickedItem.getType() == Material.AIR) return;

            int slot = event.getSlot();

            if (slot == 45) {
                int currentPage = playerPages.getOrDefault(player.getUniqueId(), 0);
                if (currentPage > 0) {
                    openGUI(player, currentPage - 1);
                }
            } else if (slot == 53) {
                int currentPage = playerPages.getOrDefault(player.getUniqueId(), 0);
                openGUI(player, currentPage + 1);
            } else if (slot == 49) {
                player.closeInventory();
            } else if (clickedItem.getType() == Material.PLAYER_HEAD && slot < 45) {
                SkullMeta meta = (SkullMeta) clickedItem.getItemMeta();
                if (meta != null && meta.getOwningPlayer() != null) {
                    String targetName = meta.getOwningPlayer().getName();
                    Player target = Bukkit.getPlayer(targetName);

                    if (target != null && target.isOnline()) {
                        player.closeInventory();
                        plugin.getChatManager().startPaymentProcess(player, target);
                    } else {
                        player.sendMessage(Component.text("プレイヤー " + targetName + " はオフラインです！").color(NamedTextColor.RED));
                    }
                }
            }
        }
    }
}
package com.thechesspeadoor.entity.army;

import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * v9 §60 intelligence levels of a white piece (1..5, default 1 = v8 behaviour) and the upgrade costs paid from the
 * player's inventory through the White King menu «Интеллект» page. Shared by server and client (the menu shows costs).
 */
public final class Intellect {
    private Intellect() {}

    public static final int MIN = 1, MAX = 5;

    public record Cost(Item item, int count) {}

    /** Cost of reaching {@code level} (2..5); empty for other levels. */
    public static List<Cost> costOf(int level) {
        return switch (level) {
            case 2 -> List.of(new Cost(Items.IRON_INGOT, 16), new Cost(Items.BOOK, 8));
            case 3 -> List.of(new Cost(Items.GOLD_INGOT, 8), new Cost(Items.DIAMOND, 4), new Cost(Items.BOOK, 16));
            case 4 -> List.of(new Cost(Items.DIAMOND, 8), new Cost(Items.EMERALD_BLOCK, 4), new Cost(Items.ENCHANTING_TABLE, 1));
            case 5 -> List.of(new Cost(Items.NETHERITE_INGOT, 2), new Cost(Items.NETHER_STAR, 1));
            default -> List.of();
        };
    }

    public static int count(Player p, Item item) {
        int n = 0;
        for (ItemStack s : p.getInventory().getNonEquipmentItems()) if (s.is(item)) n += s.getCount();
        return n;
    }

    /** Can {@code p} pay for {@code level}? Creative players always can. */
    public static boolean canPay(Player p, int level) {
        if (level < 2 || level > MAX) return false;
        if (p.getAbilities().instabuild) return true;
        for (Cost c : costOf(level)) if (count(p, c.item()) < c.count()) return false;
        return true;
    }

    /** Takes the cost of {@code level} from {@code p}'s inventory (nothing in creative). */
    public static boolean pay(Player p, int level) {
        if (!canPay(p, level)) return false;
        if (p.getAbilities().instabuild) return true;
        for (Cost c : costOf(level)) {
            int left = c.count();
            for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
                if (left <= 0) break;
                if (!s.is(c.item())) continue;
                int take = Math.min(left, s.getCount());
                s.shrink(take);
                left -= take;
            }
        }
        p.getInventory().setChanged();
        return true;
    }

    /** Night for the army: the realm's own clock in the Chess Realm, else the vanilla sky. */
    public static boolean isNight(Level level) {
        if (level instanceof ServerLevel sl && com.thechesspeadoor.world.ChessRealm.isRealm(sl)) {
            return com.thechesspeadoor.world.RealmClock.get(sl).phase() == com.thechesspeadoor.world.RealmClock.Phase.NIGHT;
        }
        return level.isDarkOutside();
    }
}

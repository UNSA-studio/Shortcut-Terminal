package unsa.st.com.system;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import java.util.HashSet;

/** Specialize a small fraction of new, unclaimed adult villagers. Never reroll a saved merchant. */
final class CodeTrader {
    static void spawn(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || event.loadedFromDisk() || !(event.getEntity() instanceof Villager v)
                || v.isBaby() || v.hasCustomName() || v.getVillagerXp()!=0
                || v.getVillagerData().getProfession()!=VillagerProfession.NONE
                || v.getPersistentData().getBoolean("STTraderRolled")) return;
        v.getPersistentData().putBoolean("STTraderRolled",true);
        if (v.getRandom().nextInt(8)!=0) return;
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.LIBRARIAN).setLevel(5));
        v.setVillagerXp(250);
        v.setCustomName(Component.translatable("stsystem.trader"));
        var trades=v.getOffers(); trades.clear();
        stock(trades,v.getRandom());
    }
    static void stock(MerchantOffers offers, net.minecraft.util.RandomSource random) {
        var selected=new HashSet<Integer>();
        for (int i=0;i<8;i++) {
            int n=random.nextInt(STSystem.SERVER_PART_COUNT);
            while (!selected.add(n)) n=(n+1)%STSystem.SERVER_PART_COUNT;
            var price=i<6 ? new ItemCost(Items.DIAMOND,8+random.nextInt(17)) : new ItemCost(Items.NETHERITE_INGOT,1+random.nextInt(3));
            offers.add(new MerchantOffer(price,new ItemStack(STSystem.SERVER_PARTS.get(n).get()),3,0,0.0f));
        }
    }
}

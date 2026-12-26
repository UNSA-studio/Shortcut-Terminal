package unsa.st.com.system;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import unsa.st.com.compute.*;
import unsa.st.com.registry.ModItems;
import static unsa.st.com.system.STSystem.*;

@GameTestHolder("shortcutterminal")
@PrefixGameTestTemplate(false)
public class SystemTests {
    private static final BlockPos POS = new BlockPos(4,1,4);
    @GameTest(template="empty")
    public static void numberedBuildAndClock(GameTestHelper h) {
        h.setBlock(POS, COMPILER.get());
        Station st = h.getBlockEntity(POS);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var menu = new StationMenu(1,player.getInventory(),st,COMPILE);
        for(int i=0;i<59;i++) st.storage.setItem(i,new ItemStack(PARTS.get(i).get()));
        h.assertFalse(st.busy(),"59 fragments must not compile");
        h.assertFalse(menu.getSlot(59).mayPlace(new ItemStack(PARTS.get(0).get())),"Duplicate part accepted");
        st.storage.setItem(59,new ItemStack(PARTS.get(59).get()));
        h.assertTrue(st.duration==21600 && st.busy() && !menu.getSlot(2).mayPickup(player),"Lock + six-hour clock");
        var regs=h.getLevel().registryAccess(); var saved=new CompoundTag(); st.saveAdditional(saved,regs);
        st.loadAdditional(saved,regs);
        st.finish(System.currentTimeMillis()+20000_000L);
        h.assertTrue(st.storage.getItem(60).isEmpty(),"Early compile");
        st.finish(System.currentTimeMillis()+21601_000L);
        h.assertTrue(st.storage.getItem(60).is(IMAGE.get()),"Missing compiled image after reload");
        for(int i=0;i<60;i++) h.assertTrue(st.storage.getItem(i).isEmpty(),"Unconsumed part");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void imageReuseAndBoot(GameTestHelper h) {
        h.setBlock(POS,FLASHER.get()); Station st=h.getBlockEntity(POS);
        var data=new ItemStack(IMAGE.get()); st.storage.setItem(0,data);
        for(int i=0;i<2;i++) {
            ItemStack panel=new ItemStack(ModItems.TERMINAL_PANEL.get());
            if (i==1) { ProcessorCapability.install(panel,2); HardwareSpec.installSsd(panel,64); HardwareSpec.installRam(panel,4096); }
            h.assertFalse(boots(panel),"Stock panel cannot boot the desktop");
            st.storage.setItem(1,panel);
            h.assertTrue(st.duration>=600 && st.duration<=900,"Flash duration");
            st.finish(System.currentTimeMillis()+901000L);
            var out=st.storage.removeItem(2,1);
            h.assertTrue(flashed(out) && boots(out)==(i==1),"Flash must survive hardware checks");
            h.assertTrue(st.storage.getItem(0).is(IMAGE.get()) && st.storage.getItem(1).isEmpty(),"Reusable data package");
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void rackPersistenceAndIsolation(GameTestHelper h) {
        h.setBlock(POS,RACK.get()); Station st=h.getBlockEntity(POS);
        var owner=h.makeMockPlayer(GameType.SURVIVAL); st.claim(owner);
        var data=ServerJobs.get(h.getLevel()); RackVM vm=data.find(st,true);
        vm.submit(0,"every 1; add 1; store 20; signal $; echo $",0);
        vm.submit(1,"every 1; add 1; echo $",0);
        vm.step(0); vm.step(5);
        h.assertTrue(vm.jobs[0].errors==1 && vm.jobs[1].cycles==1,"Failed task blocked another job");
        var regs=h.getLevel().registryAccess(); var nbt=data.save(new CompoundTag(),regs);
        RackVM restored=ServerJobs.load(nbt,regs).refresh(st);
        h.assertTrue(restored.jobs[0].pc==1 && restored.jobs[0].next==20,"Lost retry checkpoint");
        st.storage.setItem(0,new ItemStack(GPU.get())); st.storage.setItem(1,new ItemStack(GPU.get()));
        st.storage.setItem(4,new ItemStack(ModItems.RAM_MODULES.get(2).get()));
        st.storage.setItem(5,new ItemStack(ModItems.RAM_MODULES.get(2).get()));
        h.assertTrue(vm.ram==8 && vm.gpu==2 && vm.lanes()>1 && vm.ops()>2 && vm.cache()>20,"Hardware stacking");
        restored.gpu=vm.gpu; restored.ram=vm.ram; restored.step(20);
        h.assertTrue(restored.signal==1 && restored.jobs[0].cycles==1 && restored.jobs[0].memory[20]==1,"Retry replayed earlier side effects");
        restored.step(40);
        h.assertTrue(restored.signal==2,"Recurring task stopped");
        data.remove(st); h.assertTrue(data.refresh(st)==null,"Detached job survived removal");
        h.succeed();
    }
}
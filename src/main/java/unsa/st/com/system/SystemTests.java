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
        h.setBlock(POS,RACK.get()); Station st=h.getBlockEntity(POS); st.serverOS=true;
        var owner=h.makeMockPlayer(GameType.SURVIVAL); st.claim(owner);
        var data=ServerJobs.get(h.getLevel()); RackVM vm=data.find(st,true);
        vm.submit(0,"every 1; add 1; store 20; signal $; echo $",0);
        vm.submit(1,"every 1; add 1; echo $",0);
        vm.step(0); vm.step(50);
        h.assertTrue(vm.jobs[0].errors==1 && vm.jobs[1].cycles==1,"Failed task blocked another job");
        var regs=h.getLevel().registryAccess(); var nbt=data.save(new CompoundTag(),regs);
        RackVM restored=ServerJobs.load(nbt,regs).refresh(st);
        h.assertTrue(restored.jobs[0].pc==1 && restored.jobs[0].next==1000,"Lost retry checkpoint");
        st.storage.setItem(0,new ItemStack(GPU.get())); st.storage.setItem(1,new ItemStack(GPU.get()));
        st.storage.setItem(4,new ItemStack(ModItems.RAM_MODULES.get(2).get()));
        st.storage.setItem(5,new ItemStack(ModItems.RAM_MODULES.get(2).get()));
        h.assertTrue(vm.ram==8 && vm.gpu==2 && vm.lanes()>1 && vm.ops()>2 && vm.cache()>20,"Hardware stacking");
        restored.gpu=vm.gpu; restored.ram=vm.ram; restored.step(20000);
        h.assertTrue(restored.signal==1 && restored.jobs[0].cycles==1 && restored.jobs[0].memory[20]==1,"Retry replayed earlier side effects");
        restored.step(40000);
        h.assertTrue(restored.signal==2,"Recurring task stopped");
        data.remove(st); h.assertTrue(data.refresh(st)==null,"Detached job survived removal");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void rackWaitAndCheckpointValidation(GameTestHelper h) {
        h.setBlock(POS,RACK.get()); Station st=h.getBlockEntity(POS); st.serverOS=true;
        var data=new ServerJobs(); RackVM vm=data.find(st,true);
        vm.submit(0,"every 1; add 1; wait 2; add 10; echo $",0);
        vm.step(0);
        var regs=h.getLevel().registryAccess(); var saved=data.save(new CompoundTag(),regs);
        RackVM copy=ServerJobs.load(saved,regs).refresh(st);
        h.assertTrue(copy.jobs[0].pc==2 && copy.jobs[0].next==2000 && copy.jobs[0].value==1,"Wait checkpoint lost");
        copy.step(1999); h.assertTrue(copy.jobs[0].value==1,"Wait was skipped after reload");
        copy.step(2000);
        h.assertTrue(copy.jobs[0].value==11 && copy.jobs[0].cycles==1,"Reload replayed completed side effects");
        var checkpoint=saved.getList("Servers",10).getCompound(0).getCompound("Job0");
        for (int pc : new int[]{-1,64,Integer.MAX_VALUE}) {
            checkpoint.putInt("PC",pc);
            RackVM corrupt=ServerJobs.load(saved,regs).refresh(st);
            var job=corrupt.jobs[0]; long value=job.value;
            h.assertTrue(job.paused && job.last.equals("CHECKPOINT"),"Corrupt checkpoint was not quarantined");
            corrupt.step(1000000); h.assertTrue(job.value==value,"Corrupt task ran automatically");
            job.resume(1000000); corrupt.step(1000000);
            h.assertTrue(job.value==value && job.cycles==1,"Corrupt checkpoint replayed side effects");
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void rackRoundRobinSurvivesReload(GameTestHelper h) {
        h.setBlock(POS,RACK.get()); Station st=h.getBlockEntity(POS); st.serverOS=true;
        var data=new ServerJobs(); RackVM vm=data.find(st,true);
        vm.cooler=true;
        for (int i=0;i<RackVM.SLOTS;i++) vm.submit(i,"every 1; add 1; echo $",0);
        vm.step(0);
        var regs=h.getLevel().registryAccess();
        var loaded=ServerJobs.load(data.save(new CompoundTag(),regs),regs);
        RackVM copy=loaded.refresh(st);
        h.assertTrue(copy.cursor()==vm.cursor() && copy.cursor()==1,"Scheduler cursor was not saved");
        copy.cooler=true;
        for (long now=1000;now<=30000;now+=1000) copy.step(now);
        for (var job:copy.jobs) h.assertTrue(job.cycles>=copy.jobs[0].cycles && job.cycles>0,"Restart starved a task");
        RackVM fast=new RackVM(); fast.gpu=4; fast.ram=1024; fast.cooler=true;
        for (int i=0;i<RackVM.SLOTS;i++) fast.submit(i,"every 1; add 1; echo $",0);
        for (long now=0;now<=8000;now+=1000) fast.step(now);
        for (var job:fast.jobs) h.assertTrue(job.cycles>=copy.jobs[0].cycles,"GPU/RAM did not accelerate work");
        h.assertTrue(fast.cache()==2120 && fast.lanes()==16,"Hardware caps changed");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void rackReplacementIdentity(GameTestHelper h) {
        h.setBlock(POS,RACK.get()); Station st=h.getBlockEntity(POS); st.serverOS=true;
        var data=new ServerJobs(); data.find(st,true).submit(0,"every 1; add 1",0);
        var replacement=new Station(st.getBlockPos(),st.getBlockState()); replacement.serverOS=true;
        RackVM newer=data.find(replacement,true); newer.submit(0,"every 1; add 2",0);
        data.remove(st);
        h.assertTrue(data.refresh(replacement)==newer,"Stale machine removed replacement tasks");
        data.remove(replacement);
        h.assertTrue(data.refresh(replacement)==null,"Current machine tasks were not removed");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void serverBuildAndConversion(GameTestHelper h) {
        var c = new ServerCompiler();
        long now = 1000;
        long hour = 3600000;
        c.mode = CONVERT;
        for (int i=0; i<4; i++) c.convert.setItem(i,new ItemStack(IMAGE.get()));
        h.assertTrue(c.start(now) && c.duration==3600,"Four inputs must take one hour");
        c.step(now+hour-1);
        h.assertTrue(c.partsLeft()==0,"Conversion finished early");
        var regs=h.getLevel().registryAccess();
        var loaded=new ServerCompiler(); loaded.load(c.save(regs),regs); c=loaded;
        c.step(now+hour);
        h.assertTrue(c.partsLeft()==120,"Incomplete conversion output");
        for (int i=0; i<120; i++) {
            h.assertTrue(c.convert.removeItem(4,1).is(SERVER_PARTS.get(i).get()),"Unexpected converted package #"+(i+1));
            c.step(now+hour);
        }
        h.assertTrue(c.partsLeft()==0,"Unexpected extra converted package");
        for (int i=0; i<4; i++) h.assertTrue(c.convert.getItem(i).is(IMAGE.get()),"Conversion consumed an image");
        c.mode=SERVER_COMPILE;
        h.assertTrue(!c.start(now),"Server build accepted missing packages");
        for (int i=0; i<300; i++) {
            c.build.setItem(10,new ItemStack(SERVER_PARTS.get(i).get())); c.step(now);
        }
        h.assertTrue(c.collected()==300,"Distinct code stock incomplete");
        h.assertTrue(!c.accepts(SERVER_COMPILE,10,new ItemStack(SERVER_PARTS.getFirst().get())),"Accepted duplicate");
        for (int i=0; i<10; i++) c.build.setItem(i,new ItemStack(GPU.get()));
        h.assertTrue(c.start(now) && c.duration==5*3600,"Full GPU build time incorrect");
        c.step(now+5*hour-1); h.assertTrue(c.build.getItem(11).isEmpty(),"Build finished early");
        c.step(now+5*hour);
        h.assertTrue(c.build.getItem(11).is(SERVER_IMAGE.get()) && c.collected()==0,"Server build did not settle");
        for (int i=0; i<10; i++) h.assertTrue(c.build.getItem(i).is(GPU.get()),"Build consumed hardware");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void serverImageFlashReuse(GameTestHelper h) {
        h.setBlock(POS,FLASHER.get());
        Station st=h.getBlockEntity(POS);
        st.storage.setItem(0,new ItemStack(SERVER_IMAGE.get()));
        var terminal=new ItemStack(unsa.st.com.registry.ModItems.TERMINAL_PANEL.get());
        h.assertTrue(!st.mayFlash(1,terminal),"Accepted a terminal under a Server image");
        for (int i=0; i<2; i++) {
            st.storage.setItem(1,new ItemStack(RACK.get()));
            h.assertTrue(st.duration>=900 && st.duration<=1200,"Server flash duration");
            st.finish(System.currentTimeMillis()+1201000L);
            h.assertTrue(serverInstalled(st.storage.removeItem(2,1)),"Server image flag missing");
            h.assertTrue(st.storage.getItem(0).is(SERVER_IMAGE.get()),"Flashing consumed an SSDP");
        }
        h.succeed();
    }
    @GameTest(template="empty")
    public static void gridWarmupReloadAndFailover(GameTestHelper h) {
        var d=new ServerJobs(); var p=h.makeMockPlayer(GameType.SURVIVAL);
        Station a=new Station(POS,RACK.get().defaultBlockState()); a.claim(p); a.serverOS=true;
        Station b=new Station(POS.east(),RACK.get().defaultBlockState()); b.claim(p);
        var vm=d.find(a,true); vm.submit(0,"every 1; add 1",0);
        b.storage.setItem(0,new ItemStack(GPU.get())); b.storage.setItem(4,new ItemStack(ModItems.RAM_MODULES.get(2).get()));
        b.storage.setItem(8,new ItemStack(ModItems.SSD_MODULES.get(1).get()));
        long start=System.currentTimeMillis()+10000;
        d.observe(b,start);
        h.assertTrue(d.refresh(b)==null && vm.modules==1 && vm.ssd==0,"Unready member donated hardware");
        var reg=h.getLevel().registryAccess(); var reload=ServerJobs.load(d.save(new CompoundTag(),reg),reg);
        reload.observe(b,start+299999); h.assertTrue(!b.serverOS,"Early flash");
        reload.observe(b,start+300000); var shared=reload.refresh(b);
        h.assertTrue(b.serverOS && shared==reload.refresh(a) && shared.modules==2 && shared.ssd==64 && shared.gpu==1 && shared.ram==4,"Independent image or pool after warmup");
        reload.remove(a); h.assertTrue(shared==reload.refresh(b) && shared.count()==1 && shared.modules==1,"Bank lost during failover");
        reload.remove(b); h.assertTrue(reload.refresh(b)==null,"Ghost tasks"); h.succeed();
    }
    @GameTest(template="empty")
    public static void gridEnvelopeAndMerchant(GameTestHelper h) {
        var owner=java.util.UUID.randomUUID(); var grid=new RackGrid();
        for(int y=0;y<3;y++) for(int x=0;x<4;x++) grid.add(new RackGrid.Node(POS.offset(x,y,0),java.util.UUID.randomUUID(),owner,x==0&&y==0),1,p->false);
        grid.settle(POS,300001); h.assertTrue(grid.pool(grid.at(POS)).size()==12,"Invalid full grid");
        for(var p:java.util.List.of(POS.north(),POS.above(3),POS.east(4))) {
            var n=new RackGrid.Node(p,java.util.UUID.randomUUID(),owner,false); grid.add(n,1,q->false);
            h.assertTrue(!n.root.equals(POS),"Grid grew outside 4x3");
        }
        var other=new RackGrid.Node(POS.west(),java.util.UUID.randomUUID(),java.util.UUID.randomUUID(),false);
        grid.add(other,1,q->false); h.assertTrue(other.ready==0 && other.root.equals(other.pos),"Cross-owner join");
        var offers=new net.minecraft.world.item.trading.MerchantOffers(); CodeTrader.stock(offers,net.minecraft.util.RandomSource.create(42L));
        var ids=new java.util.HashSet<Integer>();
        for(var offer:offers) ids.add(ServerCompiler.number(offer.getResult()));
        h.assertTrue(ids.size()==8 && !ids.contains(-1),"Invalid trader inventory"); h.succeed();
    }

    @GameTest(template="empty")
    public static void scriptSandboxCheckpoint(GameTestHelper h) {
        var vm=new RackVM(); vm.gpu=4;
        vm.submit(0,"sh;echo before > note;wait 2;cat note",0); vm.step(0);
        var id=vm.jobs[0].sandbox.id();
        var restored=ServerJobs.decode(ServerJobs.encode(vm));
        h.assertTrue(restored.jobs[0].sandbox.id().equals(id) && restored.jobs[0].pc==2,"Lost UUID or program counter");
        restored.step(1999); h.assertTrue(restored.jobs[0].cycles==0,"Early resume");
        restored.step(2000);
        h.assertTrue(restored.jobs[0].paused && restored.jobs[0].cycles==1 && restored.jobs[0].last.equals("before\n"),"Lost file or repeated write");
        restored.submit(1,"ps1;Get-Content note",2000); restored.step(2000);
        h.assertTrue(restored.jobs[1].last.equals("No such virtual file"),"Cross-script file leak");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void scriptSandboxCorruptCheckpoint(GameTestHelper h) {
        var vm=new RackVM(); vm.submit(0,"cmd;echo safe",0);
        var tag=ServerJobs.encode(vm);
        var files=new net.minecraft.nbt.ListTag(); var malicious=new CompoundTag();
        malicious.putString("Path","/../../host"); malicious.putString("Content","fake"); files.add(malicious);
        tag.getCompound("Job0").getCompound("Sandbox").put("Files",files);
        var restored=ServerJobs.decode(tag);
        h.assertTrue(restored.jobs[0].paused && restored.jobs[0].last.equals("SANDBOX CHECKPOINT"),"Corrupt sandbox ran");
        h.assertTrue(restored.jobs[0].sandbox.files().isEmpty(),"Invalid path restored");
        restored.step(1000); h.assertTrue(restored.jobs[0].cycles==0,"Quarantined script ran");
        h.succeed();
    }

    @GameTest(template="empty")
    public static void thermalTripPersistsAndRequiresColdBoot(GameTestHelper h) {
        var vm=new RackVM(); vm.gpu=1;
        vm.heat=RackVM.HEAT_LIMIT-100;
        vm.submit(0,"every 1; add 1; signal 10",0);
        for (long t=0;t<=2000;t+=1000) vm.step(t);
        h.assertTrue(vm.tripped && !vm.controllerDamaged && vm.signal==0,"Thermal trip did not cut power");
        var rebooted=ServerJobs.decode(ServerJobs.encode(vm));
        var job=rebooted.jobs[0];
        long cycles=job.cycles;
        rebooted.step(5);
        h.assertTrue(job.cycles==cycles && !rebooted.startColdBoot(5),"Hot or damaged rack restarted");
        var fastFail=new RackVM(); fastFail.heat=RackVM.HEAT_LIMIT-40; fastFail.gpu=42;
        fastFail.submit(0,"every 1; add 1",0); fastFail.step(0);
        h.assertTrue(fastFail.tripped && fastFail.controllerDamaged,"High power trip did not damage controller");
        rebooted.cooler=true;
        for (long t=10;t<=4_000_000;t+=50) rebooted.step(t);
        h.assertTrue(!rebooted.powered() && rebooted.heat==0 && !rebooted.startColdBoot(4_000_000),"Cooling cleared the latch or damage");
        rebooted.controllerDamaged=false;
        h.assertTrue(rebooted.startColdBoot(4_000_000),"Repaired rack cannot cold boot");
        long end=4_000_000+RackVM.SELF_TEST_MS;
        var restored=ServerJobs.decode(ServerJobs.encode(rebooted));
        h.assertTrue(!restored.startColdBoot(4_000_001),"Duplicate cold boot accepted");
        restored.step(end-1);
        h.assertTrue(!restored.powered() && restored.jobs[0].cycles==cycles,"POST completed early");
        restored.step(end);
        h.assertTrue(restored.powered() && restored.jobs[0].cycles==cycles+1,"POST did not resume checkpoint");
        h.succeed();
    }
    @GameTest(template="empty")
    public static void installedHeatsinkHandlesSustainedLoad(GameTestHelper h) {
        var vm=new RackVM(); vm.cooler=true; vm.gpu=48;
        for (int i=0;i<RackVM.SLOTS;i++) vm.submit(i,"every 1; add 1",0);
        for (long now=0;now<=16000;now+=1000) vm.step(now);
        h.assertTrue(vm.powered() && vm.heat<=48*RackVM.SLOTS && vm.jobs[0].cycles>0,"Cooled rack tripped");
        h.succeed();
    }
}

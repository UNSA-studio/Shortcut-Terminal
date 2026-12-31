package unsa.st.com.system;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Only accepts instructions for the sender's currently open, authorized rack. */
public record RackPacket(int menu, int slot, int action, String text) implements CustomPacketPayload {
    private static final Type<RackPacket> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(STSystem.ID, "rack_job"));
    private static final StreamCodec<FriendlyByteBuf,RackPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RackPacket::menu, ByteBufCodecs.VAR_INT, RackPacket::slot,
            ByteBufCodecs.VAR_INT, RackPacket::action, ByteBufCodecs.stringUtf8(4096), RackPacket::text, RackPacket::new);
    public static final int STATUS=0, LOAD=1, DEPLOY=2, PAUSE=3, RESUME=4, RESET=5, DELETE=6, INVALID=7, COOLER=8, REPAIR=9, COLD_BOOT=10;
    @Override public Type<RackPacket> type() { return TYPE; }
    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playBidirectional(TYPE, CODEC, RackPacket::handle);
    }
    private void handle(IPayloadContext ctx) {
        if (ctx.flow().isClientbound()) { unsa.st.com.client.StationScreen.update(this); return; }
        if (!(ctx.player() instanceof ServerPlayer p) || !(p.containerMenu instanceof StationMenu m)
                || m.kind != STSystem.SERVER || m.containerId != menu || !m.stillValid(p) || slot < 0 || slot >= RackVM.SLOTS
                || action < STATUS || action > COLD_BOOT || action == INVALID || text.length() > RackVM.MAX_SOURCE) return;
        var data=ServerJobs.get(p.serverLevel());
        long wall=System.currentTimeMillis();
        var node=data.observe(m.station,wall);
        if (!node.active()) {
            String message=node.ready==0 ? "Server OS required: SSDP" : "Linking: "+((node.ready-wall+999)/1000)+"s";
            ctx.reply(new RackPacket(menu,slot,action==DEPLOY ? INVALID : STATUS,message+"\n\n"));
            return;
        }
        var vm=data.find(m.station,action==DEPLOY || action==COOLER);
        if (vm==null) { vm=new RackVM(); data.grid.pool(node).apply(vm); }
        long now = p.serverLevel().getGameTime();
        var job = vm.jobs[slot];
        int response = action;
        try {
            String operation = null;
            if (action == COOLER) {
                if (vm.cooler) operation = "Heatsink already installed";
                else if (consume(p, unsa.st.com.registry.ModItems.SERVER_HEATSINK.get())) { vm.cooler=true; operation="Heatsink installed"; }
                else operation="Requires a server heatsink";
            } else if (action == REPAIR) {
                if (!vm.controllerDamaged) operation="No controller damage";
                else if (vm.heat > RackVM.MAX_RESTART_HEAT) operation="Wait for the rack to cool down";
                else if (consume(p, unsa.st.com.registry.ModItems.ADVANCED_CIRCUIT.get())) { vm.controllerDamaged=false; operation="Controller replaced; cold boot required"; }
                else operation="Requires an advanced circuit";
            } else if (action == COLD_BOOT) {
                operation = vm.startColdBoot(wall) ? "Cold boot started: 10-minute self-test" : vm.thermalStatus(wall);
            }
            if (operation != null) {
                data.forgetEmpty(m.station);
                data.setDirty();
                ctx.reply(new RackPacket(menu,slot,STATUS,vm.thermalStatus(wall)+"\n"+operation+"\n"));
                return;
            }
            if (action == DEPLOY) vm.submit(slot, text, now);
            else if (job != null) switch (action) {
                case PAUSE -> job.paused = true;
                case RESUME -> job.resume(now);
                case RESET -> job.restart(now);
                case DELETE -> vm.jobs[slot] = null;
            }
            if (action >= DEPLOY) data.setDirty();
        } catch (IllegalArgumentException bad) { response = INVALID; }
        job = vm.jobs[slot];
        String stats = vm.thermalStatus(wall)+" | "+vm.modules+"×  G:"+vm.gpu+" R:"+vm.ram+"G S:"+vm.ssd+"G  "+vm.count()+"/16  ×"+vm.lanes()+" OPS "+vm.ops()+" MEM "+vm.cache();
        String state = !vm.powered() ? vm.thermalStatus(wall) : job == null ? "—" : (job.paused ? "II" : job.errors>0 ? "!"+job.errors : ">")+"  #"+job.cycles+"  L"+(job.pc+2)+"   "+Math.max(0,(job.next-now+19)/20)+"s   "+job.last.replace("\n"," ").replace("\r"," ");
        if (vm.count()==0 && (action==DELETE || action==DEPLOY)) data.forgetEmpty(m.station);
        ctx.reply(new RackPacket(menu,slot,response,stats+"\n"+state+"\n"+(job==null || action!=LOAD ? "" : job.source)));
    }
    private static boolean consume(ServerPlayer p, net.minecraft.world.item.Item item) {
        var inv=p.getInventory();
        for (int i=0;i<36;i++) {
            var stack=inv.getItem(i);
            if (!stack.is(item)) continue;
            if (!p.isCreative()) { stack.shrink(1); inv.setChanged(); }
            return true;
        }
        return false;
    }
}

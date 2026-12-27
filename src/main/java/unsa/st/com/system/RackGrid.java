package unsa.st.com.system;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;

/** Topology uses snapshots only. No ServerLevel, getChunk or implicit ticket here. */
final class RackGrid {
    static final long WARMUP = 300_000L;
    static final class Node {
        final BlockPos pos;
        final UUID id, owner;
        BlockPos root;
        boolean installed;
        long ready;
        int gpu, ram, ssd;
        Node(BlockPos pos, UUID id, UUID owner, boolean installed) {
            this.pos = pos.immutable(); this.root = this.pos; this.id = id; this.owner = owner; this.installed = installed;
        }
        boolean active() { return installed && ready == 0; }
    }
    record Pool(BlockPos root, UUID id, UUID owner, int size, int gpu, int ram, int ssd) {
        void apply(RackVM vm) { vm.gpu = gpu; vm.ram = ram; vm.ssd = ssd; vm.modules = size; }
    }
    private final Map<BlockPos, Node> nodes = new HashMap<>();
    private final Map<BlockPos, Set<BlockPos>> groups = new HashMap<>();
    Node at(BlockPos pos) { return nodes.get(pos); }
    private void link(Node node, BlockPos root) {
        node.root = root;
        groups.computeIfAbsent(root, p -> new LinkedHashSet<>()).add(node.pos);
    }
    static boolean fits(Collection<BlockPos> positions) {
        if (positions.isEmpty() || positions.size() > 12) return false;
        int minX=Integer.MAX_VALUE,minY=minX,minZ=minX,maxX=Integer.MIN_VALUE,maxY=maxX,maxZ=maxX;
        for (var p:positions) {
            minX=Math.min(minX,p.getX()); minY=Math.min(minY,p.getY()); minZ=Math.min(minZ,p.getZ());
            maxX=Math.max(maxX,p.getX()); maxY=Math.max(maxY,p.getY()); maxZ=Math.max(maxZ,p.getZ());
        }
        return maxY-minY < 3 && maxX-minX < 4 && maxZ-minZ < 4 && (maxX==minX || maxZ==minZ);
    }
    // Installed standalone machines that already run jobs retain their independent task bank.
    void add(Node n, long now, java.util.function.Predicate<BlockPos> hasTasks) {
        if (nodes.putIfAbsent(n.pos,n) != null) throw new IllegalArgumentException("duplicate rack position");
        link(n,n.pos);
        if (n.owner == null) return;
        for (Direction d:Direction.values()) {
            Node neighbor = nodes.get(n.pos.relative(d));
            if (neighbor == null || !n.owner.equals(neighbor.owner) || n.root.equals(neighbor.root)) continue;
            Node a=nodes.get(n.root), b=nodes.get(neighbor.root);
            var all=new LinkedHashSet<>(groups.get(a.pos)); all.addAll(groups.get(b.pos));
            if (!fits(all) || hasTasks.test(a.pos) && hasTasks.test(b.pos)) continue;
            Node keep = hasTasks.test(a.pos) ? a : hasTasks.test(b.pos) ? b : b.active() ? b : a.active() ? a : b;
            Node join = keep==a ? b : a;
            for (BlockPos p:groups.remove(join.pos)) {
                Node child=nodes.get(p);
                if (keep.active()) child.ready=now+WARMUP;
                link(child,keep.pos);
            }
        }
    }
    boolean settle(BlockPos root,long now) {
        boolean changed=false;
        for (BlockPos pos:groups.getOrDefault(root,Set.of())) {
            Node n=nodes.get(pos);
            if (n.ready!=0 && now>=n.ready) { n.installed=true; n.ready=0; changed=true; }
        }
        return changed;
    }
    Pool pool(Node n) {
        Node leader=nodes.get(n.root);
        int count=0,g=0,r=0,s=0;
        for (BlockPos p:groups.get(leader.pos)) {
            Node member=nodes.get(p);
            if (!member.active()) continue;
            count++; g+=member.gpu; r+=member.ram; s+=member.ssd;
        }
        return new Pool(leader.pos,leader.id,leader.owner,count,g,r,s);
    }
    /** Repartition after a bridge is removed. Return at most one successor for the task bank. */
    Node remove(Node old, long now) {
        settle(old.root,now);
        var pending=groups.remove(old.root); pending.remove(old.pos); nodes.remove(old.pos);
        Node successor=null;
        while (!pending.isEmpty()) {
            var part=new ArrayList<Node>();
            var queue=new ArrayDeque<BlockPos>();
            var first=pending.contains(old.root) ? old.root : pending.iterator().next();
            pending.remove(first); queue.add(first);
            while (!queue.isEmpty()) {
                var p=queue.remove(); part.add(nodes.get(p));
                for (var d:Direction.values()) if (pending.remove(p.relative(d))) queue.add(p.relative(d));
            }
            Node lead=part.stream().filter(Node::active).findFirst().orElse(part.getFirst());
            for (var member:part) {
                if (!lead.active() && !member.installed) member.ready=0;
                link(member,lead.pos);
            }
            if (successor==null && lead.active()) successor=lead;
        }
        return successor;
    }
    ListTag save() {
        var out=new ListTag();
        for (Node n:nodes.values()) {
            var t=new CompoundTag(); t.putLong("P",n.pos.asLong()); t.putLong("Root",n.root.asLong());
            t.putUUID("Id",n.id); if (n.owner!=null) t.putUUID("Owner",n.owner);
            t.putBoolean("OS",n.installed); t.putLong("Warm",n.ready);
            t.putInt("G",n.gpu); t.putInt("R",n.ram); t.putInt("S",n.ssd); out.add(t);
        }
        return out;
    }
    void load(ListTag list) {
        for (Tag tag:list) {
            CompoundTag t=(CompoundTag)tag;
            if (!t.hasUUID("Id")) continue;
            Node n=new Node(BlockPos.of(t.getLong("P")),t.getUUID("Id"),t.hasUUID("Owner")?t.getUUID("Owner"):null,t.getBoolean("OS"));
            n.root=BlockPos.of(t.getLong("Root")); n.ready=Math.max(0,t.getLong("Warm"));
            n.gpu=Math.clamp(t.getInt("G"),0,4); n.ram=Math.clamp(t.getInt("R"),0,1024); n.ssd=Math.clamp(t.getInt("S"),0,65536);
            nodes.put(n.pos,n);
        }
        for (Node n:nodes.values()) {
            Node root=nodes.get(n.root);
            if (root==null || !root.pos.equals(root.root) || !Objects.equals(root.owner,n.owner)) { n.root=n.pos; n.ready=0; }
            link(n,n.root);
        }
    }
}

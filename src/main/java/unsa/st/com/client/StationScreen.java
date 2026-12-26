package unsa.st.com.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import unsa.st.com.system.*;
import static unsa.st.com.system.RackPacket.*;
import static unsa.st.com.system.STSystem.*;

public final class StationScreen extends MachineScreen<StationMenu> {
    private int slot, poll, confirm;
    private String stats = "", state = "";
    private boolean invalid, updatingProgram;
    private EditBox program;
    private final String[] drafts = new String[RackVM.SLOTS];
    public StationScreen(StationMenu menu, Inventory inv, Component title) { super(menu,inv,title,240,222,128); }
    @Override protected void init() {
        super.init();
        if (menu.kind != SERVER) return;
        program = addRenderableWidget(new EditBox(font,leftPos+10,topPos+65,220,17,Component.translatable("stsystem.script")));
        program.setMaxLength(RackVM.MAX_SOURCE);
        program.setResponder(value -> { if (!updatingProgram) drafts[slot] = value; });
        program.setHint(Component.literal("every 5; add 1; echo $"));
        button("<",10,44,18,() -> select(-1)); button(">",53,44,18,() -> select(1));
        button("stsystem.run",74,44,48,() -> send(DEPLOY));
        button("stsystem.pause",125,44,34,() -> send(PAUSE));
        button("stsystem.go",162,44,34,() -> send(RESUME));
        button("stsystem.reset",199,44,31,() -> send(RESET));
        button("stsystem.delete",10,113,50,() -> { if (confirm>0) { send(DELETE); confirm=0; } else confirm=60; });
        button("stsystem.reload",62,113,50,() -> { drafts[slot]=null; showProgram(""); send(LOAD); });
        button("stsystem.import",114,113,116,this::importScript);
        select(0);
    }
    private void importScript() {
        String path = program.getValue().strip();
        String content = ClientVirtualFileSystem.readFile(minecraft.player.getUUID().toString(), "/", path);
        if (content == null || content.length()>RackVM.MAX_SOURCE) { invalid=true; return; }
        program.setValue(content.replaceAll("[\\r\\n]+", ";")); invalid=false;
    }
    private void button(String key,int x,int y,int w,Runnable action) {
        var label = key.startsWith("stsystem") ? Component.translatable(key) : Component.literal(key);
        addRenderableWidget(Button.builder(label, b -> action.run()).bounds(leftPos+x,topPos+y,w,16).build());
    }
    private void showProgram(String value) {
        updatingProgram=true;
        try { program.setValue(value); } finally { updatingProgram=false; }
    }
    private void select(int delta) {
        slot = Math.floorMod(slot+delta,RackVM.SLOTS); confirm=0; invalid=false; state="";
        showProgram(drafts[slot] == null ? "" : drafts[slot]); send(LOAD);
    }
    private void send(int action) {
        if (action != STATUS) invalid=false;
        PacketDistributor.sendToServer(new RackPacket(menu.containerId,slot,action,action==DEPLOY ? program.getValue() : ""));
    }
    public static void update(RackPacket p) {
        if (!(Minecraft.getInstance().screen instanceof StationScreen s) || s.menu.containerId!=p.menu() || s.slot!=p.slot() || s.program==null) return;
        String[] lines = p.text().split("\n",3); if (lines.length!=3) return;
        s.stats=lines[0]; s.state=lines[1];
        if (p.action()==INVALID) s.invalid=true;
        if (p.action()==DELETE) { s.drafts[s.slot]=null; s.showProgram(""); }
        if (p.action()==LOAD && s.drafts[s.slot]==null) s.showProgram(lines[2].replaceAll("[\\r\\n]+", ";"));
    }
    @Override public void containerTick() {
        super.containerTick();
        if (menu.kind==SERVER && ++poll%20==0) send(STATUS);
        if (confirm>0) confirm--;
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (program!=null && program.isFocused() && key!=256) { program.keyPressed(key,scan,mods); return true; }
        return super.keyPressed(key,scan,mods);
    }
    @Override protected String emptySlotKey(int i) {
        if (i<0 || i>=menu.inputs) return null;
        if (menu.kind==COMPILE) return PARTS.get(i).get().getDescriptionId();
        if (menu.kind==FLASH) return i==0 ? IMAGE.get().getDescriptionId() : "item.shortcutterminal.terminal_panel";
        return i<4 ? "item.shortcutterminal.gpu" : "stsystem.ram";
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        frame(g,menu.inputs);
        int x=leftPos, y=topPos;
        if (menu.kind==COMPILE) {
            int count=0;
            for (int i=0;i<60;i++) {
                var cell=menu.getSlot(i);
                if (cell.hasItem()) count++;
                else g.drawCenteredString(font,String.format(Locale.ROOT,"%02d",i+1),x+cell.x+8,y+cell.y+4,0xFF8194A9);
            }
            g.drawCenteredString(font,count+"/60",x+214,y+43,0xFF83E1CA);
        }
        if (menu.kind==FLASH) {
            g.renderItem(IMAGE.get().getDefaultInstance(), x+44,y+27);
            g.renderItem(unsa.st.com.registry.ModItems.TERMINAL_PANEL.get().getDefaultInstance(), x+111,y+27);
            g.drawString(font,"+",x+82,y+54,0xFF8DDEC8); g.drawString(font,">",x+149,y+54,0xFF8DDEC8);
            g.drawCenteredString(font,Component.translatable("stsystem.reuse"),x+120,y+85,0xFFBED4EE);
        }
        if (menu.kind==SERVER) {
            g.drawString(font,"GPU",x+12,y+26,0xFF88CCFF); g.drawString(font,"RAM",x+125,y+26,0xFF88CCFF);
            g.drawCenteredString(font,Integer.toString(slot+1),x+40,y+48,0xFFCCFFFF);
            text(g,Component.literal(stats),x+10,y+87,221,0xFF9FC7DD);
            text(g,confirm>0 ? Component.translatable("stsystem.confirm") : invalid ? Component.translatable("stsystem.invalid") : Component.literal(state),x+10,y+100,221,invalid || confirm>0 ? 0xFFFFAC8D : 0xFF7BE4C6);
        } else if (menu.duration()>0) {
            int t=menu.seconds();
            g.fill(x+1,y+1,x+239,y+4,0xFF263E55);
            g.fill(x+1,y+1,x+1+(menu.duration()-t)*238/menu.duration(),y+4,0xFF70EEC6);
            g.drawString(font,String.format(Locale.ROOT,"%02d:%02d:%02d",t/3600,t/60%60,t%60),x+171,y+8,0xFF80F5D4,false);
        } else if (menu.kind==FLASH || menu.kind==COMPILE) {
            g.drawString(font,menu.getSlot(menu.inputs).hasItem() ? Component.translatable("stsystem.done") : Component.literal(menu.kind==FLASH ? "10–15 min" : "6 h"),x+171,y+8,0xFF9CD1FF,false);
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) { text(g,title,10,8,156,0xFFE3F1FF); }
}
package unsa.st.com.client;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import unsa.st.com.compute.*;
import unsa.st.com.gui.TerminalScreen;

/** The desktop shares the exact same player VFS as the original STOS terminal. */
public final class DesktopScreen extends Screen {
    private final ItemStack panel;
    private int app, start, left, top, w, h, rows;
    private String path="/", file, notice="";
    private List<String> files=List.of();
    private EditBox name;
    private MultiLineEditBox text;
    private boolean dirty;
    public DesktopScreen(ItemStack panel) { super(Component.literal("STSystem")); this.panel=panel.copy(); }
    public ItemStack hardwarePanel() { return panel; }
    private String owner() { return minecraft.player.getUUID().toString(); }
    private Component tr(String key) { return resolveLabel("stsystem."+key); }
    private void button(String label,int x,int y,int size,Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,size,18).build());
    }
    private void switchApp(int dest) {
        if (dirty) { notice=tr("unsaved").getString(); return; }
        file=null; notice="";
        if (dest==3) {
            minecraft.setScreen(new TerminalScreen(panel) {
                @Override public void onClose() { minecraft.setScreen(DesktopScreen.this); }
            }); return;
        }
        app=dest; rebuildWidgets();
    }
    @Override protected void init() {
        w=Math.min(400,width-24); h=Math.min(224,height-64); left=(width-w)/2; top=(height-32-h)/2+5;
        rows=Math.max(1,(h-88)/16);
        if (app==0) return;
        button("×",left+w-25,top+5,19,()->switchApp(0));
        if (app!=1) return;
        if (file==null) {
            var list=ClientVirtualFileSystem.listDirectory(owner(),path);
            files=list==null ? List.of() : list;
            start=Math.min(start,Math.max(0,files.size()-rows));
            button("..",left+8,top+28,25,()->{ path=ClientVirtualFileSystem.normalizePath(path,".."); start=0; rebuildWidgets(); });
            button("<",left+w-57,top+28,22,()->{ start=Math.max(0,start-rows); rebuildWidgets(); });
            button(">",left+w-32,top+28,22,()->{ start=Math.min(start+rows,Math.max(0,files.size()-rows)); rebuildWidgets(); });
            name=addRenderableWidget(new EditBox(font,left+11,top+h-29,w-142,18,tr("filename")));
            name.setHint(tr("filename")); name.setMaxLength(64);
            button(tr("new").getString(),left+w-126,top+h-29,54,()->create(false));
            button(tr("mkdir").getString(),left+w-68,top+h-29,60,()->create(true));
        } else {
            String source=ClientVirtualFileSystem.readFile(owner(),path,file);
            boolean readOnly=source==null || source.length()>1024 || source.contains("§");
            if (!readOnly) {
                String content=dirty && text!=null ? text.getValue() : source;
                text=addRenderableWidget(new MultiLineEditBox(font,left+12,top+49,w-24,Math.max(30,h-91),tr("script"),tr("script")));
                text.setCharacterLimit(1024); text.setValue(content); text.setValueListener(s->dirty=true);
                button(tr("save").getString(),left+w-80,top+h-29,70,()->{
                    if (ClientVirtualFileSystem.writeFile(owner(),path,file,text.getValue())) { dirty=false; notice=tr("saved").getString(); }
                    else notice=tr("full").getString();
                });
            } else text=null;
            button(tr("back").getString(),left+11,top+h-29,76,()->{dirty=false; switchApp(1);});
        }
    }
    private void create(boolean folder) {
        String n=name.getValue().strip();
        if (n.isBlank() || n.equals(".") || n.equals("..") || n.contains("/") || n.contains("\\")) {notice=tr("badname").getString();return;}
        boolean ok=folder ? ClientVirtualFileSystem.createDirectory(owner(),path,n) : ClientVirtualFileSystem.createFile(owner(),path,n);
        if (ok) {notice=""; if (!folder) file=n; rebuildWidgets();} else notice=tr("badname").getString();
    }
    private static void surface(GuiGraphics g,int x,int y,int w,int h,int c) {
        g.fill(x+3,y,x+w-3,y+1,c); g.fill(x+1,y+1,x+w-1,y+3,c); g.fill(x,y+3,x+w,y+h-3,c);
        g.fill(x+1,y+h-3,x+w-1,y+h-1,c); g.fill(x+3,y+h-1,x+w-3,y+h,c);
    }
    private int dock(int index) { return width/2-78+index*40; }
    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        g.fillGradient(0,0,width,height,0xFF102644,0xFF527892);
        for (int x=0;x<width;x+=2) {
            int y=(int)(height*.65+height*.1*Math.sin(x*.014));
            g.fillGradient(x,y,x+2,height,0x754CBCCB,0x113C4A71);
        }
        g.drawString(font,"STSystem",12,9,0xFFE9F7FF,false);
        g.drawString(font,LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")),width-44,9,0xFFD6F6FF,false);
        if (app==0) {
            g.drawCenteredString(font,minecraft.player.getName(),width/2,height/2-15,0xFFFFFFFF);
            g.drawCenteredString(font,tr("welcome"),width/2,height/2,0xFFABDAEC);
        } else {
            surface(g,left+2,top+4,w,h,0x50122031); surface(g,left,top,w,h,0xDF122338);
            g.drawString(font,tr(app==1?"files":"about"),left+12,top+10,0xFFF3FAFF,false);
            if (app==2) {
                int mb=HardwareSpec.getRamMb(panel), gb=HardwareSpec.getSsdGb(panel);
                String[] info={"STSystem   /   STOS L"+ProcessorCapability.getInstalledLevel(panel),"RAM    "+HardwareSpec.formatRam(mb),"SSD    "+HardwareSpec.formatSsd(gb),"VFS    "+ClientVirtualFileSystem.totalChars(owner())+" / "+HardwareSpec.storageQuotaChars(gb),tr("min").getString()};
                for (int i=0;i<info.length;i++) g.drawString(font,info[i],left+17,top+43+19*i,0xFFADE7E8,false);
            } else if (file==null) {
                g.drawString(font,font.plainSubstrByWidth(path,w-105),left+40,top+33,0xFF9BDCEB,false);
                for (int i=0;i<rows && start+i<files.size();i++) {
                    int y=top+51+i*16; String n=files.get(start+i);
                    if (mx>left+8 && mx<left+w-8 && my>=y && my<y+16) surface(g,left+8,y,w-16,16,0x605F8FAF);
                    g.drawString(font,font.plainSubstrByWidth((n.endsWith("/")?">  ":"   ")+n,w-36),left+16,y+4,n.endsWith("/")?0xFFFFD394:0xFFD8E6F1,false);
                }
            } else {
                g.drawString(font,font.plainSubstrByWidth(path+"  "+file,w-25),left+12,top+32,0xFFABDADD,false);
                if (text==null) {
                    String value=ClientVirtualFileSystem.readFile(owner(),path,file);
                    g.drawString(font,tr("readonly"),left+12,top+h-42,0xFFFFDA9A,false);
                    g.enableScissor(left+10,top+50,left+w-10,top+h-35);
                    if (value!=null) g.drawWordWrap(font,Component.literal(value.substring(0,Math.min(1200,value.length()))),left+12,top+50,w-28,0xFFE3F3FF);
                    g.disableScissor();
                }
            }
        }
        if (!notice.isEmpty()) g.drawCenteredString(font,notice,width/2,top-11,0xFFFFDA9A);
        surface(g,width/2-85,height-32,170,27,0xCE0F2037);
        String[] labels={"home","files","about","terminal"};
        for (int i=0;i<4;i++) {
            int x=dock(i); boolean hover=mx>=x && mx<x+38 && my>=height-30 && my<height-6;
            if (app==i || hover) surface(g,x,height-29,38,21,hover?0x805CA4C8:0x704981AB);
            g.drawCenteredString(font,tr(labels[i]),x+19,height-23,0xFFF2FAFF);
        }
        super.render(g,mx,my,partial);
    }
    @Override public boolean mouseClicked(double x,double y,int b) {
        if (b==0 && y>=height-30 && y<height-6) for (int i=0;i<4;i++) if (x>=dock(i) && x<dock(i)+38) { switchApp(i); return true; }
        if (b==0 && app==1 && file==null && x>left+8 && x<left+w-8 && y>=top+51 && y<top+51+rows*16) {
            int id=start+(int)((y-top-51)/16);
            if (id<files.size()) {
                String n=files.get(id); notice="";
                if (n.endsWith("/")) {path=ClientVirtualFileSystem.normalizePath(path,n);start=0;} else file=n;
                rebuildWidgets(); return true;
            }
        }
        return super.mouseClicked(x,y,b);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float p) {}
    @Override public void onClose() { if (app!=0) switchApp(0); else super.onClose(); }
    @Override public boolean isPauseScreen() { return false; }
    private Component resolveLabel(String key) {
        var player = minecraft == null ? null : minecraft.player;
        return unsa.st.com.system.STLanguage.label(player == null ? null : player.getUUID(), key);
    }
}

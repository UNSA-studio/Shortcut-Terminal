#!/usr/bin/env python3
"""Exercise the production restricted script engine with JDK 21, without Minecraft."""
from pathlib import Path
import subprocess
import tempfile
ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/main/java/unsa/st/com/system"
CHECK = r'''
package unsa.st.com.system;
public final class SandboxCheck {
    static int checks;
    static void ok(boolean value,String message) { checks++; if (!value) throw new AssertionError(message); }
    static String run(ScriptSandbox.State s,String c) { return ScriptSandbox.execute(s,c); }
    static void denied(ScriptSandbox.State s,String c) { ok(run(s,c).equals(ScriptSandbox.DENIED),"Not denied: "+c); }
    public static void main(String[] args) {
        var a=new ScriptSandbox.State(); var b=new ScriptSandbox.State();
        ok(!a.id().equals(b.id()),"Script UUID collision");
        ok(run(a,"echo 'hello; world' > note").isEmpty(),"Write");
        ok(run(a,"cat note").equals("hello; world\n"),"Read");
        ok(run(b,"cat note").equals("No such virtual file"),"Cross-script leak");
        run(a,"echo next >> note");
        ok(run(a,"type note").equals("hello; world\nnext\n"),"Append");
        run(a,"Set-Content ps '中文内容'");
        run(a,"Add-Content ps done");
        ok(run(a,"Get-Content ps").equals("中文内容\ndone\n"),"PowerShell subset");
        ok(run(a,"dir").equals("note\nps"),"Stable listing");
        run(a,"cd work"); run(a,"echo private > inside");
        ok(run(a,"pwd").equals("/work"),"CWD");
        ok(run(a,"cat ../note").startsWith("hello"),"In-root navigation");
        for (String command:new String[]{"cat ../../escape","cat /etc/passwd","cat /proc/self/environ","cat /sdcard/test","cat C:/Windows/win.ini","cat //host/test","curl https://example.invalid","bash -c id","powershell Invoke-Expression","echo x | sh","echo x && echo y","echo $(id)","echo %PATH%","cat < note","echo x > /host/file","cat /data/data/x","cat ../root/key"}) denied(a,command);
        ok(run(a,"cat /work/inside").equals("private\n"),"Denied requests mutated files");
        var saved=new ScriptSandbox.State(a.id());
        for (var e:a.files().entrySet()) ok(saved.restoreFile(e.getKey(),e.getValue()),"Restore file");
        saved.restoreCwd(a.cwd());
        ok(saved.id().equals(a.id()) && saved.files().equals(a.files()) && saved.cwd().equals(a.cwd()),"State snapshot round-trip");
        ok(!saved.restoreFile("/../escape","bad"),"Unsafe checkpoint path");
        ok(!saved.restoreFile("/etc/passwd","bad"),"Host checkpoint path");
        ok(!saved.restoreFile("relative","bad"),"Relative checkpoint path");
        var quota=new ScriptSandbox.State();
        for (int i=0;i<4;i++) ok(quota.restoreFile("/f"+i,"x".repeat(4096)),"Quota legal write");
        ok(!quota.restoreFile("/overflow","x"),"Total quota");
        ok(!quota.restoreFile("/f0","x".repeat(4097)),"Per-file quota");
        ok(quota.files().get("/f0").length()==4096,"Failed write destroyed original");
        var count=new ScriptSandbox.State();
        for (int i=0;i<64;i++) ok(count.restoreFile("/f"+i,""),"File slots");
        ok(!count.restoreFile("/f64",""),"File count limit");
        for (String lang:new String[]{"sh","ps1","cmd"}) {
            RackVM vm=new RackVM(); vm.gpu=4;
            String text=lang+"\n# comment\necho 'a;b' > note\nwait 2\ncat note";
            vm.submit(0,text,0); vm.step(0);
            var job=vm.jobs[0];
            ok(job.pc==2 && job.next==2000,"Wait checkpoint "+lang);
            vm.step(1999); ok(job.cycles==0,"Wait ran early");
            vm.step(2000); ok(job.paused && job.cycles==1 && job.last.equals("a;b\n"),"One-shot completion "+lang);
            vm.step(1000); ok(job.cycles==1,"One-shot repeated");
            var id=job.sandbox.id(); job.restart(1000); vm.step(1000);
            ok(job.sandbox.id().equals(id),"Restart lost namespace");
        }
        RackVM recurring=new RackVM(); recurring.gpu=4;
        recurring.submit(0,"sh;every 1;echo x >> log;cat log",0);
        recurring.step(0); recurring.step(2000);
        ok(recurring.jobs[0].cycles==2 && recurring.jobs[0].last.equals("x\nx\n"),"Explicit recurrence");
        recurring.submit(1,"cmd;@echo off;type /etc/passwd",0); recurring.step(2000);
        ok(recurring.jobs[1].last.equals(ScriptSandbox.DENIED),"Denial text in VM");
        var previous=recurring.jobs[0];
        for (String bad:new String[]{"sh;echo 'unterminated","ps1;every 0;echo nope","cmd;","every 1;sandbox cat note"}) {
            boolean invalid=false; try { recurring.submit(0,bad,0); } catch (IllegalArgumentException expected) { invalid=true; }
            ok(invalid && recurring.jobs[0]==previous,"Invalid deployment atomicity");
        }
        ok(ScriptSandbox.wrap("RUN.PS1","Write-Output hi").startsWith("ps1\n"),"Extension import");
        ok(ScriptSandbox.wrap("native.st","every 1;echo hi").equals("every 1;echo hi"),"Native import changed");
        System.out.println("PASS "+checks+" sandbox assertions: UUID isolation, quotas, dialects, traversal, checkpoints and scheduling");
    }
}
'''
def main():
    with tempfile.TemporaryDirectory(prefix="st-sandbox-tests-") as temp:
        check=Path(temp)/"SandboxCheck.java"
        check.write_text(CHECK, encoding="utf-8")
        subprocess.run(["javac","--release","21","-encoding","UTF-8","-d",temp,str(SOURCE/"RackVM.java"),str(SOURCE/"ScriptSandbox.java"),str(check)],check=True)
        subprocess.run(["java","-cp",temp,"unsa.st.com.system.SandboxCheck"],check=True)
if __name__=="__main__":
    main()

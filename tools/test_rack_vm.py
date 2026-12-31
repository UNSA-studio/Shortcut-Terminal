#!/usr/bin/env python3
"""Compile and exercise the production RackVM without Minecraft or Gradle (JDK 21+)."""
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "src/main/java/unsa/st/com/system/RackVM.java"
CHECK = r'''
package unsa.st.com.system;
public final class RackCheck {
    static void ok(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    static void invalid(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Invalid program accepted");
    }
    public static void main(String[] args) {
        RackVM vm = new RackVM();
        vm.submit(0,"every 1; add 1; store 20; signal $; echo $",0);
        vm.submit(1,"every 1; add 1; echo $",0);
        vm.step(0); vm.step(50);
        ok(vm.jobs[0].pc==1 && vm.jobs[0].value==1 && vm.jobs[0].next==2000,"Retry checkpoint");
        ok(vm.jobs[1].cycles==1,"Failure blocked another task");
        vm.gpu=2; vm.ram=8; vm.step(2000);
        ok(vm.jobs[0].cycles==1 && vm.jobs[0].value==1 && vm.jobs[0].memory[20]==1 && vm.signal==1,"Retry replayed side effects");
        vm.step(4000);
        ok(vm.jobs[0].value==2 && vm.signal==2,"Recurring task stopped");
        System.out.println("PASS independent retry, cache expansion, redstone and recurrence");

        RackVM.Job original=vm.jobs[0];
        for (String bad : new String[]{"", "every 0; add 1", "every 86401; add 1", "every 1; host rm", "every 1; div nope", "every 1; load -1", "every 1; signal 16", "every 1; wait 0", "every 1; echo "+"x".repeat(91), "every 1; add 1;".repeat(100)}) {
            invalid(() -> vm.submit(0,bad,0));
            ok(vm.jobs[0]==original,"Invalid update replaced running task");
        }
        invalid(() -> vm.submit(-1,"every 1; add 1",0));
        invalid(() -> vm.submit(16,"every 1; add 1",0));
        original.paused=true;
        long before=original.value; vm.step(100);
        ok(original.value==before,"Paused task ran");
        original.resume(100000); vm.step(100000);
        ok(original.value==before+1,"Resume failed");
        System.out.println("PASS input limits, atomic deployment and pause/resume");

        RackVM waiting = new RackVM();
        waiting.submit(0,"every 1\n  \nadd 1\nwait 2\nadd 10\necho $",0);
        waiting.step(0);
        RackVM.Job job=waiting.jobs[0];
        ok(job.pc==2 && job.next==2000 && job.value==1,"Wait checkpoint");
        waiting.step(1999);
        ok(job.pc==2 && job.value==1,"Wait ignored");
        waiting.step(2000);
        ok(job.value==11 && job.cycles==1 && job.last.equals("11"),"Wait repeated earlier instructions");
        for (int pc : new int[]{-1,65,Integer.MAX_VALUE,Integer.MIN_VALUE}) {
            job.paused=false; before=job.value;
            ok(!job.restoreCheckpoint(pc) && job.paused && job.last.equals("CHECKPOINT"),"Invalid checkpoint was not quarantined");
            waiting.step(1000);
            ok(job.value==before,"Quarantined job ran");
            job.resume(1000); waiting.step(1000);
            ok(job.value==before,"Corrupt checkpoint replayed side effects");
        }
        ok(job.restoreCheckpoint(0),"Valid first instruction rejected");
        waiting.restoreCursor(-1);
        ok(waiting.cursor()==15,"Invalid scheduler cursor");
        System.out.println("PASS multi-line input, wait and fail-safe checkpoint validation");

        RackVM slow=new RackVM(), fast=new RackVM();
        fast.gpu=4; fast.ram=1024; fast.cooler=true;
        for (int i=0;i<RackVM.SLOTS;i++) {
            slow.submit(i,"every 1; add 1; echo $",0);
            fast.submit(i,"every 1; add 1; echo $",0);
        }
        for (long now=0;now<160_000;now+=1000) { slow.step(now); fast.step(now); }
        for (int i=0;i<RackVM.SLOTS;i++) {
            ok(slow.jobs[i].cycles==slow.jobs[0].cycles && slow.jobs[i].cycles>0,"Basic task starved");
            ok(fast.jobs[i].cycles==fast.jobs[0].cycles && fast.jobs[i].cycles>slow.jobs[i].cycles,"Hardware did not accelerate tasks");
        }
        ok(fast.cache()==2120 && fast.lanes()==16,"Hardware caps");
        System.out.println("PASS fair rotation: basic="+slow.jobs[0].cycles+", accelerated="+fast.jobs[0].cycles+", cache="+fast.cache());
    }
}
'''


def main():
    if not shutil.which("javac") or not shutil.which("java"):
        raise SystemExit("JDK 21+ is required")
    with tempfile.TemporaryDirectory(prefix="st-rack-tests-") as temp:
        dest = Path(temp)
        check = dest / "RackCheck.java"
        check.write_text(CHECK, encoding="utf-8")
        subprocess.run(["javac", "--release", "21", "-encoding", "UTF-8", "-d", temp, str(SOURCE), str(SOURCE.with_name("ScriptSandbox.java")), str(check)], check=True)
        subprocess.run(["java", "-cp", temp, "unsa.st.com.system.RackCheck"], check=True)


if __name__ == "__main__":
    main()

package app.bean.focus;
import android.view.accessibility.AccessibilityNodeInfo;

/** Observed ON -> missed OFF event -> next shared scan, using real reader/actions. */
public class BlockerGuardLockTest {
 private static final String PKG="com.sec.android.app.sbrowser";
 private static int checks;
 private static void ok(boolean b){checks++;if(!b)throw new AssertionError("case "+checks);}
 private static boolean observed(BlockerGuard.LockState lock,AccessibilityNodeInfo root,String id){
  BrowserInspector.Result r=BrowserInspector.read(root,PKG,false);
  boolean protect=lock.observe(id,PKG,r.blockerSwitch);
  if(protect&&r.blockerSwitch==BlockerGuard.OFF)BlockerGuard.restore(root);
  return protect;
 }
 public static void main(String[] args){
  int before=AccessibilityNodeInfo.handles;
  AccessibilityNodeInfo own=BlockerGuardTest.row("집중콩",false),toggle=own.getChild(1);
  AccessibilityNodeInfo root=BlockerGuardTest.page(BlockerGuardTest.row("AdGuard",true),own);
  BlockerGuard.LockState lock=new BlockerGuard.LockState();BrowserScanPolicy budget=new BrowserScanPolicy();
  // First OFF stays off and can be enabled manually while locked.
  ok(!observed(lock,root,"lock-a"));ok(!toggle.isChecked());ok(toggle.clicks()==0);
  toggle.checked(true);budget.scanned(0,PKG,1);ok(observed(lock,root,"lock-a"));
  // OFF occurs in the old 400ms blind spot and inside the 900ms BACK cooldown.
  toggle.checked(false);ok(budget.delay(100,PKG,1)==400);
  int scans=0;
  for(int now=100;now<=500;now++)for(int origin=0;origin<2;origin++)if(budget.delay(now,PKG,1)==0){
   budget.scanned(now,PKG,1);scans++;ok(observed(lock,root,"lock-a"));
  }
  ok(scans==1);ok(toggle.isChecked());ok(toggle.clicks()==1);
  // Leaving the screen or an incomplete tree does not erase the observed ON.
  ok(!lock.observe("lock-a",PKG,BlockerGuard.NONE));toggle.checked(false);
  ok(observed(lock,root,"lock-a"));ok(toggle.isChecked());ok(toggle.clicks()==2);
  // Action rejection stays protected and is retried, never accepted as initial OFF.
  toggle.checked(false).actionAccepted(false);ok(observed(lock,root,"lock-a"));ok(!toggle.isChecked());
  toggle.actionAccepted(true);ok(observed(lock,root,"lock-a"));ok(toggle.isChecked());
  // Beta is independent, and changing/ending the lock clears the sticky observation.
  ok(!lock.observe("lock-a","com.sec.android.app.sbrowser.beta",BlockerGuard.OFF));
  toggle.checked(false);ok(!observed(lock,root,"lock-b"));ok(!toggle.isChecked());
  ok(!lock.observe("lock-b","com.android.chrome",BlockerGuard.ON));
  ok(lock.observe("lock-b",PKG,BlockerGuard.ON));lock.scope("");ok(!observed(lock,root,"lock-b"));
  // Revalidate immediately before clicking: an already restored switch must not flip off.
  toggle.refreshedChecked(true);int clicks=toggle.clicks();ok(BlockerGuard.restore(root));ok(toggle.isChecked());ok(toggle.clicks()==clicks);
  toggle.checked(false).refreshable(false);ok(!BlockerGuard.restore(root));ok(toggle.clicks()==clicks);
  toggle.refreshable(true).refreshedChecked(false);ok(BlockerGuard.restore(root));ok(toggle.isChecked());
  root.recycle();toggle.recycle();ok(AccessibilityNodeInfo.handles==before);
  System.out.println("Samsung blocker lock timeline: "+checks+" checks passed (synthetic nodes/time, not a device test)");
 }
}

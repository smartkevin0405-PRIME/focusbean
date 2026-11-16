package app.bean.focus;
import android.view.accessibility.AccessibilityNodeInfo;

/** Synthetic timeline exercising the actual scheduler, node reader and block policy together. */
public class BrowserNavigationTest {
 private static final String PKG="com.sec.android.app.sbrowser";
 private static int checks;
 private static void ok(boolean value){checks++;if(!value)throw new AssertionError("case "+checks);}
 private static void add(AccessibilityNodeInfo parent,AccessibilityNodeInfo child){parent.child(child);child.recycle();}
 private static AccessibilityNodeInfo page(String url,boolean player,boolean marker){
  AccessibilityNodeInfo root=new AccessibilityNodeInfo().pkg(PKG);
  add(root,new AccessibilityNodeInfo().id(PKG+":id/location_bar_edit_text").text("m.youtube.com"));
  AccessibilityNodeInfo web=new AccessibilityNodeInfo().cls("android.webkit.WebView").bounds(0,100,700,1400);
  web.getExtras().putCharSequence("url",url);
  if(player){
   String[] labels={"좋아요","댓글","공유"};
   for(int i=0;i<3;i++)add(web,new AccessibilityNodeInfo().cls("android.widget.Button").description(labels[i]).bounds(590,800+i*140,690,890+i*140));
   add(web,new AccessibilityNodeInfo().text("구독").bounds(330,1130,470,1220));
   if(marker)add(web,new AccessibilityNodeInfo().id("shorts-player").bounds(0,150,700,1300));
  }
  add(root,web);return root;
 }
 private static BrowserInspector.Result scan(BrowserScanPolicy policy,long now,AccessibilityNodeInfo root){
  ok(policy.delay(now,PKG,1)==0);
  policy.scanned(now,PKG,1);
  BrowserInspector.Result r=BrowserInspector.read(root,PKG,policy.allowPlayer(now),policy.navigating(now));
  if(r.playerChecked)policy.playerScanned(now);
  return r;
 }
 private static boolean block(BrowserInspector.Result r){return BlockPolicy.browserShorts(r.url,r.editing,r.playerShorts,r.confirmedHome());}
 // Chromium-shaped: no document "url" extra; Samsung Internet shows only the host and
 // hides the toolbar while the page scrolls.
 private static AccessibilityNodeInfo chromium(boolean toolbar,boolean player){
  AccessibilityNodeInfo root=new AccessibilityNodeInfo().pkg(PKG);
  add(root,new AccessibilityNodeInfo().id(PKG+":id/location_bar_edit_text").text("m.youtube.com").visible(toolbar));
  AccessibilityNodeInfo web=new AccessibilityNodeInfo().cls("android.webkit.WebView").bounds(0,100,700,1400);web.getExtras().putCharSequence("AccessibilityNodeInfo.chromeRole","rootWebArea");
  if(player){String[] labels={"좋아요","댓글","공유"};for(int i=0;i<3;i++)add(web,new AccessibilityNodeInfo().cls("android.widget.Button").description(labels[i]).bounds(590,800+i*140,690,890+i*140));add(web,new AccessibilityNodeInfo().text("구독").bounds(330,1130,470,1220));add(web,BrowserHiddenAddressTest.link("https://m.youtube.com/@creator",20,1130,60,1220));}
  add(root,web);return root;
 }
 private static BrowserInspector.Result scanHost(BrowserScanPolicy policy,long now,int window,AccessibilityNodeInfo root){
  ok(policy.delay(now,PKG,window)==0);policy.scanned(now,PKG,window);
  BrowserInspector.Result r=BrowserInspector.read(root,PKG,policy.allowPlayer(now),policy.navigating(now),policy.host());
  if(r.playerChecked)policy.playerScanned(now);policy.rememberHost(r.hostEvidence());root.recycle();return r;
 }
 public static void main(String[] args){
  BrowserScanPolicy p=new BrowserScanPolicy();
  AccessibilityNodeInfo root=page("https://m.youtube.com",false,false);
  ok(!block(scan(p,0,root)));root.recycle();p.navigation(100,PKG,1);
  // A 450ms click confirmation waits for the slot used by the home scan.
  ok(p.delay(450,PKG,1)==50);
  root=page("https://m.youtube.com",false,false);ok(!block(scan(p,500,root)));root.recycle();
  // Late player construction after the first check is caught by a bounded retry.
  root=page("https://m.youtube.com",true,false);BrowserInspector.Result r=scan(p,1000,root);
  ok(r.playerChecked);ok(block(r));root.recycle();p.endNavigation();ok(p.retryDelay(1000,PKG,1)==-1);
  // A provider-cached home URL is overridden only with current player ID + actions.
  p.reset();p.navigation(0,PKG,1);root=page("https://m.youtube.com/",true,true);
  r=scan(p,450,root);ok(block(r));ok(!r.confirmedHome());root.recycle();p.endNavigation();
  // After BACK, fresh ordinary content must not inherit the prior block decision.
  root=page("https://m.youtube.com/watch?v=lesson",false,false);
  r=BrowserInspector.read(root,PKG,true,true);ok(!block(r));root.recycle();
  // A cancelled link / normal page remains allowed even during the retry burst.
  p.reset();p.navigation(0,PKG,1);
  for(long now=450;now<3000;now+=500){root=page("https://m.youtube.com/watch?v=lesson",true,false);r=scan(p,now,root);ok(!block(r));root.recycle();}
  ok(p.retryDelay(3001,PKG,1)==-1);
  // Address editing suppresses even a genuine current Shorts URL/player.
  p.reset();p.navigation(0,PKG,1);root=page("https://m.youtube.com/shorts/test",true,true);
  AccessibilityNodeInfo editor=root.getChild(0);editor.editing();editor.recycle();
  r=scan(p,450,root);ok(r.editing);ok(!block(r));ok(!r.playerChecked);root.recycle();
  // Switching window clears old navigation scope. No scan result is cached.
  p.navigation(1000,PKG,1);p.scanned(1001,PKG,2);ok(!p.navigating(1001));
  ok(!BlockPolicy.sameWindow(PKG,1,PKG,2));ok(!BlockPolicy.sameWindow(PKG,1,"other.app",1));
  p.reset();ok(!p.navigating(1002));ok(AccessibilityNodeInfo.handles==0);
  // Handoff item 2: a click event without a window ID keeps the burst for the real window,
  // and fresh links on the hidden-toolbar Shorts page re-establish YouTube context.
  BrowserScanPolicy q=new BrowserScanPolicy();
  r=scanHost(q,0,4,chromium(true,false));ok(!block(r));ok(q.host()==1);
  q.navigation(100,PKG,-1);ok(q.navigating(600));
  r=scanHost(q,600,4,chromium(false,true));ok(q.navigating(600));ok(r.addressHidden());ok(r.playerChecked);ok(block(r));
  // Handoff item 1: a briefly missing root during the burst is retried, not abandoned.
  q.reset();r=scanHost(q,0,4,chromium(true,false));q.navigation(100,PKG,4);
  long wait=q.missingRootDelay(450,PKG,4);ok(wait==150);r=scanHost(q,450+wait,4,chromium(false,true));ok(block(r));
  ok(q.missingRootDelay(3200,PKG,4)==-1);
  // A new window starts with an unknown host: hidden toolbar + layout alone never blocks.
  root=BrowserHiddenAddressTest.browser(BrowserHiddenAddressTest.shorts(null),null,false);
  r=scanHost(q,4000,5,root);ok(r.playerChecked);ok(!block(r));
  // Normal page with hidden toolbar in a YouTube window stays allowed.
  q.reset();scanHost(q,0,4,chromium(true,false));r=scanHost(q,6000,4,chromium(false,false));ok(r.playerChecked);ok(!block(r));
  // Regression: another site -> YouTube in the SAME window, with no readable toolbar.
  q.reset();root=BrowserHiddenAddressTest.browser(BrowserHiddenAddressTest.watch(),"example.org/news",true);
  r=scanHost(q,0,4,root);ok(q.host()==-1);ok(!r.playerChecked);
  // Scroll/playback alone keeps the negative memory and does not repeatedly walk pages.
  r=scanHost(q,500,4,chromium(false,true));ok(q.host()==-1);ok(!r.playerChecked);
  q.navigation(600,PKG,4);ok(q.host()==0);r=scanHost(q,1000,4,chromium(false,true));ok(r.playerChecked);ok(q.host()==1);ok(block(r));
  // Tab selection with window ID -1 behaves identically; old positive memory also
  // cannot make a different site's linkless portrait layout into YouTube.
  q.navigation(1100,PKG,-1);root=BrowserHiddenAddressTest.browser(BrowserHiddenAddressTest.shorts(null),null,false);
  r=scanHost(q,1500,4,root);ok(r.playerChecked);ok(q.host()==0);ok(!block(r));
  // Fresh YouTube evidence in an ordinary watch/home page still leaves it usable.
  root=BrowserHiddenAddressTest.browser(BrowserHiddenAddressTest.watch(),null,false);r=scanHost(q,2000,4,root);ok(q.host()==1);ok(!block(r));
  q.navigation(2100,PKG,4);r=scanHost(q,2500,4,chromium(false,false));ok(q.host()==0);ok(!block(r));
  ok(AccessibilityNodeInfo.handles==0);
  System.out.println("Browser navigation timeline: "+checks+" checks passed (synthetic nodes/time, not a device test)");
 }
}

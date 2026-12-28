package app.bean.focus;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;
/** Where the hidden page is and which view is the address bar, on Samsung-Browser-30-shaped trees. */
public class HiddenPageAreaTest {
 static int n;static void ok(boolean b,String message){n++;if(!b)throw new AssertionError(message);}
 static final String PKG="com.sec.android.app.sbrowser";static final int W=1080,H=2340;
 static AccessibilityNodeInfo node(String id,String text,int l,int t,int r,int b){AccessibilityNodeInfo x=new AccessibilityNodeInfo().cls("android.widget.ImageButton").bounds(l,t,r,b);if(id!=null)x.id(PKG+":id/"+id);if(text!=null)x.text(text);return x;}
 static void add(AccessibilityNodeInfo p,AccessibilityNodeInfo c){p.child(c);c.recycle();}
 /** @param under the page view reaches under both toolbars; @param low the address bar is at the bottom */
 static AccessibilityNodeInfo browser(String id,String text,boolean under,boolean low){
  AccessibilityNodeInfo root=new AccessibilityNodeInfo().pkg(PKG).cls("android.widget.FrameLayout").bounds(0,0,W,H);
  int bar=low?2040:100,tools=2200;
  add(root,new AccessibilityNodeInfo().cls("android.view.View").bounds(0,under?0:low?100:260,W,under?H:low?2040:tools));
  add(root,node(null,null,20,bar+30,120,bar+130));add(root,node(id,text,140,bar+20,900,bar+140).clickable(true));add(root,node(null,null,920,bar+30,1040,bar+130));
  for(int i=0;i<5;i++)add(root,node(null,null,i*216,tools,i*216+216,H).clickable(true));
  return root;
 }
 static Rect page(AccessibilityNodeInfo root){BrowserInspector.Result r=BrowserInspector.read(root,PKG,true,false,0);root.recycle();return r.page;}
 static void is(Rect r,int l,int t,int right,int b,String message){ok(r.left==l&&r.top==t&&r.right==right&&r.bottom==b,message+": "+r.left+","+r.top+","+r.right+","+r.bottom);}
 public static void main(String[] a){
  int before=AccessibilityNodeInfo.handles;BrowserInspector.probeIntervalNanos=Long.MAX_VALUE;
  is(page(browser("location_bar_edit_text","m.youtube.com",false,false)),0,260,W,2200,"page between the toolbars");
  is(page(browser("location_bar_edit_text","m.youtube.com",true,false)),0,240,W,2200,"page view reaching under the toolbars is cut");
  is(page(browser("location_bar_edit_text","m.youtube.com",true,true)),0,0,W,2060,"address bar at the bottom");
  // A floating button over the page is not a toolbar.
  AccessibilityNodeInfo root=browser("location_bar_edit_text","m.youtube.com",false,false);add(root,node(null,null,900,1900,1020,2020).clickable(true));
  is(page(root),0,260,W,2200,"floating button ignored");
  // Something odd in the tree must not shrink the page to a strip.
  Rect out=new Rect();PageArea.between(new Rect(0,0,1000,1000),new Rect(0,0,1000,300),Arrays.asList(new Rect(0,0,900,200)),out);is(out,0,0,1000,300,"implausible cut ignored");
  // A readable page has no hidden area.
  root=browser("location_bar_edit_text","m.youtube.com",false,false);AccessibilityNodeInfo web=new AccessibilityNodeInfo().cls("android.webkit.WebView").bounds(0,260,W,2200);add(root,web);
  BrowserInspector.Result r=BrowserInspector.read(root,PKG,true,false,0);root.recycle();ok(r.pageSeen&&r.page.isEmpty(),"readable page");is(r.web,0,260,W,2200,"where the readable page is");ok(!r.pageGuessed,"nothing guessed there");
  // The row of the address bar tells dark mode in a picture of the screen.
  r=read("location_bar_edit_text","m.youtube.com");is(r.bar,140,120,900,240,"address bar");r=read("brand_new_url_view","m.youtube.com");is(r.bar,140,120,900,240,"also when only its text gives it away");
  // No view of the page's size: with a site name in the address bar the page still lies between the toolbars.
  root=small("m.youtube.com");r=BrowserInspector.read(root,PKG,true,false,0);root.recycle();ok(!r.pageArea&&r.pageGuessed,"page guessed");is(r.page,0,240,W,2200,"between the toolbars");
  root=small("검색어 또는 웹 주소 입력");r=BrowserInspector.read(root,PKG,true,false,0);root.recycle();ok(!r.pageGuessed&&r.page.isEmpty(),"a new tab or a settings page is not a page");
  root=small("m.youtube.com");AccessibilityNodeInfo bar=BrowserInspector.addressBar(root,PKG);bar.editing();bar.recycle();r=BrowserInspector.read(root,PKG,true,false,0);root.recycle();ok(r.editing&&!r.pageGuessed,"not while an address is typed");
  // Renamed address field: the site name standing in the toolbar is enough, a video title is not.
  r=read("brand_new_url_view","m.youtube.com");ok(UrlRules.isYouTube(r.url)&&r.source.contains("추정"),"renamed address bar");
  r=read("tab_title","YouTube");ok(!UrlRules.isYouTube(r.url),"a title is not an address");
  r=read("brand_new_url_view","example.org");ok(!UrlRules.isYouTube(r.url),"another site");
  r=read("location__bar_edit_text","m.youtube.com");ok(UrlRules.isYouTube(r.url),"ID with a double underscore");
  // A toolbar that is on screen but shows no address (a new tab) differs from one scrolled away.
  r=read("location_bar_edit_text","검색어 또는 웹 주소 입력");ok(r.barSeen&&r.addressHidden(),"placeholder text");
  root=browser("location_bar_edit_text","m.youtube.com",false,false);AccessibilityNodeInfo field=BrowserInspector.addressBar(root,PKG);field.visible(false);field.recycle();r=BrowserInspector.read(root,PKG,true,false,0);root.recycle();ok(!r.barSeen&&r.addressHidden(),"toolbar scrolled away");
  // Which view to press.
  ok("location_bar_edit_text".equals(bar("location_bar_edit_text","m.youtube.com")),"known ID");ok("brand_new_url_view".equals(bar("brand_new_url_view","m.youtube.com")),"guessed from its text");
  ok(bar("custom_tab_toolbar_url_bar_text","m.youtube.com")==null,"a custom tab title opens a menu, so it is not pressed");ok(bar("tab_title","YouTube")==null,"nothing to press");
  ok(AccessibilityNodeInfo.handles==before,"no node handle leaked: "+(AccessibilityNodeInfo.handles-before));
  System.out.println("Hidden page area: "+n+" checks passed (synthetic nodes, not a device test)");
 }
 /** The same browser with its page split into many small views. */
 static AccessibilityNodeInfo small(String text){
  AccessibilityNodeInfo root=new AccessibilityNodeInfo().pkg(PKG).cls("android.widget.FrameLayout").bounds(0,0,W,H);
  for(int i=0;i<8;i++)add(root,new AccessibilityNodeInfo().cls("android.view.View").bounds(0,600+i*150,W,740+i*150));
  add(root,node("location_bar_edit_text",text,140,120,900,240).clickable(true));for(int i=0;i<5;i++)add(root,node(null,null,i*216,2200,i*216+216,H).clickable(true));return root;
 }
 static BrowserInspector.Result read(String id,String text){AccessibilityNodeInfo root=browser(id,text,false,false);BrowserInspector.Result r=BrowserInspector.read(root,PKG,true,false,0);root.recycle();return r;}
 static String bar(String id,String text){AccessibilityNodeInfo root=browser(id,text,false,false),x=BrowserInspector.addressBar(root,PKG);root.recycle();if(x==null)return null;String found=x.getViewIdResourceName();x.recycle();return found.substring(found.lastIndexOf('/')+1);}
}

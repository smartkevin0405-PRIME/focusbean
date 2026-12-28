package app.bean.focus;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

/**
 * Reads browser chrome and document metadata, never arbitrary page links as navigation.
 * Current Chromium (and so Samsung Internet) attaches no page URL to accessibility
 * nodes; the "url" extra is read only in case a browser build provides it.
 */
final class BrowserInspector {
 static final String TARGET="AccessibilityNodeInfo.targetUrl",ROLE="AccessibilityNodeInfo.chromeRole";
 private static final int NATIVE_LIMIT=180,DOCUMENT_SHELL_LIMIT=24,DOCUMENT_REFRESH_LIMIT=4;
 // A browser page view covers most of the window; settings lists have no empty view this large.
 static final int PAGE_AREA_PERCENT=30;
 static final class Result {
  String url="",source="없음",documentUrl="",playerState="",webHint="";
  boolean editing,playerShorts,playerChecked,nativeTruncated,playerTruncated,documentUnavailable,pageYouTube;
  // pageSeen: a web page tree was read. pageArea: no page tree, but a page-sized empty view is on screen.
  // barSeen: an address field is on screen, whatever it says. pageGuessed: the page is taken to lie between the toolbars.
  boolean pageSeen,pageArea,pageGuessed,barSeen;int pagePercent;
  // The page on screen without the browser's own toolbars; empty when there is no page area. web: the same for a readable page.
  final Rect page=new Rect(),web=new Rect(),window=new Rect(),bar=new Rect();
  int nativeNodes,documentNodes,playerNodes,documentRefreshes,youtubeLinks,otherLinks,pageEvidence,roleNodes,viewNodes,hiddenWebRoots,exposedWebRoots,blockerSwitch;
  // A document location wins over a stale toolbar regardless of sibling order.
  void document(String raw){String value=BrowserAddress.clean(raw);if(UrlRules.parse(value)!=null&&!documentKnown())documentUrl=value;}
  private boolean documentKnown(){return documentLocation(documentUrl);}
  void finishDocument(){if(UrlRules.parse(documentUrl)!=null&&(documentKnown()||!BrowserAddress.hasPath(url)||!UrlRules.isYouTube(documentUrl)||!UrlRules.isYouTube(url))){url=documentUrl;source="웹 문서 루트";}}
  boolean confirmedHome(){return !playerShorts&&BrowserAddress.isDocumentHome(documentUrl);}
  boolean knownLocation(){return confirmedHome()||BrowserAddress.hasPath(url);}
  void offer(String raw,String from){String candidate=BrowserAddress.clean(raw);if(BrowserAddress.score(candidate)>BrowserAddress.score(url)){url=candidate;source=from;}}
  boolean youtube(){return UrlRules.isYouTube(url)||pageYouTube;}
  boolean addressHidden(){return !BrowserAddress.known(url);}
  // Only a host class leaves this object: 1 YouTube, -1 another site, 0 unknown.
  int hostEvidence(){return addressHidden()?pageEvidence:UrlRules.isYouTube(url)?1:-1;}
  boolean shorts(){return UrlRules.isShorts(url)||playerShorts;}
  String diagnostic(){return (confirmedHome()?"유튜브 홈 확인":addressHidden()&&pageYouTube?"주소창 숨김 · 유튜브 화면으로 판단":BrowserAddress.status(url))+(playerChecked&&addressHidden()?" · 화면 링크 유튜브 "+youtubeLinks+" / 기타 "+otherLinks:"")+"\n읽은 위치: "+source+" · 경로 "+(confirmedHome()?"루트 / 확인":BrowserAddress.hasPath(url)?"있음":"미확인")+(editing?" · 주소 입력 중":"")+(playerState.isEmpty()?"":"\n"+playerState)+"\n탐색 노드: UI "+nativeNodes+" · 문서 "+documentNodes+" · 플레이어 "+playerNodes+(nativeTruncated?"\n브라우저 UI 탐색 한도 도달":"")+(playerTruncated?"\n웹 플레이어 탐색 한도 도달":"")+(webHint.isEmpty()?"":"\n"+webHint);}
 }
 static Result read(AccessibilityNodeInfo root,String pkg){return read(root,pkg,true);}
 static Result read(AccessibilityNodeInfo root,String pkg,boolean allowPlayerFallback){
  return read(root,pkg,allowPlayerFallback,false);
 }
 static Result read(AccessibilityNodeInfo root,String pkg,boolean allowPlayerFallback,boolean navigationHint){
  return read(root,pkg,allowPlayerFallback,navigationHint,0);
 }
 /**
  * @param hostMemory host class last read from this browser window (1 YouTube, -1 other,
  *        0 unknown). It lets a hidden toolbar keep its YouTube context without storing a URL.
  */
 static Result read(AccessibilityNodeInfo root,String pkg,boolean allowPlayerFallback,boolean navigationHint,int hostMemory){
  Result result=new Result();if(root==null||pkg==null)return result;
  ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();
  List<AccessibilityNodeInfo> webRoots=new ArrayList<>();queue.add(AccessibilityNodeInfo.obtain(root));
  AccessibilityNodeInfo emptyArea=null;long emptySize=0;Rect bounds=new Rect(),screen=new Rect();
  root.getBoundsInScreen(screen);result.window.set(screen);long rootSize=(long)Math.max(0,screen.width())*Math.max(0,screen.height());
  List<Rect> small=new ArrayList<>();String bar="";boolean samsung=BlockerGuard.surface(pkg);
  try(BlockerGuard.Collector blockers=new BlockerGuard.Collector()){
   while(!queue.isEmpty()){
    AccessibilityNodeInfo n=queue.remove();result.nativeNodes++;
    try{
     if(!onScreen(n)){if(webRoot(n))result.hiddenWebRoots++;continue;}
     countNode(n,result);
     if(webRoot(n)){if(refreshDocument(n,result)&&readDocument(n,result))webRoots.add(AccessibilityNodeInfo.obtain(n));continue;}
     if(samsung)blockers.visit(n);
     address(n,result);int children=n.getChildCount();n.getBoundsInScreen(bounds);
     if(samsung&&(children==0||n.isClickable())&&PageArea.bar(screen,bounds)){small.add(new Rect(bounds));if(bar.isEmpty()&&!n.isEditable()){bar=youtubeHost(n);if(!bar.isEmpty()&&result.bar.isEmpty())result.bar.set(bounds);}}
     if(children==0){long size=(long)Math.max(0,bounds.width())*Math.max(0,bounds.height());if(size>emptySize){if(emptyArea!=null)emptyArea.recycle();emptyArea=AccessibilityNodeInfo.obtain(n);emptySize=size;}}
     for(int i=0;i<children;i++){
      if(result.nativeNodes+queue.size()>=NATIVE_LIMIT){result.nativeTruncated=true;break;}
      AccessibilityNodeInfo child=n.getChild(i);if(child!=null)queue.add(child);else result.nativeTruncated=true;
     }
    }finally{n.recycle();}
   }
   result.blockerSwitch=blockers.state(!result.nativeTruncated);
   // A complete chrome walk already saw every address candidate. Native-ID queries
   // remain a fallback when the bounded walk could have missed a toolbar/editor.
   if(result.nativeTruncated)for(String field:BrowserAddress.fieldsFor(pkg)){
    List<AccessibilityNodeInfo> found=root.findAccessibilityNodeInfosByViewId(pkg+":id/"+field);
    if(found==null)continue;
    try{for(AccessibilityNodeInfo n:found)address(n,result);}finally{for(AccessibilityNodeInfo n:found)if(n!=null)n.recycle();}
   }
   // The toolbar was found but not its address field, for example after a browser redesign.
   if(result.addressHidden()&&!bar.isEmpty())result.offer(bar,"주소창으로 추정한 글자");
   if(webRoots.isEmpty()){
    if(emptyArea!=null){emptyArea.getBoundsInScreen(bounds);PageArea.between(screen,bounds,small,result.page);}
    result.pagePercent=rootSize<=0?0:(int)Math.min(100,emptySize*100/rootSize);result.pageArea=result.pagePercent>=PAGE_AREA_PERCENT;
    result.webHint=probeEmptyArea(emptyArea,result,webRoots);
   }else result.webHint=webSummary(result);
   result.pageSeen=!webRoots.isEmpty();if(result.pageSeen)result.pageArea=false;if(!result.pageArea)result.page.set(0,0,0,0);
   if(result.pageSeen){webRoots.get(0).getBoundsInScreen(bounds);PageArea.between(screen,bounds,small,result.web);}
   // The address bar names a site, so a page is open even when no view of its size can be found.
   else if(samsung&&!result.pageArea&&!result.editing&&!result.addressHidden()){PageArea.between(screen,screen,small,result.page);result.pageGuessed=!result.page.isEmpty();}
   result.finishDocument();
   // Chromium exposes no page URL on accessibility nodes, and Samsung Internet hides its
   // toolbar while scrolling. With no readable address, check the page only when this
   // window was last seen on YouTube or its host is still unknown; on-page link hosts
   // must then confirm YouTube before any player layout can count.
   boolean hidden=result.addressHidden()&&hostMemory>=0;
   if(!result.editing&&(hidden||result.youtube()&&(!result.knownLocation()||navigationHint))){
    if(webRoots.isEmpty())result.playerState="웹 플레이어: 이번 탐색에서 웹 루트 없음";
    else if(!allowPlayerFallback)result.playerState="웹 플레이어: 재검사 대기";
    else{
     result.playerChecked=true;
     BrowserPlayerInspector.Result player=BrowserPlayerInspector.readRoots(webRoots);
     result.youtubeLinks=player.youtubeLinks;result.otherLinks=player.otherLinks;
     if(hidden){
      result.pageEvidence=WebShortsRules.page(player.youtubeLinks,player.otherLinks);
      result.pageYouTube=result.pageEvidence>0||(hostMemory>0&&result.pageEvidence==0);
      result.playerShorts=result.pageYouTube&&player.shorts;
     }else
     // A click is only a reason to refresh: a known home/watch URL may be
     // overridden only by a current player ID plus controls, never geometry.
     result.playerShorts=result.knownLocation()?player.strongShorts:player.shorts;
     result.playerState=player.shorts&&!result.playerShorts?(hidden?"웹 플레이어: 유튜브 화면 미확인 · 차단 안 함":"웹 플레이어: 일반 경로 유지 · 플레이어 ID 미확인")+" · 웹 노드 "+player.webNodes+" · 오른쪽 동작 "+player.controls:player.diagnostic();
     result.playerNodes=player.nodes;result.playerTruncated=player.truncated;
    }
   }
   return result;
  }finally{while(!queue.isEmpty())queue.remove().recycle();for(AccessibilityNodeInfo n:webRoots)n.recycle();if(emptyArea!=null)emptyArea.recycle();}
 }
 static boolean webRoot(AccessibilityNodeInfo n){return "android.webkit.WebView".contentEquals(string(n.getClassName()))||documentRole(n);}
 static boolean onScreen(AccessibilityNodeInfo n){return n.isVisibleToUser()&&!n.getExtras().getBoolean("AccessibilityNodeInfo.offscreen",false);}
 private static boolean documentLocation(String raw){java.net.URI u=UrlRules.parse(raw);return u!=null&&u.getPath()!=null&&!u.getPath().isEmpty();}
 static boolean documentRole(AccessibilityNodeInfo n){return "rootWebArea".equals(string(n.getExtras().getCharSequence(ROLE)));}
 // Count only nodes actually exposed in the bounded chrome/document-shell walk.
 // Document roots count before the early return; page bodies need no extra walk.
 private static void countNode(AccessibilityNodeInfo n,Result result){
  if(!string(n.getExtras().getCharSequence(ROLE)).isEmpty())result.roleNodes++;
  if("android.view.View".contentEquals(string(n.getClassName())))result.viewNodes++;
  if(webRoot(n))result.exposedWebRoots++;
 }
 private static String webSummary(Result result){return "웹 영역 진단: Chromium 역할 "+result.roleNodes+" · View "+result.viewNodes+" · 노출 웹 루트 "+result.exposedWebRoots+(result.hiddenWebRoots>0?" · 숨은 웹 루트 "+result.hiddenWebRoots:"");}
 /**
  * No web root was found. Chromium returns no web tree on its first provider request, so a
  * cached copy of the page view can stay empty. Re-read the largest empty view once, and
  * report only class names and counts so a device report can tell "browser hides the page"
  * apart from "page nodes look different".
  */
 // On the device (Samsung Browser 30) the re-read never helped and one scan took 3 s,
 // so re-read at most once a minute; the counts are still reported every scan.
 static long probeIntervalNanos=60_000_000_000L;private static long lastProbe=Long.MIN_VALUE/2;
 private static String probeEmptyArea(AccessibilityNodeInfo area,Result result,List<AccessibilityNodeInfo> webRoots){
  StringBuilder out=new StringBuilder();
  if(area==null)return webSummary(result)+" · 빈 영역 없음";
  out.append(" · 가장 큰 빈 영역 ").append(simpleClass(area.getClassName())).append(" 화면 ").append(result.pagePercent).append("%");
  long now=System.nanoTime();if(now-lastProbe<probeIntervalNanos)return webSummary(result)+out.append(" · 새로고침 대기");lastProbe=now;
  boolean role=!string(area.getExtras().getCharSequence(ROLE)).isEmpty(),view="android.view.View".contentEquals(string(area.getClassName()));
  if(!area.refresh())return webSummary(result)+out.append(" · 새로고침 실패");
  if(role)result.roleNodes--;if(view)result.viewNodes--;if(onScreen(area))countNode(area,result);
  out.append(" → 새로고침 후 ").append(simpleClass(area.getClassName())).append(" 자식 ").append(area.getChildCount());
  if(webRoot(area)&&onScreen(area)&&readDocument(area,result)){webRoots.add(AccessibilityNodeInfo.obtain(area));out.append(" · 웹 루트 확보");}
  return webSummary(result)+out;
 }
 private static String simpleClass(CharSequence cls){String s=string(cls);return s.isEmpty()?"(없음)":s.substring(s.lastIndexOf('.')+1);}
 private static boolean refreshDocument(AccessibilityNodeInfo n,Result result){
  // Re-query only document roots, not every video/control node. This bypasses
  // stale Android snapshots after a page transition; provider caches may remain.
  if(result.documentRefreshes>=DOCUMENT_REFRESH_LIMIT){result.documentUnavailable=true;return false;}
  result.documentRefreshes++;if(!n.refresh()||!onScreen(n)){result.documentUnavailable=true;return false;}return true;
 }
 private static boolean nativeWrapper(AccessibilityNodeInfo n){
  if(!string(n.getExtras().getCharSequence(ROLE)).isEmpty()||!string(n.getExtras().getCharSequence(TARGET)).isEmpty())return false;
  String id=n.getViewIdResourceName(),cls=string(n.getClassName());
  return (id!=null&&id.contains(":id/"))||"android.webkit.WebView".equals(cls)||"android.widget.FrameLayout".equals(cls)||"android.widget.LinearLayout".equals(cls)||"android.view.ViewGroup".equals(cls);
 }
 private static boolean readDocument(AccessibilityNodeInfo root,Result result){
  if(result.documentKnown())return true;
  String raw=string(root.getExtras().getCharSequence("url"));result.document(raw);
  if(documentRole(root)||documentLocation(raw))return true;
  // A native WebView can wrap a virtual rootWebArea. Read only its shallow shell;
  // stop at the first document root so an iframe can never override its URL.
  ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();ArrayDeque<Integer> depths=new ArrayDeque<>();
  queue.add(AccessibilityNodeInfo.obtain(root));depths.add(0);
  try{while(!queue.isEmpty()&&result.documentNodes<DOCUMENT_SHELL_LIMIT){
   AccessibilityNodeInfo n=queue.remove();int depth=depths.remove();result.documentNodes++;
   try{
    if(!onScreen(n)){if(depth>0&&webRoot(n))result.hiddenWebRoots++;continue;}
    if(depth>0)countNode(n,result); // depth zero was counted by the native walk/probe
    if(depth>0&&webRoot(n)){
     if(!refreshDocument(n,result))return false;
     String childUrl=string(n.getExtras().getCharSequence("url"));result.document(childUrl);
     if(documentRole(n)||documentLocation(childUrl))return true;
    }
    // Only native wrapper nodes may lead to the document root. A page element or
    // iframe below an unlabelled web node is not evidence of the current page URL.
    if(depth>0&&!nativeWrapper(n))continue;
    if(depth>=4)continue;int children=n.getChildCount();
    for(int i=0;i<children&&result.documentNodes+queue.size()<DOCUMENT_SHELL_LIMIT;i++){
     AccessibilityNodeInfo child=n.getChild(i);if(child!=null){queue.add(child);depths.add(depth+1);}
    }
   }finally{n.recycle();}
  }}finally{while(!queue.isEmpty())queue.remove().recycle();}return true;
 }
 private static void address(AccessibilityNodeInfo n,Result r){
  if(n==null||!n.isVisibleToUser()||!BrowserAddress.field(n.getViewIdResourceName()))return;
  r.barSeen|=!customTab(n.getViewIdResourceName());if(r.bar.isEmpty())n.getBoundsInScreen(r.bar);if(n.isEditable()&&n.isFocused()){r.editing=true;return;}
  // Both values and all address candidates compete; domain text cannot hide a full description.
  String id=n.getViewIdResourceName();
  r.offer(string(n.getText()),id+" · text");r.offer(string(n.getContentDescription()),id+" · description");
 }
 /** A YouTube site name standing alone in a toolbar, whatever its view ID is called. */
 private static String youtubeHost(AccessibilityNodeInfo n){
  for(CharSequence value:new CharSequence[]{n.getText(),n.getContentDescription()}){String s=BrowserAddress.clean(string(value));if(BrowserAddress.known(s)&&UrlRules.isYouTube(s))return s;}
  return "";
 }
 private static boolean customTab(String id){return id!=null&&id.contains("custom_tab");}
 /** The address bar to press, or null. A custom tab's title is not one: pressing it opens a menu. */
 static AccessibilityNodeInfo addressBar(AccessibilityNodeInfo root,String pkg){
  if(root==null)return null;AccessibilityNodeInfo named=null,guessed=null;Rect screen=new Rect(),bounds=new Rect();root.getBoundsInScreen(screen);
  ArrayDeque<AccessibilityNodeInfo> queue=new ArrayDeque<>();queue.add(AccessibilityNodeInfo.obtain(root));int seen=0;
  try{while(!queue.isEmpty()&&named==null&&seen<NATIVE_LIMIT){
   AccessibilityNodeInfo n=queue.remove();seen++;
   try{
    if(!onScreen(n)||webRoot(n))continue;String id=n.getViewIdResourceName();
    if(!customTab(id)){
     if(BrowserAddress.field(id))named=AccessibilityNodeInfo.obtain(n);
     else if(guessed==null){n.getBoundsInScreen(bounds);if(PageArea.bar(screen,bounds)&&!youtubeHost(n).isEmpty())guessed=AccessibilityNodeInfo.obtain(n);}
    }
    for(int i=0;i<n.getChildCount()&&seen+queue.size()<NATIVE_LIMIT;i++){AccessibilityNodeInfo child=n.getChild(i);if(child!=null)queue.add(child);}
   }finally{n.recycle();}
  }}finally{while(!queue.isEmpty())queue.remove().recycle();}
  if(named!=null&&guessed!=null)guessed.recycle();return named!=null?named:guessed;
 }
 static boolean clickedShorts(AccessibilityNodeInfo source,boolean youtubeContext){
  AccessibilityNodeInfo n=source==null?null:AccessibilityNodeInfo.obtain(source);
  try{for(int depth=0;n!=null&&depth<8;depth++){
   if(UrlRules.isShorts(string(n.getExtras().getCharSequence(TARGET))))return true;
   String id=n.getViewIdResourceName();
   // A plain HTML ID is a web control; a native package:id/shorts-tab is not.
   if(youtubeContext&&"shorts-tab".equals(id))return true;
   AccessibilityNodeInfo parent=n.getParent();n.recycle();n=parent;
  }}finally{if(n!=null)n.recycle();}return false;
 }
 /** A real link or native tab selection invalidates the window's remembered host. */
 static boolean navigation(AccessibilityNodeInfo source){
  AccessibilityNodeInfo n=source==null?null:AccessibilityNodeInfo.obtain(source);
  try{for(int depth=0;n!=null&&depth<8;depth++){
   String target=string(n.getExtras().getCharSequence(TARGET)),role=string(n.getExtras().getCharSequence(ROLE));
   if(!"video".equals(role)&&!"audio".equals(role)&&(target.regionMatches(true,0,"https://",0,8)||target.regionMatches(true,0,"http://",0,7))&&WebShortsRules.origin(target)!=0)return true;
   String id=n.getViewIdResourceName();
   if(id!=null&&id.contains(":id/")){
    String name=id.substring(id.lastIndexOf('/')+1);
    if("tab_item".equals(name)||"tab_view".equals(name)||"tab_title".equals(name)||"tab_thumbnail".equals(name)||"tab_grid_card".equals(name)||"tab_strip_tab".equals(name))return true;
   }
   AccessibilityNodeInfo parent=n.getParent();n.recycle();n=parent;
  }}finally{if(n!=null)n.recycle();}return false;
 }
 private static String string(CharSequence value){return value==null?"":value.toString();}
}

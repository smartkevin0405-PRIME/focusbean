package app.bean.focus;
import android.accessibilityservice.*;
import android.accessibilityservice.AccessibilityService.SoftKeyboardController;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

/**
 * YouTube in Samsung Browser 30, which shows accessibility services neither its page nor a path. The chosen
 * mode says what may be used to tell Shorts apart, YoutubeGuard decides, and this class takes the picture, reads
 * the address, and moves the cover and the test bar.
 */
final class SamsungYoutube {
 static final String CHROME="com.android.chrome";
 private static final String SHOWS_PATH="samsung_bar_shows_path",TRUST="samsung_look_trust",TRUST_AT="samsung_look_trust_at",INSTALL="samsung_look_install";
 // YouTube may change its pages, so a proven look is proven again from time to time.
 private static final long TRUST_FOR=7L*24*60*60*1000;
 private final FocusService service;private final Handler handler;private final Handler worker;
 private final YoutubeGuard guard;private final PageCover cover;private final AddressCheck check;private final ModeBar bar;
 private final Rect page=new Rect(),frame=new Rect();private String pkg="";private int window=-1,round;
 // The site last shown by the address bar of a window: 1 YouTube, -1 another, 0 none. Never the address.
 private int site,siteWindow=-1;
 private int looks,checks,reads,shorts,covers,lookError,highest,trust;private PageLook last,compared;private boolean pressable,broken;private Boolean canLook;
 // policy: what is done right now; it differs from the mode's own while that mode is backed up. pending: chosen on the bar, not in force yet.
 private ShortsMode mode,pending;private int policy;private boolean watching;
 // moved: already taken elsewhere once; again only after another site. finished: every mode was tried.
 private boolean asking,readable,guessed,dark,moved,finished;private int barRow=-1,barTop;
 // What this try has shown, and what an earlier one did.
 private int result,before;
 SamsungYoutube(FocusService s,Handler main,Handler background){
  service=s;handler=main;worker=background;trust=storedTrust(s);guard=new YoutubeGuard(trust);
  cover=new PageCover(s,new PageCover.Buttons(){
   public void here(){service.safe("집중콩에서 열기",()->leave(false));}
   public void chrome(){service.safe("크롬에서 열기",()->leave(true));}
   public void back(){service.safe("가림막 뒤로",()->{guard.left(now());cover.hide();service.userGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);});}
  });
  bar=new ModeBar(s,button->service.safe("모드 시험",()->pressed(button)));
  check=new AddressCheck(browserBar(),Prefs.get(s).getBoolean(SHOWS_PATH,false));
  dark=(s.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
  mode();
 }
 /** Cover every YouTube page: a mode chosen for that, or a strict lock without a working Shorts filter in the browser. */
 static boolean all(Context c){return ModeStore.mode(c).policy==ShortsMode.ALL||ModeStore.mode(c)==ShortsMode.CUT&&!SiteCut.on()&&!ModeStore.testing(c)||FocusLock.active(c)&&Prefs.get(c).getBoolean("strict_locked_web",true)&&!SamsungContentBlocker.live(c);}

 private static int storedTrust(Context c){
  long install=install(c),at=Prefs.get(c).getLong(TRUST_AT,0),age=System.currentTimeMillis()-at;int t=Prefs.get(c).getInt(TRUST,YoutubeGuard.UNPROVEN);
  return install!=Prefs.get(c).getLong(INSTALL,0)||t==YoutubeGuard.GOOD&&(age<0||age>TRUST_FOR)?YoutubeGuard.UNPROVEN:t;
 }
 private static long install(Context c){try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).lastUpdateTime;}catch(android.content.pm.PackageManager.NameNotFoundException e){return 0;}}
 private static void store(Context c,int t){Prefs.get(c).edit().putInt(TRUST,t).putLong(TRUST_AT,System.currentTimeMillis()).putLong(INSTALL,install(c)).apply();}
 /** Choosing a mode gives telling Shorts apart another chance on this phone. */
 static void afresh(Context c){store(c,YoutubeGuard.UNPROVEN);}
 private void mode(){
  pending=null;mode=ModeStore.mode(service);policy=mode.policy;guard.policy(policy);result=ModeResults.OPEN;before=ModeStore.result(service,mode);
  looks=checks=reads=shorts=covers=lookError=highest=0;last=compared=null;readable=moved=false;
 }

 /**
  * During a test each mode stands alone, so its result means something. Otherwise a mode that is not ready, or
  * was never seen to work, is backed up by the automatic one: nobody should be left without blocking unawares.
  */
 private int policy(){
  if(ModeStore.testing(service))return mode==ShortsMode.ASSIST&&!assisted()?ShortsMode.NONE:mode.policy;
  return mode==ShortsMode.READER&&!readable||mode==ShortsMode.RULES&&(result==ModeResults.OPEN?before:result)!=ModeResults.WORKS&&!SamsungContentBlocker.live(service)?ShortsMode.BOTH:mode.policy;
 }
 private boolean assisted(){return mode==ShortsMode.ASSIST&&AssistPage.chosen(service)&&AssistPage.connected();}

 /** Returns true when YouTube is dealt with here and no other rule should act on this page. */
 boolean scan(String p,int windowId,BrowserInspector.Result r,boolean all){
  if(!pkg.equals(p)||window!=windowId&&!busy()){if(pkg.isEmpty())rest();else stop();pkg=p;window=windowId;}
  if(busy())return true;
  if(r.editing){cover.hide();bar.hide();return false;} // the person is typing an address
  // The page never reveals its site, so a toolbar scrolled off the screen keeps the last answer.
  if(siteWindow!=windowId){siteWindow=windowId;site=0;}
  if(!r.addressHidden())site=UrlRules.isYouTube(r.url)?1:-1;else if(r.barSeen)site=0;
  if(site<0)moved=false;
  readable=r.pageSeen;guessed=r.pageGuessed;frame.set(r.window);barRow=r.bar.isEmpty()?-1:r.bar.centerY();
  if(mode==ShortsMode.ASSIST)AssistPage.connect(service);
  int wanted=policy();if(wanted!=policy){policy=wanted;guard.policy(wanted);}
  // A page that can be read needs none of this, unless everything is to be covered.
  boolean own=r.pageSeen?policy==ShortsMode.ALL:all||policy!=ShortsMode.NONE;Rect area=r.pageSeen?r.web:r.page;
  boolean youtube=own&&site>0&&(r.pageSeen||r.pageArea||r.pageGuessed)&&!area.isEmpty();
  if(!area.isEmpty())page.set(area);watching=youtube&&page.height()>=page.width();
  // The test bar goes below the toolbar when there is one at the top.
  barTop=!area.isEmpty()?area.top:r.bar.isEmpty()||r.bar.top>frame.centerY()?frame.top:r.bar.bottom;draw();
  // A video turned sideways is full screen on purpose; Shorts are upright.
  if(youtube&&!all&&!guard.covered()&&page.width()>page.height())return false;
  if(youtube)pressable=assisted()||r.barSeen||!r.addressHidden()&&!r.source.contains("custom_tab");
  act(guard.scan(now(),youtube,all,canLook()),false);
  if(guard.covered())show(PageCover.HELD);else if(!youtube)cover.hide();
  return youtube&&!broken&&(all||guard.gaveUp()||guard.covered());
 }
 /** The address bar last showed another site; it may be scrolled away while that site is read. */
 boolean elsewhere(int windowId){return siteWindow==windowId&&site<0;}
 /** Another app or a system panel is in front. */
 void front(String active,boolean browserVisible){
  if(!DeviceConstants.SAMSUNG_BROWSERS.contains(active))bar.hide();
  if(pkg.isEmpty()||pkg.equals(active))return;
  if(!browserVisible)stop();else if(DeviceConstants.OWN.equals(active)||DeviceConstants.emergency(active))cover.hide();
 }
 boolean idle(){return pkg.isEmpty()&&!bar.shown();}
 int window(){return window;}
 private boolean busy(){return check.busy()||asking;}
 /** Settings changed. */
 void reload(){
  boolean another=ModeStore.mode(service)!=mode,seen=bar.shown();rest();trust=storedTrust(service);guard.trust(trust);
  if(another||trust==YoutubeGuard.UNPROVEN)mode();if(seen)draw(); // the bar stays while its buttons change the mode
 }
 void stop(){rest();bar.hide();}
 private void rest(){round++;check.cancel();if(asking){asking=false;AssistPage.cancel();}cover.hide();guard.forget();pkg="";window=-1;watching=false;}

 /** @param playing a Short is probably on screen, so its sound has to stop as well */
 private void act(int action,boolean playing){
  switch(action){
   case YoutubeGuard.LOOK:look();break;
   case YoutubeGuard.BENEATH:beneath();break;
   case YoutubeGuard.CHECK:
    // The assistant is asked out of sight; opening the address bar is not.
    if(!assisted()||playing)show(PageCover.CHECKING);
    compared=last;read(assisted(),(kind,address)->act(guard.checked(now(),kind),kind==YoutubeGuard.SHORTS||last!=null&&last.kind==PageLook.FULL));break;
   case YoutubeGuard.COVER:
    covers++;if(playing)quiet();show(PageCover.HELD);service.record(playing?"shorts":"youtube_web",pkg);
    if(broken)service.globalActionFor(AccessibilityService.GLOBAL_ACTION_HOME,pkg,-1); // no cover possible: leave instead
    if(policy==ShortsMode.ALL)found(ModeResults.WORKS);else if(guard.gaveUp())found(ModeResults.FAILS);
    if(mode==ShortsMode.MOVE&&!moved){moved=true;leave(ModeStore.moveToChrome(service)&&chrome());}
    break;
   case YoutubeGuard.CLEAR:cover.hide();break;
   case YoutubeGuard.BACK:case YoutubeGuard.HOME:
    shorts++;service.record("shorts",pkg);show(PageCover.LEFT);found(ModeResults.WORKS);
    service.globalActionFor(action==YoutubeGuard.HOME?AccessibilityService.GLOBAL_ACTION_HOME:AccessibilityService.GLOBAL_ACTION_BACK,pkg,-1);
    // Keep the cover until the browser has left the Short, but take it off before the next look.
    int mine=round;handler.postDelayed(()->{if(mine==round&&!guard.covered()&&!guard.checking())cover.hide();},YoutubeGuard.SETTLE-250);break;
   default:
  }
  int now=guard.trust();if(now!=trust||action==YoutubeGuard.BACK||action==YoutubeGuard.HOME){trust=now;store(service,now);}
  if(bar.shown()&&action!=YoutubeGuard.LOOK)draw();
 }
 private boolean canLook(){
  if(canLook==null){AccessibilityServiceInfo info=Build.VERSION.SDK_INT<30?null:service.getServiceInfo();canLook=info!=null&&(info.getCapabilities()&AccessibilityServiceInfo.CAPABILITY_CAN_TAKE_SCREENSHOT)!=0;}
  return canLook;
 }
 private void look(){
  int mine=round;looks++;cover.hide();if(!canLook()){seen(null,-3);return;}
  PageShot.Spot spot=new PageShot.Spot(page,bar.area(),barRow,dark);
  try{PageShot.take(service,worker::post,spot,(look,error)->handler.post(()->service.safe("화면 확인",()->{if(mine!=round)return;dark=spot.dark;seen(look,error);})));}
  catch(RuntimeException e){seen(null,-2);}
 }
 private void seen(PageLook look,int error){
  if(policy==ShortsMode.LOOK)again();
  lookError=error;if(error==PageShot.TOO_SOON)return;if(look!=null){last=look;highest=Math.max(highest,look.tall);}
  // The look alone sends the person back, so make sure that this still is YouTube.
  if(policy==ShortsMode.LOOK&&look!=null&&look.kind==PageLook.FULL&&!stillYouTube())return;
  act(guard.looked(now(),look==null?PageLook.UNKNOWN:look.kind,look!=null&&look.differs(compared),pressable),look!=null&&look.kind==PageLook.FULL);
 }
 /** Nothing tells when a Short opens, so without an address to check the next look follows soon. */
 private void again(){int mine=round;handler.postDelayed(()->service.safe("화면 다시 확인",()->{if(mine==round&&watching&&policy==ShortsMode.LOOK&&!guard.covered())act(guard.scan(now(),true,all(service),canLook()),false);}),YoutubeGuard.LOOK_FAST+50);}
 private boolean stillYouTube(){
  AccessibilityNodeInfo root=service.activeRoot(pkg,window);if(root==null)return false;
  try{AccessibilityNodeInfo n=BrowserInspector.addressBar(root,pkg);if(n==null)return true; // scrolled away: the page is still the one it was
   try{String now=BrowserAddress.clean(n.getText()==null?"":n.getText().toString());return !BrowserAddress.known(now)||UrlRules.isYouTube(now);}finally{n.recycle();}
  }finally{root.recycle();}
 }
 private void beneath(){
  if(Build.VERSION.SDK_INT<34||!canLook())return;int mine=round;
  PageShot.beneath(service,worker::post,window,frame,page,dark,(look,error)->handler.post(()->service.safe("가림막 아래 확인",()->{if(mine==round&&look!=null)act(guard.beneath(now(),look.kind),false);})));
 }
 /** @param quietly ask as the phone's assistant instead of opening the address bar */
 private void read(boolean quietly,AddressCheck.Done then){
  int mine=round;checks++;
  AddressCheck.Done done=(kind,address)->{
   asking=false;if(mine!=round)return;
   // Interrupted by another app or a system panel: that says nothing about this browser.
   if(kind==YoutubeGuard.FAILED&&!inFront()){stop();return;}
   if(kind==YoutubeGuard.SHORTS||kind==YoutubeGuard.OTHER)reads++;
   if(check.showsPath()&&!Prefs.get(service).getBoolean(SHOWS_PATH,false))Prefs.get(service).edit().putBoolean(SHOWS_PATH,true).apply();
   then.result(kind,address);
  };
  if(quietly){asking=true;AssistPage.ask(pkg,done);}else check.start(done);
 }
 private boolean inFront(){AccessibilityNodeInfo root=service.activeRoot(pkg,-1);if(root==null)return false;root.recycle();return true;}
 /** Opens the same video in a place where Shorts can be told apart. */
 private void leave(boolean chrome){
  if(busy())return;show(PageCover.CHECKING);
  read(AssistPage.connected()&&AssistPage.chosen(service),(kind,address)->{
   String url=UrlRules.resume(kind==YoutubeGuard.OTHER?address.contains("://")?address:"https://"+address:null);
   Intent open=chrome?new Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(CHROME):new Intent(service,StudyActivity.class).putExtra("url",url).putExtra("test",bar.shown()).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   try{service.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException e){Toast.makeText(service,"화면을 열지 못했어요",Toast.LENGTH_SHORT).show();}
   show(PageCover.HELD);
  });
 }
 private void show(int what){
  try{if(cover.show(page,what,what==PageCover.HELD&&chrome()))bar.raise();broken=false;}catch(RuntimeException e){broken=true;cover.hide();}
 }
 private boolean chrome(){try{return service.getPackageManager().getApplicationInfo(CHROME,0).enabled;}catch(android.content.pm.PackageManager.NameNotFoundException|RuntimeException e){return false;}}
 /** Pauses the video that would go on playing under the cover. */
 private void quiet(){
  AudioManager audio=(AudioManager)service.getSystemService(Context.AUDIO_SERVICE);if(audio==null||!audio.isMusicActive())return;
  audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PAUSE));audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_MEDIA_PAUSE));
 }
 private AddressCheck.Browser browserBar(){return new AddressCheck.Browser(){
  public long now(){return SamsungYoutube.now();}
  public boolean open(boolean again){
   AccessibilityNodeInfo root=service.activeRoot(pkg,window);if(root==null)return false;
   try{AccessibilityNodeInfo n=BrowserInspector.addressBar(root,pkg);
    // The visible text may sit inside the view that takes the tap.
    for(int level=0;n!=null&&level<4;level++){
     if((n.isClickable()||n.isEditable())&&n.performAction(again?AccessibilityNodeInfo.ACTION_FOCUS:AccessibilityNodeInfo.ACTION_CLICK)){n.recycle();return true;}
     AccessibilityNodeInfo parent=n.getParent();n.recycle();n=parent;
    }
    if(n!=null)n.recycle();return false;
   }finally{root.recycle();}
  }
  public String editing(){
   AccessibilityNodeInfo root=service.activeRoot(pkg,-1);if(root==null)return null;
   try{AccessibilityNodeInfo n=root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);if(n==null)return null;
    try{if(!n.refresh()||!n.isEditable()||!n.isFocused())return null;return n.getText()==null?"":n.getText().toString();}finally{n.recycle();}
   }finally{root.recycle();}
  }
  public void back(){service.globalActionFor(AccessibilityService.GLOBAL_ACTION_BACK,pkg,-1);}
  public void keyboard(boolean allowed){SoftKeyboardController keys=service.getSoftKeyboardController();if(keys!=null)keys.setShowMode(allowed?AccessibilityService.SHOW_MODE_AUTO:AccessibilityService.SHOW_MODE_HIDDEN);}
  public void later(Runnable step,long delay){handler.postDelayed(()->service.safe("주소 확인",step),delay);}
 };}

 /** This mode did, or could not do, what it is for. */
 private void found(int what){
  if(policy!=mode.policy||what==ModeResults.FAILS&&result!=ModeResults.OPEN)return;result=what;ModeStore.mark(service,mode,what,numbers());
 }
 /** The ordinary checks left a Short in a page they could read. */
 void leftReadable(String p){if(DeviceConstants.SAMSUNG_BROWSERS.contains(p)){shorts++;if(mode==ShortsMode.READER)found(ModeResults.WORKS);if(bar.shown())draw();}}
 private void draw(){try{drawBar();}catch(RuntimeException e){bar.hide();}} // blocking goes on without the bar
 private void drawBar(){
  if(!ModeStore.testing(service)||frame.isEmpty()){bar.hide();return;}if(pending!=null)return;
  if(mode==ShortsMode.CUT&&result!=ModeResults.WORKS&&SiteCut.refused()>0)found(ModeResults.WORKS);
  String missing=ModeStore.missing(service,mode);
  if(finished)bar.show(frame,barTop,"시험 끝","모두 시험했어요. 결과를 복사해 보내 주세요.",ModeBar.FINISHED);
  else bar.show(frame,barTop,mode.title(),line(missing),!missing.isEmpty()?ModeBar.MISSING:result==ModeResults.WORKS&&!guard.gaveUp()?ModeBar.WORKED:ModeBar.ASK);
 }
 private void pressed(int button){
  finished=false;
  switch(button){
   case ModeBar.BEFORE:step(-1);break;
   case ModeBar.NEXT:step(1);break;
   case ModeBar.YES:result=ModeResults.WORKS;ModeStore.mark(service,mode,result,numbers());draw();break;
   case ModeBar.NO:result=ModeResults.FAILS;ModeStore.mark(service,mode,result,numbers());if(mode.last()){finished=true;draw();}else step(1);break;
   case ModeBar.PREPARE:if(mode==ShortsMode.ASSIST)ModeStore.openAssistantSettings(service);else ModeStore.openCard(service,ModeStore.ALLOW_CUT);break;
   case ModeBar.RESULTS:ModeStore.testing(service,false);ModeStore.openCard(service,ModeStore.SHOW);break;
   default:keep();ModeStore.testing(service,false); // go on with this mode
  }
 }
 /** Shows the new name at once; taking the mode into use can take a moment. */
 private void step(int by){
  if(pending==null)keep();ShortsMode next=(pending==null?mode:pending).step(by);pending=next;bar.show(frame,barTop,next.title(),"모드를 바꾸는 중이에요.",ModeBar.ASK);
  handler.postDelayed(()->service.safe("모드 바꾸기",()->{if(pending!=next)return;pending=null;ModeStore.choose(service,next);}),250); // several presses in a row count as one change
 }
 /** Numbers of this try, also when nobody judged it. */
 private void keep(){if(looks+checks+shorts+covers>0||mode==ShortsMode.CUT)ModeStore.mark(service,mode,ModeResults.OPEN,numbers());}

 private String line(String missing){
  if(!missing.isEmpty())return missing;
  if(guard.gaveUp())return guard.note()+". 다음 모드를 시험해 보세요.";
  if(result==ModeResults.WORKS)return shorts>0?"✓ 쇼츠를 막았어요. ("+shorts+"회)":covers>0||SiteCut.refused()>0?"✓ 유튜브를 막았어요.":"✓ 막힌 모드로 표시했어요.";
  if(mode==ShortsMode.ASSIST&&!AssistPage.connected())return "어시스턴트로 연결하는 중이에요. 잠시만 기다려 주세요.";
  if(mode==ShortsMode.CUT)return "페이지를 새로 고치거나 쇼츠를 열어 보세요.";
  if(mode==ShortsMode.RULES)return SamsungContentBlocker.live(service)?"브라우저가 쇼츠 규칙을 가져갔어요. 쇼츠를 열어 보세요.":"쇼츠 규칙을 넣은 차단 앱이 켜져 있어야 해요. 방법은 집중콩 앱에 있어요.";
  if(site<=0)return site<0?"유튜브를 열어 주세요.":"주소창에서 유튜브를 찾지 못했어요. m.youtube.com을 열어 주세요.";
  if(mode.policy==ShortsMode.ALL)return mode==ShortsMode.MOVE?"유튜브를 다른 화면으로 옮기는 중이에요.":"유튜브를 가리는 중이에요.";
  if(mode==ShortsMode.READER)return readable?"페이지를 읽고 있어요. 쇼츠를 열어 보세요.":"페이지 내용이 보이지 않아요. 브라우저를 최근 앱에서 닫았다 다시 열어 보세요.";
  return (before==ModeResults.WORKS?"전에 막힌 모드예요. ":"")+"쇼츠를 열어 보세요. "+(last==null?"":"지금 화면 "+last.tall+"% · ")+guard.note();
 }
 private String numbers(){
  return mode==ShortsMode.CUT?SiteCut.state(service):mode==ShortsMode.READER?(readable?"페이지 읽힘":"페이지 안 보임")+" · 쇼츠 "+shorts+"회":
   "화면 "+looks+"회"+(last==null?"":"(마지막 "+last.tall+"%, 최고 "+highest+"%)")+" · 주소 "+reads+"/"+checks+" · 쇼츠 "+shorts+"회 · 가림 "+covers+"회"+(lookError==0?"":" · 캡처 오류 "+lookError)+(dark?" · 어두운 화면":"")+(broken?" · 가림막 실패":"")+(mode==ShortsMode.ASSIST?" · "+AssistPage.source:"")+(guard.gaveUp()?" · "+guard.note():"");
 }
 /** For the mode card. */
 String status(){return (policy!=mode.policy?"이 모드가 준비되지 않아 자동으로 대신 막는 중 · ":"")+(guard.covered()?"가림 중 · "+guard.note():mode==ShortsMode.CUT?SiteCut.state(service):looks+shorts+covers==0?mode.policy==ShortsMode.NONE?"":"아직 확인한 화면이 없습니다.":"막은 쇼츠 "+shorts+"회 · 가린 화면 "+covers+"회 · "+guard.note());}
 /** Counts and states only; never where the person was. */
 String diagnostics(){
  return "삼성 브라우저 모드 "+mode.title()+": "+(guard.covered()?"가림 중 · ":"")+guard.note()+"\n"+numbers()+" · 쇼츠 구분 "+(trust==YoutubeGuard.GOOD?"확인됨":trust==YoutubeGuard.BAD?"안 됨":"확인 전")+(canLook!=null&&!canLook?" · 화면 캡처 권한 없음":"")+(check.showsPath()?" · 주소창 전체 표시":"")
   +"\n페이지 영역 "+page.left+","+page.top+"~"+page.right+","+page.bottom+(guessed?"(추정)":"")+" / 창 "+frame.width()+"×"+frame.height()+" · 주소창 "+(barRow<0?"안 보임":"높이 "+barRow)+" · 사이트 "+(site>0?"유튜브":site<0?"다른 곳":"모름");
 }
 private static long now(){return SystemClock.elapsedRealtime();}
}

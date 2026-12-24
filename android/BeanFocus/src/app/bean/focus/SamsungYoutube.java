package app.bean.focus;
import android.accessibilityservice.*;
import android.accessibilityservice.AccessibilityService.SoftKeyboardController;
import android.content.*;
import android.graphics.Rect;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

/**
 * YouTube in Samsung Browser 30, which shows accessibility services neither its page nor a path.
 * YoutubeGuard decides; this class takes the picture, reads the address and moves the cover.
 */
final class SamsungYoutube {
 static final String ALL="samsung_youtube_all",CHROME="com.android.chrome";
 private static final String SHOWS_PATH="samsung_bar_shows_path",TRUST="samsung_look_trust",TRUST_AT="samsung_look_trust_at",INSTALL="samsung_look_install";
 // YouTube may change its pages, so a proven look is proven again from time to time.
 private static final long TRUST_FOR=7L*24*60*60*1000;
 private final FocusService service;private final Handler handler;private final Handler worker;
 private final YoutubeGuard guard;private final PageCover cover;private final AddressCheck check;
 private final Rect page=new Rect(),frame=new Rect();private String pkg="";private int window=-1,round;
 // The site last shown by the address bar of a window: 1 YouTube, -1 another, 0 none. Never the address.
 private int site,siteWindow=-1;
 private int looks,checks,reads,shorts,covers,lookError,trust;private PageLook last,compared;private boolean bar,broken;private Boolean canLook;
 SamsungYoutube(FocusService s,Handler main,Handler background){
  service=s;handler=main;worker=background;trust=storedTrust(s);guard=new YoutubeGuard(trust);
  cover=new PageCover(s,new PageCover.Buttons(){
   public void here(){service.safe("집중콩에서 열기",()->leave(false));}
   public void chrome(){service.safe("크롬에서 열기",()->leave(true));}
   public void back(){service.safe("가림막 뒤로",()->{guard.left(now());cover.hide();service.userGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);});}
  });
  check=new AddressCheck(bar(),Prefs.get(s).getBoolean(SHOWS_PATH,false));
 }
 /** Cover every YouTube page: chosen by the person, or a strict lock without a working Shorts filter in the browser. */
 static boolean all(Context c){return Prefs.get(c).getBoolean(ALL,false)||FocusLock.active(c)&&Prefs.get(c).getBoolean("strict_locked_web",true)&&!SamsungContentBlocker.live(c);}

 private static int storedTrust(Context c){
  long install=install(c),at=Prefs.get(c).getLong(TRUST_AT,0),age=System.currentTimeMillis()-at;int t=Prefs.get(c).getInt(TRUST,YoutubeGuard.UNPROVEN);
  return install!=Prefs.get(c).getLong(INSTALL,0)||t==YoutubeGuard.GOOD&&(age<0||age>TRUST_FOR)?YoutubeGuard.UNPROVEN:t;
 }
 private static long install(Context c){try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).lastUpdateTime;}catch(android.content.pm.PackageManager.NameNotFoundException e){return 0;}}
 private static void store(Context c,int t){Prefs.get(c).edit().putInt(TRUST,t).putLong(TRUST_AT,System.currentTimeMillis()).putLong(INSTALL,install(c)).apply();}
 /** The switch gives telling Shorts apart another chance on this phone. */
 static void setAll(Context c,boolean on){Prefs.get(c).edit().putBoolean(ALL,on).apply();store(c,YoutubeGuard.UNPROVEN);}

 /** Returns true when YouTube is dealt with here and no other rule should act on this page. */
 boolean scan(String p,int windowId,BrowserInspector.Result r,boolean all){
  if(!pkg.equals(p)||window!=windowId&&!check.busy()){stop();pkg=p;window=windowId;}
  if(check.busy())return true;
  if(r.editing){cover.hide();return false;} // the person is typing an address
  // The page never reveals its site, so a toolbar scrolled off the screen keeps the last answer.
  if(siteWindow!=windowId){siteWindow=windowId;site=0;}
  if(!r.addressHidden())site=UrlRules.isYouTube(r.url)?1:-1;else if(r.barSeen)site=0;
  boolean youtube=site>0&&r.pageArea&&!r.page.isEmpty();
  // A video turned sideways is full screen on purpose; Shorts are upright.
  if(youtube&&!all&&!guard.covered()&&r.page.width()>r.page.height())return false;
  if(youtube){page.set(r.page);frame.set(r.window);bar=r.barSeen||!r.addressHidden()&&!r.source.contains("custom_tab");}
  act(guard.scan(now(),youtube,all,canLook()),false);
  if(guard.covered())show(PageCover.HELD);else if(!youtube)cover.hide();
  return youtube&&!broken&&(all||guard.trust()==YoutubeGuard.BAD||guard.covered());
 }
 /** The address bar last showed another site; it may be scrolled away while that site is read. */
 boolean elsewhere(int windowId){return siteWindow==windowId&&site<0;}
 /** Another app or a system panel is in front. */
 void front(String active,boolean browserVisible){
  if(pkg.isEmpty()||pkg.equals(active))return;
  if(!browserVisible)stop();else if(DeviceConstants.OWN.equals(active)||DeviceConstants.emergency(active))cover.hide();
 }
 boolean idle(){return pkg.isEmpty();}
 int window(){return window;}
 /** Settings changed. */
 void reload(){stop();trust=storedTrust(service);guard.trust(trust);}
 void stop(){round++;check.cancel();cover.hide();guard.forget();pkg="";window=-1;}

 /** @param playing a Short is probably on screen, so its sound has to stop as well */
 private void act(int action,boolean playing){
  switch(action){
   case YoutubeGuard.LOOK:look();break;
   case YoutubeGuard.BENEATH:beneath();break;
   case YoutubeGuard.CHECK:show(PageCover.CHECKING);checks++;compared=last;read((kind,address)->act(guard.checked(now(),kind),kind==YoutubeGuard.SHORTS||last!=null&&last.kind==PageLook.FULL));break;
   case YoutubeGuard.COVER:
    covers++;if(playing)quiet();show(PageCover.HELD);service.record(playing?"shorts":"youtube_web",pkg);
    if(broken)service.globalActionFor(AccessibilityService.GLOBAL_ACTION_HOME,pkg,-1); // no cover possible: leave instead
    break;
   case YoutubeGuard.CLEAR:cover.hide();break;
   case YoutubeGuard.BACK:case YoutubeGuard.HOME:
    shorts++;service.record("shorts",pkg);show(PageCover.LEFT);
    service.globalActionFor(action==YoutubeGuard.HOME?AccessibilityService.GLOBAL_ACTION_HOME:AccessibilityService.GLOBAL_ACTION_BACK,pkg,-1);
    // Keep the cover until the browser has left the Short, but take it off before the next look.
    int mine=round;handler.postDelayed(()->{if(mine==round&&!guard.covered()&&!guard.checking())cover.hide();},YoutubeGuard.SETTLE-250);break;
   default:
  }
  int now=guard.trust();if(now!=trust||action==YoutubeGuard.BACK||action==YoutubeGuard.HOME){trust=now;store(service,now);}
 }
 private boolean canLook(){
  if(canLook==null){AccessibilityServiceInfo info=Build.VERSION.SDK_INT<30?null:service.getServiceInfo();canLook=info!=null&&(info.getCapabilities()&AccessibilityServiceInfo.CAPABILITY_CAN_TAKE_SCREENSHOT)!=0;}
  return canLook;
 }
 private void look(){
  int mine=round;looks++;cover.hide();
  try{PageShot.take(service,worker::post,page,(look,error)->handler.post(()->service.safe("화면 확인",()->{if(mine==round)seen(look,error);})));}
  catch(RuntimeException e){seen(null,-2);}
 }
 private void seen(PageLook look,int error){
  lookError=error;if(error==PageShot.TOO_SOON)return;if(look!=null)last=look;
  act(guard.looked(now(),look==null?PageLook.UNKNOWN:look.kind,look!=null&&look.differs(compared),bar),look!=null&&look.kind==PageLook.FULL);
 }
 private void beneath(){
  if(Build.VERSION.SDK_INT<34||!canLook())return;int mine=round;
  PageShot.beneath(service,worker::post,window,frame,page,(look,error)->handler.post(()->service.safe("가림막 아래 확인",()->{if(mine==round&&look!=null)act(guard.beneath(now(),look.kind),false);})));
 }
 private void read(AddressCheck.Done then){
  int mine=round;
  check.start((kind,address)->{
   if(mine!=round)return;
   // Interrupted by another app or a system panel: that says nothing about this browser.
   if(kind==YoutubeGuard.FAILED&&!inFront()){stop();return;}
   if(kind==YoutubeGuard.SHORTS||kind==YoutubeGuard.OTHER)reads++;
   if(check.showsPath()&&!Prefs.get(service).getBoolean(SHOWS_PATH,false))Prefs.get(service).edit().putBoolean(SHOWS_PATH,true).apply();
   then.result(kind,address);
  });
 }
 private boolean inFront(){AccessibilityNodeInfo root=service.activeRoot(pkg,-1);if(root==null)return false;root.recycle();return true;}
 /** Opens the same video in a place where Shorts can be told apart. */
 private void leave(boolean chrome){
  if(check.busy())return;show(PageCover.CHECKING);
  read((kind,address)->{
   String url=UrlRules.resume(kind==YoutubeGuard.OTHER?address.contains("://")?address:"https://"+address:null);
   Intent open=chrome?new Intent(Intent.ACTION_VIEW,Uri.parse(url)).setPackage(CHROME):new Intent(service,StudyActivity.class).putExtra("url",url).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   try{service.startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException e){Toast.makeText(service,"화면을 열지 못했어요",Toast.LENGTH_SHORT).show();}
   show(PageCover.HELD);
  });
 }
 private void show(int what){
  try{cover.show(page,what,what==PageCover.HELD&&chrome());broken=false;}catch(RuntimeException e){broken=true;cover.hide();}
 }
 private boolean chrome(){try{return service.getPackageManager().getApplicationInfo(CHROME,0).enabled;}catch(android.content.pm.PackageManager.NameNotFoundException|RuntimeException e){return false;}}
 /** Pauses the video that would go on playing under the cover. */
 private void quiet(){
  AudioManager audio=(AudioManager)service.getSystemService(Context.AUDIO_SERVICE);if(audio==null||!audio.isMusicActive())return;
  audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PAUSE));audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_MEDIA_PAUSE));
 }
 private AddressCheck.Browser bar(){return new AddressCheck.Browser(){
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
 /** For the settings card. */
 String status(){
  return (trust==YoutubeGuard.GOOD?"쇼츠 구분: 이 휴대폰에서 확인됨":trust==YoutubeGuard.BAD?"쇼츠 구분: 이 휴대폰에서는 되지 않아 유튜브 전체를 가려요 · 다시 시험하려면 아래 스위치를 켰다 끄세요":"쇼츠 구분: 아직 확인 전 · 삼성 브라우저에서 쇼츠를 한 번 열어 보세요")
   +"\n막은 쇼츠 "+shorts+"회 · 가린 화면 "+covers+"회"+(broken?" · 가림막을 띄우지 못했어요":"");
 }
 /** Counts and states only; never an address. */
 String diagnostics(){
  return "삼성 브라우저 유튜브: "+(guard.covered()?"가림 중 · ":"")+guard.note()+(broken?" · 가림막을 띄우지 못함":"")+"\n쇼츠 구분 "+(trust==YoutubeGuard.GOOD?"확인됨":trust==YoutubeGuard.BAD?"안 됨(전체 가림)":"확인 전")+" · 화면 확인 "+looks+"회"+(last==null?"":" (영상 높이가 폭의 "+last.tall+"%)")+(canLook!=null&&!canLook?" · 화면 캡처 권한 없음":"")+(lookError==0?"":" · 캡처 오류 "+lookError)+" · 주소 확인 "+checks+"회 중 "+reads+"회 읽음"+(check.showsPath()?"(전체 주소)":"")+" · 쇼츠 "+shorts+"회 · 가림 "+covers+"회";
 }
 private static long now(){return SystemClock.elapsedRealtime();}
}

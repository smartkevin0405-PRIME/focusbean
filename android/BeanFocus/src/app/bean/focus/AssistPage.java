package app.bean.focus;
import android.app.assist.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.service.voice.*;
import android.speech.*;
import java.util.ArrayDeque;

/**
 * The full address from Android itself: the phone's default assistant app may ask which page is open, and the
 * browser answers with it. Only the address is taken, and only while Samsung Browser shows YouTube; the page
 * content that comes along is dropped unread. Works only while the person has made this app the assistant.
 */
public class AssistPage extends VoiceInteractionService {
 private static final String CHECK="beanfocus_check",GEMINI="com.google.android.apps.bard";
 private static final long LIMIT=3500;private static final int NODES=400;
 private static final Handler main=new Handler(Looper.getMainLooper());
 private static AssistPage current;private static AddressCheck.Done waiting;private static String browser="";private static int round;private static long missingSince,triedAt;
 /** Where the last address came from, for the diagnostics. */
 static String source="아직 받은 적 없음";

 static boolean connected(){return current!=null;}
 /**
  * Android connects the chosen assistant when it is chosen and when the phone starts, but not after this app was
  * updated. Marking the service as "enabled" instead of "enabled by default", or back, changes nothing about it
  * and yet makes Android look at it again.
  */
 static void connect(Context c){
  long now=SystemClock.elapsedRealtime();if(connected()||!chosen(c)){missingSince=0;return;}
  if(missingSince==0){missingSince=now;return;}if(now-missingSince<4000||triedAt!=0&&now-triedAt<30000)return;triedAt=now;
  PackageManager pm=c.getPackageManager();ComponentName me=new ComponentName(c,AssistPage.class);
  boolean plain=pm.getComponentEnabledSetting(me)==PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
  pm.setComponentEnabledSetting(me,plain?PackageManager.COMPONENT_ENABLED_STATE_ENABLED:PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,PackageManager.DONT_KILL_APP);
 }
 static boolean chosen(Context c){try{return isActiveService(c,new ComponentName(c,AssistPage.class));}catch(RuntimeException e){return false;}}
 @Override public void onReady(){super.onReady();current=this;}
 @Override public void onShutdown(){if(current==this)current=null;super.onShutdown();}
 @Override public void onDestroy(){if(current==this)current=null;super.onDestroy();}

 /** Answers once, on the main thread; FAILED when Android or the browser says nothing in time. */
 static void ask(String pkg,AddressCheck.Done then){
  int mine=++round;waiting=then;browser=pkg;AssistPage s=current;
  if(s==null){source="어시스턴트로 연결되지 않음";answer(mine,"");return;}
  Bundle b=new Bundle();b.putInt(CHECK,mine);
  try{s.showSession(b,VoiceInteractionSession.SHOW_WITH_ASSIST);}catch(RuntimeException e){source="요청 실패 "+e.getClass().getSimpleName();answer(mine,"");return;}
  main.postDelayed(()->{if(mine==round&&waiting!=null){source="응답 없음";answer(mine,"");}},LIMIT);
 }
 static void cancel(){round++;waiting=null;}
 private static void answer(int mine,String address){
  if(mine!=round)return;AddressCheck.Done then=waiting;waiting=null;if(then!=null)then.result(AddressCheck.kind(address,true),address);
 }
 public static class Sessions extends VoiceInteractionSessionService {
  @Override public VoiceInteractionSession onNewSession(Bundle args){return new Page(this);}
 }
 static final class Page extends VoiceInteractionSession {
  private int asked;
  Page(Context c){super(c);}
  @Override public void onPrepareShow(Bundle args,int flags){setUiEnabled(false);} // nothing to show
  @Override public void onShow(Bundle args,int flags){
   super.onShow(args,flags);asked=args==null?0:args.getInt(CHECK);
   if(asked==0){hide();assistant();}
  }
  @Override public void onHandleAssist(Bundle data,AssistStructure page,AssistContent content){
   int mine=asked;asked=0;if(mine==0)return;String address="";
   if(page!=null&&page.getActivityComponent()!=null&&!browser.equals(page.getActivityComponent().getPackageName()))source="다른 앱이 앞에 있음";
   else{
    // Without an address from the browser Android fills in the one the browser was once started with.
    String given=content!=null&&content.isAppProvidedWebUri()&&content.getWebUri()!=null?content.getWebUri().toString():"",written=page==null?"":search(page);
    address=BrowserAddress.better(given,written);
    source=address.isEmpty()?content==null&&page==null?"화면 정보 없음":"화면 정보에 주소 없음":(address.equals(given)?"브라우저가 알려 준 주소":"페이지 정보 속 주소")+(BrowserAddress.hasPath(address)?"":"(도메인만)");
   }
   hide();String found=address;main.post(()->answer(mine,found));
  }
  /** The person called their assistant: this app has none, so the usual one opens. */
  private void assistant(){
   Intent open=getContext().getPackageManager().getLaunchIntentForPackage(GEMINI);if(open==null)open=new Intent(getContext(),MainActivity.class);
   try{getContext().startActivity(open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException ignored){}
  }
 }
 /** Chromium writes the address of the page into the first node of its page tree. The text below it is not read. */
 private static String search(AssistStructure page){
  ArrayDeque<AssistStructure.ViewNode> queue=new ArrayDeque<>();
  for(int i=0;i<page.getWindowNodeCount();i++)queue.add(page.getWindowNodeAt(i).getRootViewNode());
  for(int seen=0;seen<NODES&&!queue.isEmpty();seen++){
   AssistStructure.ViewNode n=queue.remove();Bundle extras=n.getExtras();CharSequence url=extras==null?null:extras.getCharSequence("url");
   if(url!=null&&BrowserAddress.known(url.toString()))return url.toString();
   if(BrowserAddress.field(n.getIdEntry())&&n.getText()!=null){String bar=BrowserAddress.clean(n.getText().toString());if(AddressCheck.full(bar))return bar;}
   for(int i=0;i<n.getChildCount();i++)queue.add(n.getChildAt(i));
  }
  return "";
 }
 /** Android wants every assistant app to name a speech recogniser. This one only says that it cannot. */
 public static class Ears extends RecognitionService {
  @Override protected void onStartListening(Intent i,Callback c){try{c.error(SpeechRecognizer.ERROR_CLIENT);}catch(RemoteException ignored){}}
  @Override protected void onCancel(Callback c){}
  @Override protected void onStopListening(Callback c){}
 }
}

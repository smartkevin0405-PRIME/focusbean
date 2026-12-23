package app.bean.focus;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.SystemClock;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * Samsung Internet Content Blocker API 1.0. The browser reads our filter list from
 * ShortsFilterProvider once the user turns BeanFocus on under its ad-blocker settings,
 * so Shorts are blocked inside the browser even when accessibility nodes are missing.
 */
final class SamsungContentBlocker {
 static final String ACTION_UPDATE="com.samsung.android.sbrowser.contentBlocker.ACTION_UPDATE";
 // Outbound browser settings action, not an intent-filter for a blocker activity.
 static final String ACTION_SETTING="com.samsung.android.sbrowser.contentBlocker.ACTION_SETTING";
 static final String[] BROWSERS={"com.sec.android.app.sbrowser","com.sec.android.app.sbrowser.beta"};
 // File preparation never holds the class monitor used by sync/browserChanged/openSettings.
 private static final Object FILTER_LOCK=new Object();
 private static final File[] filterFiles=new File[2];
 private static final byte[][] FILTER_BYTES={ShortsFilterRules.text(false).getBytes(StandardCharsets.UTF_8),ShortsFilterRules.text(true).getBytes(StandardCharsets.UTF_8)};
 private static int sent=-1;
 private static long sentAt;
 private static boolean lockSeen;
 private SamsungContentBlocker(){}

 /**
  * Tells Samsung Internet to re-read the list when Shorts blocking turns on/off (lock start/end too),
  * after the browser is installed or updated, and again every few hours.
  * This requests a filter refresh; it does not register the app or enable development mode.
  */
 static synchronized void sync(Context c){
  boolean active=Prefs.shorts(c),locked=FocusLock.active(c);long now=SystemClock.elapsedRealtime();
  // A lock start also asks for a fresh read, so "live" reflects the browser at that moment.
  boolean lockStarted=locked&&!lockSeen;lockSeen=locked;
  if(!lockStarted&&!ShortsFilterRules.announce(sent,active,sentAt,now))return;sent=active?1:0;sentAt=now;
  for(String pkg:BROWSERS){
   Intent update=new Intent(ACTION_UPDATE);update.setData(Uri.parse("package:"+c.getPackageName()));update.setPackage(pkg);
   try{c.sendBroadcast(update);}catch(RuntimeException ignored){}
  }
  Prefs.get(c).edit().putLong("samsung_blocker_notified_wall",System.currentTimeMillis()).apply();
 }
 /** Samsung Internet was installed or updated: announce the list again on the next sync. */
 static synchronized void browserChanged(String pkg){for(String b:BROWSERS)if(b.equals(pkg))sent=-1;}
 static boolean installed(Context c){for(String pkg:BROWSERS)if(settings(c,pkg)!=null)return true;return false;}
 static boolean openSettings(Context c){
  synchronized(SamsungContentBlocker.class){sent=-1;}sync(c);
  for(String pkg:BROWSERS){Intent i=settings(c,pkg);if(i==null)continue;try{c.startActivity(i);return true;}catch(RuntimeException ignored){}}
  return false;
 }
 private static Intent settings(Context c,String pkg){
  Intent i=new Intent(ACTION_SETTING);i.setPackage(pkg);i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
  try{return c.getPackageManager().resolveActivity(i,PackageManager.MATCH_DEFAULT_ONLY)==null?null:i;}catch(RuntimeException e){return null;}
 }
 /**
  * Lazily publishes one immutable file per state per process; ordinary reads never write.
  * Separate names keep an already-open ON descriptor intact when the next read needs OFF.
  * A fresh process replaces any old file once, so changed app rules cannot reuse stale bytes.
  */
 static File filterFile(Context c) throws IOException {
  int state=Prefs.shorts(c)?1:0;
  synchronized(FILTER_LOCK){
   File target=new File(c.getFilesDir(),"samsung_shorts_filters_"+(state==1?"on":"off")+".txt");
   File cached=filterFiles[state];
   if(target.equals(cached)&&cached.isFile())return cached;
   File temp=new File(target.getPath()+".tmp");
   try{
    try(OutputStream out=new FileOutputStream(temp)){out.write(FILTER_BYTES[state]);}
    Files.move(temp.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
    filterFiles[state]=target;
    return target;
   }finally{if(temp.exists())temp.delete();}
  }
 }
 /** Records only the time Samsung Internet itself last fetched the list. */
 static void served(Context c,String caller){
  // The provider is public, so other callers must not overwrite the browser's fetch time.
  for(String pkg:BROWSERS)if(pkg.equals(caller)){Prefs.get(c).edit().putLong("samsung_blocker_served_wall",System.currentTimeMillis()).apply();return;}
 }
 static String status(Context c){
  if(!installed(c))return "삼성 인터넷 차단 목록: 삼성 인터넷이 없거나 광고 차단 기능을 지원하지 않음";
  long at=Prefs.get(c).getLong("samsung_blocker_served_wall",0),told=Prefs.get(c).getLong("samsung_blocker_notified_wall",0),now=System.currentTimeMillis();
  String rules=Prefs.shorts(c)?"쇼츠 규칙 켜짐":"쇼츠 차단 꺼짐 · 쇼츠 규칙 없음";
  String notice=told>0?" · 마지막 알림 "+minutes(now,told)+"분 전":"";
  if(at<=0)return "삼성 인터넷 차단 목록: 아직 가져가지 않음 · "+rules+notice;
  return "삼성 인터넷 차단 목록: 삼성 인터넷이 "+minutes(now,at)+"분 전에 가져감 · "+rules+notice+(ShortsFilterRules.live(at,now)?" · 차단기 동작 중":" · 차단기 멈춤(최근 7시간 동안 안 가져감)");
 }
 /** Samsung Browser fetched the list recently, so its own filter blocks Shorts. */
 static boolean live(Context c){return ShortsFilterRules.live(Prefs.get(c).getLong("samsung_blocker_served_wall",0),System.currentTimeMillis());}
 /** Fetch/notice timestamps cannot reveal registration, development mode or current browser enablement. */
 static String diagnostics(Context c){return status(c)+"\n"+c.getString(R.string.samsung_blocker_development_hint);}
 private static long minutes(long now,long at){return Math.max(0,(now-at)/60000);}
}

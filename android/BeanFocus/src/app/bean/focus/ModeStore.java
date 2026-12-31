package app.bean.focus;
import android.content.*;
import android.os.Build;
import android.provider.Settings;

/** The chosen mode for Samsung Browser, what came of trying the modes, and whether the test bar is wanted. */
final class ModeStore {
 private static final String MODE="samsung_mode",COVER_ALL="samsung_youtube_all",RESULTS="samsung_mode_results",TEST="samsung_mode_test",CHROME="samsung_move_chrome";
 static final String ALLOW_CUT="app.bean.focus.ALLOW_CUT",SHOW="app.bean.focus.SHOW_MODES";
 private ModeStore(){}
 /** Earlier versions had one switch, "cover all of YouTube". */
 static ShortsMode mode(Context c){SharedPreferences p=Prefs.get(c);return ShortsMode.of(p.getString(MODE,p.getBoolean(COVER_ALL,false)?ShortsMode.COVER.id:ShortsMode.AUTO.id));}
 /** False during a focus lock, where a weaker mode would be a way round it. */
 static boolean choose(Context c,ShortsMode m){
  if(FocusLock.active(c))return false;
  Prefs.get(c).edit().putString(MODE,m.id).apply();SamsungYoutube.afresh(c);SiteCut.chosen(c);FocusService.reload();return true;
 }
 /** The bar over the browser; never during a lock. */
 static boolean testing(Context c){return Prefs.get(c).getBoolean(TEST,false)&&!FocusLock.active(c)&&Prefs.shorts(c);}
 static void testing(Context c,boolean on){Prefs.get(c).edit().putBoolean(TEST,on).apply();FocusService.reload();}
 static boolean moveToChrome(Context c){return Prefs.get(c).getBoolean(CHROME,false);}
 static void moveToChrome(Context c,boolean on){Prefs.get(c).edit().putBoolean(CHROME,on).apply();}

 static String results(Context c){return Prefs.get(c).getString(RESULTS,"");}
 static int result(Context c,ShortsMode m){return ModeResults.result(results(c),m);}
 static void mark(Context c,ShortsMode m,int result,String detail){Prefs.get(c).edit().putString(RESULTS,ModeResults.mark(results(c),m,result,detail)).apply();}

 static void write(Context c,BackupFormat.Sink out) throws java.io.IOException {out.setting(MODE,mode(c).id);out.setting(RESULTS,results(c));out.setting(CHROME,moveToChrome(c)?"1":"0");}
 static void restore(Context c,java.util.Map<String,String> saved){
  SharedPreferences.Editor e=Prefs.get(c).edit();
  if(saved.containsKey(RESULTS))e.putString(RESULTS,saved.get(RESULTS));
  if(saved.containsKey(CHROME))e.putBoolean(CHROME,"1".equals(saved.get(CHROME)));
  e.apply();if(saved.containsKey(MODE))choose(c,ShortsMode.of(saved.get(MODE)));
 }

 /** What the phone still needs before the chosen mode can work; empty when nothing is missing. */
 static String missing(Context c,ShortsMode m){
  if(m==ShortsMode.ASSIST)return Build.VERSION.SDK_INT<31?"Android 12부터 쓸 수 있는 모드예요":AssistPage.chosen(c)?"":"기본 디지털 어시스턴트 앱을 집중콩으로 바꿔 주세요";
  if(m==ShortsMode.CUT)return SiteCut.missing(c);
  return "";
 }
 /** Android's own page for the default assistant; its name and place differ from phone to phone. */
 static boolean openAssistantSettings(Context c){
  for(String page:new String[]{Settings.ACTION_VOICE_INPUT_SETTINGS,Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS,Settings.ACTION_SETTINGS})
   try{c.startActivity(new Intent(page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;}catch(RuntimeException ignored){}
  return false;
 }
 /** Opens the app at the mode card; the VPN question can only be asked from there. */
 static void openCard(Context c,String action){c.startActivity(new Intent(c,MainActivity.class).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));}
 static boolean openBrowser(Context c,String page){
  for(String pkg:SamsungContentBlocker.BROWSERS)
   try{c.startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(page)).setPackage(pkg).putExtra("com.android.browser.application_id",c.getPackageName()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return true;}catch(RuntimeException ignored){}
  return false;
 }
 private static String version(Context c,String pkg){try{return c.getPackageManager().getPackageInfo(pkg,0).versionName;}catch(android.content.pm.PackageManager.NameNotFoundException e){return "없음";}}
 /** Everything needed to judge a test from afar: versions, results, counts. No address, no title. */
 static String report(Context c){
  return "집중콩 모드 시험 결과\n앱 "+version(c,c.getPackageName())+" · Android "+Build.VERSION.RELEASE+" (SDK "+Build.VERSION.SDK_INT+") · 삼성 브라우저 "+version(c,SamsungContentBlocker.BROWSERS[0])
   +"\n지금 모드: "+mode(c).title()+"\n\n"+ModeResults.table(results(c))+"\n"+FocusService.diagnostics(c);
 }
}

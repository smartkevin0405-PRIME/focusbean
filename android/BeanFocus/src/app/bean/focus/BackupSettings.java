package app.bean.focus;
import android.content.*;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;

/**
 * The settings a backup carries. Left out on purpose: a running lock, its waiting times, what Android has
 * allowed, and everything measured on this phone only.
 */
final class BackupSettings {
 private static final String[] SWITCHES={"enabled","shorts","strict_locked_web","guard_locked_settings","block_other_profiles"},OPTIONS={"block_new_apps"};
 private BackupSettings(){}

 static void write(Context c,BackupFormat.Sink out) throws IOException {
  SharedPreferences p=Prefs.get(c);
  for(String key:SWITCHES)out.setting(key,p.getBoolean(key,true)?"1":"0");
  for(String key:OPTIONS)out.setting(key,p.getBoolean(key,false)?"1":"0");
  out.setting("lock_notice",p.getBoolean("lock_notice",true)?"1":"0");
  out.setting("games",BackupFormat.join(p.getStringSet("games",Collections.<String>emptySet())));
  out.setting("focus_goal",Integer.toString(FocusHistory.goal(c)));
  out.setting("focus_days",FocusHistory.saved(c));
  out.setting("schedules",p.getString("schedules",""));
  out.setting("pet_style",Integer.toString(p.getInt("pet_style",0)));
  out.setting("xp_next",Integer.toString(p.getInt("xp_next",8)));
  out.setting("pet_ms",Long.toString(p.getLong("pet_ms",0)));
  ModeStore.write(c,out);
 }

 /** Returns false and changes nothing during a focus lock. Values out of range are left as they are. */
 static boolean restore(Context c,Map<String,String> saved,LocalDateTime now){
  if(FocusLock.active(c))return false;
  FocusHistory.restore(c,saved.get("focus_days"),number(saved,"focus_goal",GoalRules.MIN_GOAL,GoalRules.MAX_GOAL,FocusHistory.goal(c)));
  if(saved.containsKey("schedules"))ScheduleStore.replace(c,saved.get("schedules"),now);
  SharedPreferences.Editor e=Prefs.get(c).edit();
  for(String[] keys:new String[][]{SWITCHES,OPTIONS,{"lock_notice"}})for(String key:keys){String v=saved.get(key);if("1".equals(v)||"0".equals(v))e.putBoolean(key,"1".equals(v));}
  if(saved.containsKey("games"))e.putStringSet("games",BackupFormat.split(saved.get("games")));
  int style=number(saved,"pet_style",0,3,-1),next=number(saved,"xp_next",0,15,-1);
  if(style>=0)e.putInt("pet_style",style);if(next>=0)e.putInt("xp_next",next);
  try{long total=Long.parseLong(String.valueOf(saved.get("pet_ms")));if(total>=0)e.putLong("pet_ms",total);}catch(NumberFormatException ignored){}
  e.apply();ModeStore.restore(c,saved);return true;
 }
 private static int number(Map<String,String> saved,String key,int min,int max,int fallback){
  try{int v=Integer.parseInt(String.valueOf(saved.get(key)));if(v>=min&&v<=max)return v;}catch(NumberFormatException ignored){}return fallback;
 }
}

package app.bean.focus;
import android.content.Context;
import android.content.SharedPreferences;
import java.time.*;
import java.util.*;

/**
 * Records how long focus locks actually ran. The amount comes from the lock's own countdown, so
 * it stays correct when the screen is off or this process was not running.
 */
final class FocusHistory {
 private static final long WRITE_EVERY=60000;

 static int goal(Context c){return Prefs.get(c).getInt("focus_goal",GoalRules.DEFAULT_GOAL);}

 static boolean setGoal(Context c,int minutes){
  if(minutes<GoalRules.MIN_GOAL||minutes>GoalRules.MAX_GOAL)return false;
  sync(c);TreeMap<LocalDate,GoalRules.Day> days=GoalRules.parse(Prefs.get(c).getString("focus_days",""));
  GoalRules.Day today=days.get(LocalDate.now());if(today!=null)today.goal=minutes;
  Prefs.get(c).edit().putInt("focus_goal",minutes).putString("focus_days",GoalRules.serialize(days)).apply();return true;
 }

 /** Saves the current lock's progress. FocusLock calls this before it replaces or clears a lock. */
 static void sync(Context c){update(c,0);}

 /** Periodic save that avoids rewriting the preferences every beat. */
 static void beat(Context c){update(c,WRITE_EVERY);}

 /** Saved totals plus the part of the current lock that is not saved yet. */
 static TreeMap<LocalDate,GoalRules.Day> days(Context c){
  SharedPreferences p=Prefs.get(c);TreeMap<LocalDate,GoalRules.Day> days=GoalRules.parse(p.getString("focus_days",""));
  long total=total(c),credited=credited(p),start=p.getLong("lock_start_wall",0);
  if(start>0&&total>credited)GoalRules.add(days,start+credited,start+total,ZoneId.systemDefault(),goal(c));
  return days;
 }

 /** All saved days, including the running lock up to now. */
 static String saved(Context c){sync(c);return Prefs.get(c).getString("focus_days","");}

 /** Replaces the history with that of a backup; what ran before is not added on top. */
 static void restore(Context c,String days,int goal){
  sync(c);SharedPreferences.Editor e=Prefs.get(c).edit().putInt("focus_goal",goal);
  if(days!=null)e.putString("focus_days",GoalRules.serialize(GoalRules.parse(days)));
  e.apply();
 }

 private static long total(Context c){
  long duration=Prefs.get(c).getLong("lock_duration",0);
  return duration<=0?0:duration-FocusLock.remaining(c);
 }

 private static long credited(SharedPreferences p){
  return p.getString("lock_id","").equals(p.getString("focus_credit_id",""))?p.getLong("focus_credit_ms",0):0;
 }

 private static void update(Context c,long minimum){
  SharedPreferences p=Prefs.get(c);String id=p.getString("lock_id","");long start=p.getLong("lock_start_wall",0);
  if(id.isEmpty()||start<=0)return;
  long total=total(c),credited=credited(p),duration=p.getLong("lock_duration",0);
  if(total<=credited||(total<duration&&total-credited<minimum))return;
  TreeMap<LocalDate,GoalRules.Day> days=GoalRules.parse(p.getString("focus_days",""));
  GoalRules.add(days,start+credited,start+total,ZoneId.systemDefault(),goal(c));
  p.edit().putString("focus_days",GoalRules.serialize(days)).putString("focus_credit_id",id).putLong("focus_credit_ms",total).apply();
 }
}

package app.bean.focus;
import android.content.Context;
import java.time.*;
import java.util.*;

/** Saved schedules and the one place that starts a lock from them. */
final class ScheduleStore {
 enum Saved {LOCKED,INVALID,OK,FROM_NEXT_TIME}

 static List<ScheduleRules.Entry> load(Context c){return ScheduleRules.parse(Prefs.get(c).getString("schedules",""));}

 private static Set<String> used(Context c){return new HashSet<>(Prefs.get(c).getStringSet("schedule_used",new HashSet<String>()));}

 /**
  * Adds or replaces (same id) a schedule. A window that is already open is marked used, so saving
  * can never lock the phone on the spot. What ran under the old times no longer counts: a schedule
  * moved to later today starts today.
  */
 static Saved save(Context c,ScheduleRules.Entry entry,LocalDateTime now){
  if(FocusLock.active(c))return Saved.LOCKED;
  List<ScheduleRules.Entry> entries=load(c);int at=index(entries,entry.id);
  if(!entry.valid()||(at<0&&entries.size()>=ScheduleRules.MAX_ENTRIES))return Saved.INVALID;
  if(at<0)entries.add(entry);else entries.set(at,entry);
  Set<String> used=ScheduleRules.prune(used(c),now.toLocalDate());used.removeIf(key->key.startsWith(entry.id+"@"));
  List<ScheduleRules.Due> open=ScheduleRules.open(entry,now);for(ScheduleRules.Due d:open)used.add(d.key);
  Prefs.get(c).edit().putString("schedules",ScheduleRules.serialize(entries)).putStringSet("schedule_used",used).apply();
  return open.isEmpty()?Saved.OK:Saved.FROM_NEXT_TIME;
 }

 /** Takes over the schedules of a backup. Like saving, this never locks on the spot. */
 static boolean replace(Context c,String saved,LocalDateTime now){
  if(FocusLock.active(c))return false;
  List<ScheduleRules.Entry> entries=ScheduleRules.parse(saved);
  Prefs.get(c).edit().putString("schedules",ScheduleRules.serialize(entries)).putStringSet("schedule_used",withOpen(new HashSet<String>(),entries,now)).apply();return true;
 }

 private static Set<String> withOpen(Set<String> used,List<ScheduleRules.Entry> entries,LocalDateTime now){
  for(ScheduleRules.Entry e:entries)for(ScheduleRules.Due d:ScheduleRules.open(e,now))used.add(d.key);
  return used;
 }

 /**
  * Ends the lock early after the wait. A window that is open now counts as used, whichever lock was
  * released; otherwise the next tick would lock again at once.
  */
 static boolean release(Context c){return release(c,LocalDateTime.now());}
 static boolean release(Context c,LocalDateTime now){
  boolean early=FocusLock.active(c);if(!FocusLock.release(c))return false;
  if(early)Prefs.get(c).edit().putStringSet("schedule_used",withOpen(ScheduleRules.prune(used(c),now.toLocalDate()),load(c),now)).apply();
  return true;
 }

 static boolean delete(Context c,long id){
  if(FocusLock.active(c))return false;
  List<ScheduleRules.Entry> entries=load(c);int at=index(entries,id);if(at<0)return false;
  entries.remove(at);Prefs.get(c).edit().putString("schedules",ScheduleRules.serialize(entries)).apply();return true;
 }

 private static int index(List<ScheduleRules.Entry> entries,long id){for(int i=0;i<entries.size();i++)if(entries.get(i).id==id)return i;return -1;}

 /**
  * Starts the lock for an open window and returns its minutes, else 0. Each window starts at most
  * one lock, so an early release is not undone. While another lock runs the window stays unused and
  * its remainder is locked when that lock runs out.
  */
 static int tick(Context c){return tick(c,LocalDateTime.now());}
 static int tick(Context c,LocalDateTime now){
  List<ScheduleRules.Entry> entries=load(c);if(entries.isEmpty()||FocusLock.active(c))return 0;
  Set<String> used=used(c);ScheduleRules.Due due=ScheduleRules.due(entries,now,used);
  if(due==null||!FocusLock.start(c,due.minutes))return 0;
  // The longest window was chosen, so this lock covers every other open one too.
  Prefs.get(c).edit().putStringSet("schedule_used",withOpen(ScheduleRules.prune(used,now.toLocalDate()),entries,now)).apply();return due.minutes;
 }

 /** Wall-clock milliseconds at which the phone must be awake for a schedule, or -1. */
 static long wakeAt(Context c){return wakeAt(c,LocalDateTime.now(),ZoneId.systemDefault());}
 static long wakeAt(Context c,LocalDateTime now,ZoneId zone){
  List<ScheduleRules.Entry> entries=load(c);if(entries.isEmpty())return -1;
  // A lock counts elapsed time and the alarm wall-clock time, so ask for one second after its end.
  long left=FocusLock.remaining(c);LocalDateTime lockEnd=left>0?now.plus(Duration.ofMillis(left+1000)):null;
  LocalDateTime at=ScheduleRules.wake(entries,now,lockEnd,used(c));
  return at==null?-1:at.atZone(zone).toInstant().toEpochMilli();
 }
}

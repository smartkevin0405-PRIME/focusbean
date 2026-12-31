package app.bean.focus;
import android.content.Context;
import android.os.SystemClock;
import java.time.*;
import java.util.*;
/** What a backup carries over, and what it must never touch. */
public class BackupSettingsTest {
 static int n;
 static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
 static final long MINUTE=60000;
 static Map<String,String> write(Context c) throws Exception {
  Map<String,String> out=new LinkedHashMap<>();
  BackupSettings.write(c,new BackupFormat.Sink(){public void setting(String k,String v){out.put(k,v);}public void row(BackupFormat.Table t,String[] v){}});return out;
 }
 static long total(Context c){long ms=0;for(GoalRules.Day d:FocusHistory.days(c).values())ms+=d.ms;return ms;}
 public static void main(String[] args) throws Exception {
  Context c=new Context();LocalDateTime monday=LocalDateTime.of(2026,12,21,9,0);
  FocusHistory.setGoal(c,90);Prefs.get(c).edit().putStringSet("games",new HashSet<>(Arrays.asList("g.one","g.two"))).putBoolean("shorts",false).putBoolean("lock_notice",false).putInt("pet_style",2).putInt("xp_next",11).putLong("pet_ms",7).apply();
  ScheduleStore.save(c,new ScheduleRules.Entry(7,1,9*60,50,true),monday.minusHours(1));
  FocusLock.start(c,30);SystemClock.now+=20*MINUTE;
  Map<String,String> saved=write(c);
  check(GoalRules.parse(saved.get("focus_days")).values().stream().mapToLong(d->d.ms).sum()==20*MINUTE,"the running lock is counted up to now");
  for(String key:saved.keySet())check(!key.startsWith("lock_")&&!key.startsWith("delay")&&!key.startsWith("remove")||key.equals("lock_notice"),"no lock state in the file: "+key);
  check(!BackupSettings.restore(c,saved,monday)&&FocusLock.active(c),"not during a lock");
  SystemClock.now+=30*MINUTE;
  // The state after a reinstall, or simply other settings.
  FocusHistory.setGoal(c,10);ScheduleStore.delete(c,7);Prefs.get(c).edit().putStringSet("games",new HashSet<String>()).putBoolean("shorts",true).putBoolean("lock_notice",true).putInt("pet_style",0).putInt("xp_next",8).putLong("pet_ms",0).apply();
  check(BackupSettings.restore(c,saved,monday.plusMinutes(5)),"restored");
  check(total(c)==20*MINUTE,"history is replaced, not added up");FocusHistory.sync(c);check(total(c)==20*MINUTE,"a finished lock is not counted again");
  check(FocusHistory.goal(c)==90&&Prefs.get(c).getStringSet("games",null).size()==2&&!Prefs.get(c).getBoolean("shorts",true)&&!Prefs.get(c).getBoolean("lock_notice",true),"goal, games and switches");
  check(Prefs.get(c).getInt("pet_style",0)==2&&Prefs.get(c).getInt("xp_next",0)==11&&Prefs.get(c).getLong("pet_ms",0)==7,"growth settings");
  check(ScheduleStore.load(c).size()==1&&ScheduleStore.tick(c,monday.plusMinutes(5))==0,"a restored schedule never locks on the spot");
  check(ScheduleStore.tick(c,monday.plusDays(7))==50,"but starts next time");SystemClock.now+=50*MINUTE;
  check(write(c).equals(write(c)),"writing changes nothing");
  Map<String,String> bad=new HashMap<>();bad.put("focus_goal","5");bad.put("pet_style","9");bad.put("xp_next","x");bad.put("pet_ms","-1");bad.put("shorts","2");
  check(BackupSettings.restore(c,bad,monday)&&FocusHistory.goal(c)==90&&Prefs.get(c).getInt("pet_style",0)==2&&Prefs.get(c).getInt("xp_next",0)==11&&Prefs.get(c).getLong("pet_ms",0)==7&&!Prefs.get(c).getBoolean("shorts",true)&&ScheduleStore.load(c).size()==1,"values out of range are ignored");
  System.out.println("Backup settings: "+n+" checks passed (in-memory Android API fakes)");
 }
}

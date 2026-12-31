package app.bean.focus;
import android.content.Context;
import android.os.SystemClock;
import java.time.*;
import java.util.*;
public class FocusPlanStateTest {
 static int n;
 static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
 static long total(Context c){long ms=0;for(GoalRules.Day d:FocusHistory.days(c).values())ms+=d.ms;return ms;}
 static final long MINUTE=60000;
 public static void main(String[] args){
  Context c=new Context();
  check(total(c)==0,"no history at first");
  FocusLock.start(c,50);SystemClock.now+=20*MINUTE;
  check(total(c)==20*MINUTE,"running lock is counted without saving");
  FocusHistory.beat(c);FocusHistory.beat(c);
  check(total(c)==20*MINUTE,"saving twice does not count twice");
  SystemClock.now+=60*MINUTE;
  check(total(c)==50*MINUTE,"never more than the lock length");
  FocusLock.start(c,25);
  check(total(c)==50*MINUTE,"finished lock is saved before the next one starts");
  FocusLock.request(c);SystemClock.now+=10*MINUTE;
  check(FocusLock.release(c),"release after waiting");
  SystemClock.now+=60*MINUTE;FocusHistory.sync(c);
  check(total(c)==60*MINUTE,"early release counts only the time locked");
  check(FocusHistory.setGoal(c,30)&&FocusHistory.goal(c)==30,"goal saved");
  check(!FocusHistory.setGoal(c,5)&&!FocusHistory.setGoal(c,601),"goal limits");

  LocalDateTime monday=LocalDateTime.of(2026,12,21,9,0);
  ScheduleRules.Entry e=new ScheduleRules.Entry(7,1,9*60,50,true);
  check(ScheduleStore.save(c,e,monday.plusMinutes(5))==ScheduleStore.Saved.FROM_NEXT_TIME,"saving inside the window");
  check(ScheduleStore.tick(c,monday.plusMinutes(5))==0&&!FocusLock.active(c),"saving never locks on the spot");
  check(ScheduleStore.tick(c,monday.plusDays(7).minusMinutes(1))==0,"not early");
  check(ScheduleStore.tick(c,monday.plusDays(7).plusMinutes(10))==40&&FocusLock.active(c),"starts the remainder");
  check(ScheduleStore.save(c,e,monday)==ScheduleStore.Saved.LOCKED&&!ScheduleStore.delete(c,7),"no edits during a lock");
  FocusLock.request(c);SystemClock.now+=10*MINUTE;FocusLock.release(c);
  check(ScheduleStore.tick(c,monday.plusDays(7).plusMinutes(20))==0,"early release is not undone");
  LocalDateTime third=monday.plusDays(14);
  FocusLock.start(c,20);
  check(ScheduleStore.tick(c,third)==0,"waits while another lock runs");
  SystemClock.now+=20*MINUTE;
  check(ScheduleStore.tick(c,third.plusMinutes(20))==30,"then locks what is left");
  SystemClock.now+=30*MINUTE;
  check(ScheduleStore.delete(c,7)&&ScheduleStore.load(c).isEmpty(),"delete");
  ScheduleStore.save(c,new ScheduleRules.Entry(8,1,9*60,30,true),monday.minusHours(1));
  ScheduleStore.save(c,new ScheduleRules.Entry(9,1,9*60,90,true),monday.minusHours(1));
  check(ScheduleStore.tick(c,monday.plusDays(21))==90,"overlap locks the longest");
  FocusLock.request(c);SystemClock.now+=10*MINUTE;FocusLock.release(c);
  check(ScheduleStore.tick(c,monday.plusDays(21).plusMinutes(10))==0,"the covered window does not relock");
  // A phone that sleeps from 08:00 and is woken only by the alarm.
  check(ScheduleStore.delete(c,8)&&ScheduleStore.delete(c,9)&&ScheduleStore.wakeAt(c)==-1,"no schedule, no alarm");
  ZoneId zone=ZoneId.of("Asia/Seoul");LocalDateTime nine=monday.plusDays(28);long before=total(c);
  ScheduleStore.save(c,new ScheduleRules.Entry(10,1,9*60,50,true),nine.minusHours(1));
  long alarm=ScheduleStore.wakeAt(c,nine.minusHours(1),zone);
  check(alarm==nine.atZone(zone).toInstant().toEpochMilli(),"alarm at the start");
  check(ScheduleStore.tick(c,LocalDateTime.ofInstant(Instant.ofEpochMilli(alarm),zone))==50,"the alarm starts the full lock");
  SystemClock.now+=60*MINUTE;
  check(total(c)-before==50*MINUTE,"a phone left alone gets the full time");
  System.out.println("Focus history and schedules: "+n+" checks passed (in-memory Android API fakes)");
 }
}

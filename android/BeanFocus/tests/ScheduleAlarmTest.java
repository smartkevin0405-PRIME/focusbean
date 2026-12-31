package app.bean.focus;
import android.app.AlarmManager;
import android.content.*;
import android.os.SystemClock;
import android.widget.Toast;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
/** The alarm around the schedule rules: set once per change, and never a lock that could not block. */
public class ScheduleAlarmTest {
 static int n;
 static final Context c=new Context();static final AlarmManager alarms=c.getSystemService(AlarmManager.class);
 static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
 /** Every day at this time; written directly because saving an open window marks it as used. */
 static void daily(LocalDateTime start,int minutes){
  ScheduleRules.Entry e=new ScheduleRules.Entry(1,127,start.getHour()*60+start.getMinute(),minutes,true);
  Prefs.get(c).edit().putString("schedules",ScheduleRules.serialize(Collections.singletonList(e))).putStringSet("schedule_used",new HashSet<String>()).apply();
 }
 static long wall(LocalDateTime t){return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();}
 static void ring(){new ScheduleAlarm().onReceive(c,new Intent(c,ScheduleAlarm.class));}
 public static void main(String[] args){
  FocusService.on=true;ScheduleAlarm.sync(c);ScheduleAlarm.sync(c);
  check(alarms.cancels==1&&alarms.exact==0,"nothing scheduled: an old alarm is cleared once");
  LocalDateTime later=LocalDateTime.now().plusHours(2).truncatedTo(ChronoUnit.MINUTES);
  daily(later,50);ScheduleAlarm.sync(c);ScheduleAlarm.sync(c);
  check(alarms.exact==1&&alarms.at==wall(later),"one exact alarm per change");
  check(alarms.type==AlarmManager.RTC_WAKEUP,"the alarm wakes a sleeping phone");
  alarms.deny=true;daily(later.plusMinutes(30),50);ScheduleAlarm.sync(c);alarms.deny=false;
  check(alarms.inexact==1&&alarms.at==wall(later.plusMinutes(30)),"an inexact alarm when exact ones are switched off");
  FocusService.on=false;ScheduleAlarm.sync(c);
  check(alarms.cancels==2,"no alarm while accessibility is off");
  daily(LocalDateTime.now().minusMinutes(10),50);ring();
  check(!FocusLock.active(c)&&Toast.shown==0,"no lock while nothing could be blocked");
  FocusService.on=true;ring();
  check(FocusLock.remaining(c)>=39*60000L&&FocusLock.remaining(c)<=40*60000L,"the alarm locks the rest of the open window");
  check(FocusService.reloads==1&&Toast.shown==1,"service and user are told once");
  check(alarms.at>System.currentTimeMillis()+20*3600000L,"tomorrow's window is next");
  daily(LocalDateTime.now().plusMinutes(30),50);int before=alarms.exact;
  for(int i=0;i<5;i++){SystemClock.now+=3;ScheduleAlarm.sync(c);}
  check(alarms.exact==before+1,"small clock differences do not set the alarm again");
  check(Math.abs(alarms.at-(System.currentTimeMillis()+FocusLock.remaining(c)+1000))<1500,"a window opening during a lock waits for its end");
  SystemClock.now+=60*60000L;LockNotice.allowed=true;int toasts=Toast.shown;daily(LocalDateTime.now().minusMinutes(1),30);ring();
  check(FocusLock.active(c)&&LockNotice.shown==1&&Toast.shown==toasts,"a notification takes the place of the short message");
  check(ScheduleAlarm.diagnostics(c).contains("다음 ")&&ScheduleAlarm.diagnostics(c).contains("마지막으로 울림"),"diagnostics show both times");
  System.out.println("Schedule alarm: "+n+" checks passed (Android API fakes, not a device test)");
 }
}

package app.bean.focus;
import android.app.*;
import android.content.*;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Wakes the phone when a scheduled lock is due. The service's two-second timer stops while the
 * phone sleeps, so with the screen off a schedule would otherwise start late or not at all.
 */
public class ScheduleAlarm extends BroadcastReceiver {
 private static final long UNKNOWN=0,NONE=-1;
 // What this process last asked Android for. A new process starts at UNKNOWN and sets it again.
 private static long armed=UNKNOWN;

 @Override public void onReceive(Context c,Intent intent){
  armed=UNKNOWN; // The alarm that woke us is used up.
  Prefs.get(c).edit().putLong("schedule_alarm_rang",System.currentTimeMillis()).apply();
  if(FocusService.allowed(c))start(c);
  sync(c);
 }

 /** Starts the lock of a window that is open now. Used by the alarm, the service and the open app. */
 static void start(Context c){
  int minutes=ScheduleStore.tick(c);if(minutes<=0)return;
  FocusService.reload();
  Toast.makeText(c,"집중콩 · 예약 집중 잠금 "+minutes+"분 시작"+(ShortcutCheck.check(c).registered?"\n접근성 바로가기를 꺼 주세요":""),Toast.LENGTH_LONG).show();
 }

 /** Keeps the single alarm on the next due moment. Called on every beat; Android is only asked on a change. */
 static void sync(Context c){
  long at=FocusService.allowed(c)?ScheduleStore.wakeAt(c):NONE;
  // The end of a running lock is estimated anew each time, so it moves by a few milliseconds.
  if(at==armed||at>0&&armed>0&&Math.abs(at-armed)<2000)return;
  AlarmManager alarms=c.getSystemService(AlarmManager.class);
  PendingIntent ring=PendingIntent.getBroadcast(c,2,new Intent(c,ScheduleAlarm.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  if(at==NONE)alarms.cancel(ring);
  else try{alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,ring);}
  // On Android 12 the user can turn exact alarms off. A late alarm is still better than none.
  catch(SecurityException e){alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,ring);}
  armed=at;
 }

 static String diagnostics(Context c){
  long rang=Prefs.get(c).getLong("schedule_alarm_rang",0);
  return "예약 알람: "+(armed==UNKNOWN?"아직 맞추지 않음":armed==NONE?"예약 없음":"다음 "+time(armed))+(rang>0?" · 마지막으로 울림 "+time(rang):"");
 }
 private static String time(long wall){return new SimpleDateFormat("MM-dd HH:mm:ss",Locale.ROOT).format(new Date(wall));}
}

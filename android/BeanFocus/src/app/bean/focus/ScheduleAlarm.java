package app.bean.focus;
import android.content.*;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * Wakes the phone when a scheduled lock is due. The service's two-second timer stops while the
 * phone sleeps, so with the screen off a schedule would otherwise start late or not at all.
 */
public class ScheduleAlarm extends BroadcastReceiver {
 private static final WakeAlarm alarm=new WakeAlarm(2,ScheduleAlarm.class);

 @Override public void onReceive(Context c,Intent intent){
  alarm.rang();
  Prefs.get(c).edit().putLong("schedule_alarm_rang",System.currentTimeMillis()).apply();
  if(FocusService.allowed(c))start(c);
  sync(c);
 }

 /** Starts the lock of a window that is open now. Used by the alarm, the service and the open app. */
 static void start(Context c){
  int minutes=ScheduleStore.tick(c);if(minutes<=0)return;
  FocusService.reload();
  boolean shortcut=ShortcutCheck.check(c).registered;
  if(!LockNotice.started(c,minutes,shortcut))Toast.makeText(c,"집중콩 · 예약 집중 잠금 "+minutes+"분 시작"+(shortcut?"\n접근성 바로가기를 꺼 주세요":""),Toast.LENGTH_LONG).show();
 }

 /** Keeps the single alarm on the next due moment. */
 static void sync(Context c){alarm.set(c,FocusService.allowed(c)?ScheduleStore.wakeAt(c):WakeAlarm.NONE);}

 static String diagnostics(Context c){
  long rang=Prefs.get(c).getLong("schedule_alarm_rang",0),armed=alarm.armed();
  return "예약 알람: "+(armed==WakeAlarm.UNKNOWN?"아직 맞추지 않음":armed==WakeAlarm.NONE?"예약 없음":"다음 "+time(armed))+(rang>0?" · 마지막으로 울림 "+time(rang):"");
 }
 private static String time(long wall){return new SimpleDateFormat("MM-dd HH:mm:ss",Locale.ROOT).format(new Date(wall));}
}

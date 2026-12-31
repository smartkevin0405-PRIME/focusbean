package app.bean.focus;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.time.*;
import java.util.*;

/**
 * Notifications for a scheduled lock that starts and for any lock that runs out. An alarm wakes the
 * phone for the end, because the service's own timer stops while the phone sleeps.
 */
public class LockNotice extends BroadcastReceiver {
 static final int ASK=72;
 private static final String CHANNEL="focus_lock",ON="lock_notice",ASKED="lock_notice_asked",PERMISSION="android.permission.POST_NOTIFICATIONS";
 private static final int ID=1;
 private static final WakeAlarm alarm=new WakeAlarm(3,LockNotice.class);

 @Override public void onReceive(Context c,Intent intent){alarm.rang();tick(c);}

 /** Announces a lock that has run out and keeps the alarm on the end of the running one. */
 static void tick(Context c){
  long now=System.currentTimeMillis(),end=LockEnd.at(c,now);int minutes=LockEnd.take(c,now);
  boolean on=(minutes>0||end>0)&&ready(c);
  if(minutes>0&&on)ended(c,minutes);
  alarm.set(c,on&&end>0?end:WakeAlarm.NONE);
 }

 static boolean wanted(Context c){return Prefs.get(c).getBoolean(ON,true);}
 private static boolean permitted(Context c){
  NotificationManager m=c.getSystemService(NotificationManager.class);if(m==null||!m.areNotificationsEnabled())return false;
  NotificationChannel channel=m.getNotificationChannel(CHANNEL);return channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
 }
 /** Wanted in the app and allowed by Android. */
 static boolean ready(Context c){return wanted(c)&&permitted(c);}

 /** Switches the notices on or off. When Android does not allow them, asks or opens its settings. */
 static void set(Activity a,boolean on){
  Prefs.get(a).edit().putBoolean(ON,on).apply();
  if(!on||permitted(a))return;
  // Android shows its question only while the answer is still open; after that only its settings help.
  if(Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(PERMISSION)!=PackageManager.PERMISSION_GRANTED&&(!Prefs.get(a).getBoolean(ASKED,false)||a.shouldShowRequestPermissionRationale(PERMISSION)))ask(a);
  // The settings guard would close that page again during a lock.
  else if(FocusLock.active(a))android.widget.Toast.makeText(a,"잠금이 끝난 뒤 안드로이드 설정에서 집중콩 알림을 허용해 주세요",android.widget.Toast.LENGTH_LONG).show();
  else a.startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,a.getPackageName()));
 }
 /** Asks once, at the first lock or schedule, when it is clear what the notices are for. */
 static void offer(Activity a){if(Build.VERSION.SDK_INT>=33&&wanted(a)&&!permitted(a)&&!Prefs.get(a).getBoolean(ASKED,false))ask(a);}
 private static void ask(Activity a){Prefs.get(a).edit().putBoolean(ASKED,true).apply();a.requestPermissions(new String[]{PERMISSION},ASK);}

 /** Returns false when no notification could be shown, so the caller can say it another way. */
 static boolean started(Context c,int minutes,boolean shortcut){
  if(!ready(c))return false;
  LocalTime end=LocalTime.now().plusMinutes(minutes);
  return show(c,"예약 집중 잠금 시작 · "+minutes+"분",ScheduleRules.clock(end.getHour()*60+end.getMinute())+"에 끝나요."+(shortcut?" 접근성 바로가기를 꺼 주세요.":""));
 }
 private static void ended(Context c,int minutes){
  TreeMap<LocalDate,GoalRules.Day> days=FocusHistory.days(c);LocalDate today=LocalDate.now();GoalRules.Day day=days.get(today);
  show(c,"집중 잠금이 끝났어요",minutes+"분 동안 잠갔어요. 오늘 "+(day==null?0:day.ms/60000)+"분 / 목표 "+FocusHistory.goal(c)+"분"+(GoalRules.met(days,today)?" · 달성!":""));
 }
 /** The start of a lock that was released early is no longer true. */
 static void clear(Context c){NotificationManager m=c.getSystemService(NotificationManager.class);if(m!=null)m.cancel(ID);}

 private static boolean show(Context c,String title,String text){
  NotificationManager m=c.getSystemService(NotificationManager.class);
  m.createNotificationChannel(new NotificationChannel(CHANNEL,"집중 잠금 시작·종료",NotificationManager.IMPORTANCE_DEFAULT));
  PendingIntent open=PendingIntent.getActivity(c,4,new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  try{m.notify(ID,new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.notice).setColor(0xFF24745C).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).setCategory(Notification.CATEGORY_STATUS).build());return true;}
  catch(RuntimeException e){return false;}
 }
}

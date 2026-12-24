package android.app;
/** Remembers the last request. deny copies Android 12 with exact alarms switched off by the user. */
public class AlarmManager {
 public static final int RTC_WAKEUP=0;
 public int exact,inexact,cancels,type=-1;public long at=-1;public boolean deny;
 public void setExactAndAllowWhileIdle(int type,long at,PendingIntent ring){if(deny)throw new SecurityException();exact++;this.type=type;this.at=at;}
 public void setAndAllowWhileIdle(int type,long at,PendingIntent ring){inexact++;this.type=type;this.at=at;}
 public void cancel(PendingIntent ring){cancels++;at=-1;}
}

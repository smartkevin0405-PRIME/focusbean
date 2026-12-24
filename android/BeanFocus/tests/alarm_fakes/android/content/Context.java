package android.content;
public class Context {
 private final android.app.AlarmManager alarms=new android.app.AlarmManager();
 public Object getContentResolver(){return null;}
 public <T> T getSystemService(Class<T> type){return type.cast(alarms);}
}

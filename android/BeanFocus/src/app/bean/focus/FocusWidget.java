package app.bean.focus;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import android.widget.RemoteViews;
import java.time.LocalDate;
import java.util.*;

/**
 * Home screen widget: the pet, today's focus time, the streak and the lock countdown. The start
 * button opens the app's duration dialog; a single tap never locks by itself.
 */
public class FocusWidget extends AppWidgetProvider {
 static final String START_LOCK="app.bean.focus.START_LOCK";
 private static final long CHECK_EVERY=15000;
 private static long checkedAt;private static String shown="";private static boolean shownLocked;

 @Override public void onUpdate(Context c,AppWidgetManager manager,int[] ids){shown="";refresh(c,true);}

 /** Redraws only when something visible changed. Cheap enough for the service beat. */
 static void refresh(Context c,boolean now){
  boolean locked=FocusLock.active(c);long time=SystemClock.elapsedRealtime();
  if(!now&&locked==shownLocked&&time-checkedAt<CHECK_EVERY)return;
  checkedAt=time;shownLocked=locked;
  AppWidgetManager manager=AppWidgetManager.getInstance(c);if(manager==null)return;
  int[] ids=manager.getAppWidgetIds(new ComponentName(c,FocusWidget.class));if(ids.length==0){shown="";return;}
  TreeMap<LocalDate,GoalRules.Day> days=FocusHistory.days(c);LocalDate today=LocalDate.now();
  GoalRules.Day day=days.get(today);long minutes=day==null?0:day.ms/60000;int goal=FocusHistory.goal(c),streak=GoalRules.streak(days,today);
  String notice=ConnectionNotice.widget(FocusService.needed(c),FocusService.allowed(c));
  String state=notice+"|"+today+"|"+minutes+"|"+goal+"|"+streak+"|"+locked+"|"+(locked?Prefs.get(c).getString("lock_id",""):"")+"|"+GrowthTracker.xp(c)+"|"+Prefs.get(c).getInt("pet_style",0)+"|"+Arrays.toString(ids);
  if(state.equals(shown))return;shown=state;
  RemoteViews views=new RemoteViews(c.getPackageName(),R.layout.widget_focus);
  views.setImageViewBitmap(R.id.widget_pet,pet(c));
  views.setTextViewText(R.id.widget_today,"오늘 "+minutes+" / "+goal+"분");
  views.setProgressBar(R.id.widget_progress,goal,(int)Math.min(goal,minutes),false);
  views.setTextViewText(R.id.widget_streak,!notice.isEmpty()?notice:streak>0?"연속 "+streak+"일 달성 중":"오늘 목표부터 시작해요");
  views.setTextColor(R.id.widget_streak,notice.isEmpty()?0xFF555555:0xFFB3261E);
  views.setViewVisibility(R.id.widget_start,locked?View.GONE:View.VISIBLE);
  views.setViewVisibility(R.id.widget_timer,locked?View.VISIBLE:View.GONE);
  if(locked){views.setChronometer(R.id.widget_timer,SystemClock.elapsedRealtime()+FocusLock.remaining(c),"잠금 중 · %s",true);views.setChronometerCountDown(R.id.widget_timer,true);}
  views.setOnClickPendingIntent(R.id.widget_root,open(c,null,0));
  views.setOnClickPendingIntent(R.id.widget_start,open(c,START_LOCK,1));
  manager.updateAppWidget(ids,views);
 }

 private static PendingIntent open(Context c,String action,int request){
  Intent intent=new Intent(c,MainActivity.class).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
  return PendingIntent.getActivity(c,request,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
 }

 private static Bitmap pet(Context c){
  PetView view=new PetView(c);int width=360,height=230;
  view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
  view.layout(0,0,width,height);Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);view.draw(new Canvas(bitmap));return bitmap;
 }
}

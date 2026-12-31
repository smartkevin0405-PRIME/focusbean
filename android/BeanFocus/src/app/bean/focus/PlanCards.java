package app.bean.focus;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.graphics.Color;
import android.text.InputFilter;
import android.text.InputType;
import android.widget.*;
import java.time.*;
import java.util.*;

/** The goal/streak card and the schedule card on the lock tab. */
final class PlanCards {
 private final MainActivity activity;
 private TextView goalStatus,scheduleEmpty;private ProgressBar goalBar;private LinearLayout rows;private Button addButton;
 private String rowState="";

 PlanCards(MainActivity activity){this.activity=activity;}

 void build(){
  int title=Color.rgb(29,60,49);
  LinearLayout c=activity.card();c.addView(activity.text("하루 목표 · 연속 기록",20,title));
  goalStatus=activity.text("",15,Color.DKGRAY);c.addView(goalStatus);
  goalBar=new ProgressBar(activity,null,android.R.attr.progressBarStyleHorizontal);c.addView(goalBar,new LinearLayout.LayoutParams(-1,activity.dp(12)));
  activity.button(c,"하루 목표 바꾸기",v->editGoal());
  activity.button(c,"홈 화면에 위젯 추가",v->pinWidget());
  c.addView(activity.text("집중 잠금이 실제로 유지된 시간을 셉니다. 조기 해제하면 해제 전까지만 인정합니다.",12,Color.GRAY));
  c=activity.card();c.addView(activity.text("예약 집중 잠금",20,title));
  scheduleEmpty=activity.text("아직 예약이 없어요.",14,Color.DKGRAY);c.addView(scheduleEmpty);
  rows=new LinearLayout(activity);rows.setOrientation(1);c.addView(rows,new LinearLayout.LayoutParams(-1,-2));
  addButton=activity.button(c,"예약 추가",v->edit(null));
  c.addView(activity.text("정한 시각에 화면이 꺼져 있어도 잠금이 자동으로 시작됩니다. 접근성이 연결되어 있어야 하며, 늦게 시작되면 남은 시간만 잠급니다. 조기 해제한 예약은 그날 다시 시작하지 않습니다. 잠금 중에는 예약을 바꿀 수 없습니다.",12,Color.GRAY));
 }

 void refresh(){
  if(goalStatus==null)return;
  TreeMap<LocalDate,GoalRules.Day> days=FocusHistory.days(activity);LocalDate today=LocalDate.now();
  GoalRules.Day day=days.get(today);long minutes=day==null?0:day.ms/60000;int goal=FocusHistory.goal(activity);
  StringBuilder week=new StringBuilder();
  for(int i=6;i>=0;i--){LocalDate date=today.minusDays(i);week.append(ScheduleRules.DAY_NAMES[date.getDayOfWeek().getValue()-1]).append(GoalRules.met(days,date)?"●":"○").append("  ");}
  goalStatus.setText("오늘 "+minutes+"분 / 목표 "+goal+"분"+(GoalRules.met(days,today)?" · 달성!":"")+"\n연속 "+GoalRules.streak(days,today)+"일 · 최고 "+GoalRules.best(days)+"일\n"+week.toString().trim());
  goalBar.setMax(goal);goalBar.setProgress((int)Math.min(goal,minutes));
  boolean locked=FocusLock.active(activity);List<ScheduleRules.Entry> entries=ScheduleStore.load(activity);
  String state=locked+"|"+ScheduleRules.serialize(entries);
  if(state.equals(rowState))return;rowState=state;
  rows.removeAllViews();scheduleEmpty.setVisibility(entries.isEmpty()?android.view.View.VISIBLE:android.view.View.GONE);
  for(ScheduleRules.Entry e:entries)activity.button(rows,e.label(),v->edit(e)).setEnabled(!locked);
  addButton.setEnabled(!locked&&entries.size()<ScheduleRules.MAX_ENTRIES);
 }

 private void editGoal(){
  EditText input=number(FocusHistory.goal(activity));
  AlertDialog dialog=new AlertDialog.Builder(activity).setTitle("하루 목표 · 분").setView(input).setNegativeButton("취소",null).setPositiveButton("저장",null).create();
  dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   if(!FocusHistory.setGoal(activity,value(input))){input.setError(GoalRules.MIN_GOAL+"~"+GoalRules.MAX_GOAL+"분을 입력하세요");return;}
   dialog.dismiss();refresh();FocusWidget.refresh(activity,true);
  }));
  dialog.show();
 }

 private void edit(ScheduleRules.Entry old){
  if(FocusLock.active(activity))return;
  LinearLayout form=new LinearLayout(activity);form.setOrientation(1);int pad=activity.dp(20);form.setPadding(pad,activity.dp(8),pad,activity.dp(8));
  form.addView(activity.text("요일",14,Color.DKGRAY));
  LinearLayout week=new LinearLayout(activity);week.setOrientation(0);CheckBox[] days=new CheckBox[7];
  for(int i=0;i<7;i++){
   LinearLayout column=new LinearLayout(activity);column.setOrientation(1);column.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
   TextView name=activity.text(ScheduleRules.DAY_NAMES[i],13,Color.DKGRAY);name.setGravity(android.view.Gravity.CENTER);column.addView(name);
   days[i]=new CheckBox(activity);days[i].setContentDescription(ScheduleRules.DAY_NAMES[i]+"요일");days[i].setChecked(old==null?i<5:(old.days&(1<<i))!=0);column.addView(days[i]);
   week.addView(column,new LinearLayout.LayoutParams(0,-2,1));
  }
  form.addView(week);
  int[] start={old==null?9*60:old.start};
  Button time=activity.button(form,"시작 시각 "+ScheduleRules.clock(start[0]),null);
  time.setOnClickListener(v->new TimePickerDialog(activity,(picker,hour,minute)->{start[0]=hour*60+minute;time.setText("시작 시각 "+ScheduleRules.clock(start[0]));},start[0]/60,start[0]%60,true).show());
  form.addView(activity.text("잠금 시간 · 1~180분",14,Color.DKGRAY));
  EditText duration=number(old==null?50:old.duration);form.addView(duration);
  Switch enabled=new Switch(activity);enabled.setText("이 예약 켜기");enabled.setChecked(old==null||old.enabled);form.addView(enabled);
  ScrollView scroll=new ScrollView(activity);scroll.addView(form);
  AlertDialog.Builder builder=new AlertDialog.Builder(activity).setTitle(old==null?"예약 추가":"예약 수정").setView(scroll).setNegativeButton("취소",null).setPositiveButton("저장",null);
  if(old!=null)builder.setNeutralButton("삭제",(d,w)->{ScheduleStore.delete(activity,old.id);ScheduleAlarm.sync(activity);refresh();});
  AlertDialog dialog=builder.create();
  dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   int mask=0;for(int i=0;i<7;i++)if(days[i].isChecked())mask|=1<<i;
   int minutes=value(duration);
   if(mask==0){Toast.makeText(activity,"요일을 하나 이상 선택하세요",Toast.LENGTH_SHORT).show();return;}
   if(minutes<1||minutes>ScheduleRules.MAX_MINUTES){duration.setError("1~180분을 입력하세요");return;}
   ScheduleRules.Entry entry=new ScheduleRules.Entry(old==null?System.currentTimeMillis():old.id,mask,start[0],minutes,enabled.isChecked());
   ScheduleStore.Saved saved=ScheduleStore.save(activity,entry,LocalDateTime.now());
   if(saved==ScheduleStore.Saved.FROM_NEXT_TIME)Toast.makeText(activity,"이미 지난 시작 시각이라 다음 예약부터 적용돼요",Toast.LENGTH_LONG).show();
   else if(saved==ScheduleStore.Saved.OK&&entry.enabled&&!FocusService.connected())Toast.makeText(activity,"저장했어요. 접근성을 연결해야 자동으로 시작돼요",Toast.LENGTH_LONG).show();
   ScheduleAlarm.sync(activity);dialog.dismiss();refresh();LockNotice.offer(activity);
  }));
  dialog.show();
 }

 private EditText number(int value){
  EditText input=new EditText(activity);input.setInputType(InputType.TYPE_CLASS_NUMBER);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});input.setText(String.valueOf(value));return input;
 }

 private static int value(EditText input){
  try{return Integer.parseInt(input.getText().toString().trim());}catch(NumberFormatException e){return -1;}
 }

 private void pinWidget(){
  AppWidgetManager manager=AppWidgetManager.getInstance(activity);
  if(manager!=null&&manager.isRequestPinAppWidgetSupported()&&manager.requestPinAppWidget(new ComponentName(activity,FocusWidget.class),null,null))return;
  Toast.makeText(activity,"홈 화면을 길게 눌러 위젯 → 집중콩을 선택하세요",Toast.LENGTH_LONG).show();
 }
}

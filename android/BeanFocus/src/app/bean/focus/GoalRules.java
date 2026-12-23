package app.bean.focus;
import java.time.*;
import java.util.*;

/** Daily focus-lock totals, goals and streaks, without Android APIs. */
final class GoalRules {
 static final int DEFAULT_GOAL=60,MIN_GOAL=10,MAX_GOAL=600,KEEP_DAYS=400;

 static final class Day {
  long ms;int goal;
  Day(long ms,int goal){this.ms=ms;this.goal=goal;}
  boolean met(){return ms>=goal*60000L;}
 }

 static TreeMap<LocalDate,Day> parse(String saved){
  TreeMap<LocalDate,Day> out=new TreeMap<>();if(saved==null)return out;
  for(String row:saved.split(";")){
   String[] f=row.split(",");if(f.length!=3)continue;
   try{out.put(LocalDate.parse(f[0]),new Day(Long.parseLong(f[1]),Integer.parseInt(f[2])));}catch(RuntimeException ignored){}
  }
  return out;
 }

 static String serialize(TreeMap<LocalDate,Day> days){
  while(days.size()>KEEP_DAYS)days.pollFirstEntry();
  StringBuilder out=new StringBuilder();
  for(Map.Entry<LocalDate,Day> e:days.entrySet()){if(out.length()>0)out.append(';');out.append(e.getKey()).append(',').append(e.getValue().ms).append(',').append(e.getValue().goal);}
  return out.toString();
 }

 /** Adds the wall-clock interval, split at midnight. Each day keeps the goal in force when it was recorded. */
 static void add(TreeMap<LocalDate,Day> days,long from,long to,ZoneId zone,int goal){
  long at=from;
  while(at<to){
   LocalDate date=Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
   long end=Math.min(to,date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli());
   Day day=days.get(date);if(day==null){day=new Day(0,goal);days.put(date,day);}
   day.ms+=end-at;at=end;
  }
 }

 /** Consecutive days that met their goal. An unfinished today does not break the streak. */
 static int streak(TreeMap<LocalDate,Day> days,LocalDate today){
  LocalDate date=met(days,today)?today:today.minusDays(1);int count=0;
  while(met(days,date)){count++;date=date.minusDays(1);}
  return count;
 }

 static int best(TreeMap<LocalDate,Day> days){
  int best=0,run=0;LocalDate previous=null;
  for(Map.Entry<LocalDate,Day> e:days.entrySet()){
   if(!e.getValue().met()){run=0;previous=null;continue;}
   run=previous!=null&&previous.plusDays(1).equals(e.getKey())?run+1:1;previous=e.getKey();best=Math.max(best,run);
  }
  return best;
 }

 static boolean met(TreeMap<LocalDate,Day> days,LocalDate date){Day d=days.get(date);return d!=null&&d.met();}
}

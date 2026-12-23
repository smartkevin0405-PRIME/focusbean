package app.bean.focus;
import java.time.*;
import java.util.*;
public class GoalRulesTest {
 static int n;
 static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  ZoneId zone=ZoneId.of("Asia/Seoul");LocalDate today=LocalDate.of(2026,12,23);
  TreeMap<LocalDate,GoalRules.Day> days=new TreeMap<>();
  long late=LocalDateTime.of(2026,12,22,23,40).atZone(zone).toInstant().toEpochMilli();
  GoalRules.add(days,late,late+50*60000,zone,30);
  check(days.get(today.minusDays(1)).ms==20*60000&&days.get(today).ms==30*60000,"split at midnight");
  check(GoalRules.met(days,today)&&!GoalRules.met(days,today.minusDays(1)),"goal per day");
  check(GoalRules.streak(days,today)==1,"today counts once met");
  days.put(today.minusDays(1),new GoalRules.Day(60*60000,60));days.put(today.minusDays(2),new GoalRules.Day(60*60000,60));days.put(today,new GoalRules.Day(0,60));
  check(GoalRules.streak(days,today)==2,"unfinished today keeps the streak");
  check(GoalRules.streak(days,today.plusDays(1))==0,"a missed day ends it");
  days.put(today.minusDays(5),new GoalRules.Day(60*60000,60));
  check(GoalRules.best(days)==2,"gaps break the best run");
  check(GoalRules.serialize(GoalRules.parse(GoalRules.serialize(days))).equals(GoalRules.serialize(days)),"round trip");
  check(GoalRules.parse("junk;2026-13-01,1,1;,,").isEmpty(),"invalid rows dropped");
  for(int i=0;i<500;i++)days.put(today.minusDays(i),new GoalRules.Day(1,60));
  check(GoalRules.parse(GoalRules.serialize(days)).size()==GoalRules.KEEP_DAYS,"history is bounded");
  System.out.println("Goal rules: "+n+" checks passed");
 }
}

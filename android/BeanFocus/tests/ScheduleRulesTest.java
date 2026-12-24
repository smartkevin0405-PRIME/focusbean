package app.bean.focus;
import java.time.*;
import java.util.*;
public class ScheduleRulesTest {
 static int n;
 static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  // 2026-12-21 is a Monday.
  LocalDateTime monday=LocalDateTime.of(2026,12,21,9,0);
  ScheduleRules.Entry e=new ScheduleRules.Entry(1,1,9*60,50,true);
  List<ScheduleRules.Entry> list=Collections.singletonList(e);Set<String> none=new HashSet<>();
  check(ScheduleRules.due(list,monday.minusSeconds(1),none)==null,"not before start");
  check(ScheduleRules.due(list,monday,none).minutes==50,"full length at start");
  check(ScheduleRules.due(list,monday.plusMinutes(20),none).minutes==30,"only the remainder when late");
  check(ScheduleRules.due(list,monday.plusMinutes(49).plusSeconds(59),none).minutes==1,"last second rounds up");
  check(ScheduleRules.due(list,monday.plusMinutes(50),none)==null,"end is excluded");
  check(ScheduleRules.due(list,monday.plusDays(1),none)==null,"other weekday");
  check(ScheduleRules.due(list,monday,new HashSet<>(Collections.singleton("1@2026-12-21")))==null,"used window stays used");
  check(ScheduleRules.due(list,monday.plusDays(7),new HashSet<>(Collections.singleton("1@2026-12-21")))!=null,"next week opens again");
  ScheduleRules.Entry night=new ScheduleRules.Entry(2,1,23*60+30,60,true);
  ScheduleRules.Due late=ScheduleRules.due(Collections.singletonList(night),LocalDateTime.of(2026,12,22,0,10),none);
  check(late!=null&&late.minutes==20&&late.key.equals("2@2026-12-21"),"window crosses midnight");
  ScheduleRules.Entry longer=new ScheduleRules.Entry(3,1,9*60,120,true);
  check(ScheduleRules.due(Arrays.asList(e,longer),monday,none).minutes==120,"longest window wins");
  check(ScheduleRules.due(Collections.singletonList(new ScheduleRules.Entry(4,1,9*60,50,false)),monday,none)==null,"disabled");
  check(ScheduleRules.parse(ScheduleRules.serialize(Arrays.asList(e,night))).size()==2,"round trip");
  check(ScheduleRules.parse("bad;1,0,0,50,1;1,1,0,181,1;x,1,0,5,1").isEmpty(),"invalid rows dropped");
  check(new ScheduleRules.Entry(5,31,540,50,true).label().equals("평일 · 09:00 · 50분"),"weekday label");
  Set<String> pruned=ScheduleRules.prune(new HashSet<>(Arrays.asList("1@2026-12-19","1@2026-12-20","1@2026-12-21")),monday.toLocalDate());
  check(pruned.size()==2&&!pruned.contains("1@2026-12-19"),"old keys pruned");
  // When the phone must be awake: at the start, or when a lock that is already running ends.
  LocalDateTime week=monday.plusDays(7);
  check(ScheduleRules.wake(list,monday.minusHours(1),null,none).equals(monday),"wakes when the window opens");
  check(ScheduleRules.wake(list,monday,null,none).equals(week),"does not wait again for a window that is open");
  check(ScheduleRules.wake(list,monday.minusHours(1),null,new HashSet<>(Collections.singleton("1@2026-12-21"))).equals(week),"skips a used window");
  check(ScheduleRules.wake(list,monday.minusMinutes(10),monday.plusMinutes(20),none).equals(monday.plusMinutes(20)),"waits for a running lock to end");
  check(ScheduleRules.wake(list,monday.minusMinutes(10),monday.plusMinutes(50),none).equals(week),"nothing is left after a lock that covers the window");
  check(ScheduleRules.wake(Collections.singletonList(night),LocalDateTime.of(2026,12,22,0,5),LocalDateTime.of(2026,12,22,0,10),none).equals(LocalDateTime.of(2026,12,22,0,10)),"yesterday's window counts after midnight");
  check(ScheduleRules.wake(Arrays.asList(night,e),monday.minusHours(1),null,none).equals(monday),"earliest of several");
  check(ScheduleRules.wake(Collections.singletonList(new ScheduleRules.Entry(6,1,9*60,50,false)),monday.minusHours(1),null,none)==null,"disabled needs no alarm");
  System.out.println("Schedule rules: "+n+" checks passed");
 }
}

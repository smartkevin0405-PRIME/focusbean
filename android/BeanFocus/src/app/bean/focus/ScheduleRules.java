package app.bean.focus;
import java.time.*;
import java.util.*;

/** Weekly focus-lock schedules: parsing and "which window is open now", without Android APIs. */
final class ScheduleRules {
 static final int MAX_ENTRIES=10,MAX_MINUTES=180;
 static final String[] DAY_NAMES={"월","화","수","목","금","토","일"};

 static final class Entry {
  final long id;final int days,start,duration;final boolean enabled;
  /** days: bit 0 = Monday ... bit 6 = Sunday. start: minute of the day. duration: minutes. */
  Entry(long id,int days,int start,int duration,boolean enabled){this.id=id;this.days=days;this.start=start;this.duration=duration;this.enabled=enabled;}
  boolean valid(){return days>0&&days<128&&start>=0&&start<1440&&duration>=1&&duration<=MAX_MINUTES;}
  boolean on(DayOfWeek day){return (days&(1<<(day.getValue()-1)))!=0;}
  String label(){
   StringBuilder names=new StringBuilder();
   if(days==127)names.append("매일");else if(days==31)names.append("평일");else if(days==96)names.append("주말");
   else for(int i=0;i<7;i++)if((days&(1<<i))!=0)names.append(DAY_NAMES[i]);
   return names+" · "+clock(start)+" · "+duration+"분"+(enabled?"":" · 꺼짐");
  }
 }

 static final class Due {
  final String key;final int minutes;
  Due(String key,int minutes){this.key=key;this.minutes=minutes;}
 }

 static String clock(int minuteOfDay){return String.format(Locale.ROOT,"%02d:%02d",minuteOfDay/60,minuteOfDay%60);}

 static List<Entry> parse(String saved){
  List<Entry> out=new ArrayList<>();if(saved==null)return out;
  for(String row:saved.split(";")){
   String[] f=row.split(",");if(f.length!=5)continue;
   try{Entry e=new Entry(Long.parseLong(f[0]),Integer.parseInt(f[1]),Integer.parseInt(f[2]),Integer.parseInt(f[3]),"1".equals(f[4]));if(e.valid()&&out.size()<MAX_ENTRIES)out.add(e);}catch(NumberFormatException ignored){}
  }
  return out;
 }

 static String serialize(List<Entry> entries){
  StringBuilder out=new StringBuilder();
  for(Entry e:entries){if(out.length()>0)out.append(';');out.append(e.id).append(',').append(e.days).append(',').append(e.start).append(',').append(e.duration).append(',').append(e.enabled?'1':'0');}
  return out.toString();
 }

 /** Keys of this entry's windows that contain now. A window may have started yesterday. */
 static List<Due> open(Entry e,LocalDateTime now){
  List<Due> out=new ArrayList<>();if(!e.enabled||!e.valid())return out;
  for(int back=0;back<=1;back++){
   LocalDate date=now.toLocalDate().minusDays(back);if(!e.on(date.getDayOfWeek()))continue;
   LocalDateTime start=date.atStartOfDay().plusMinutes(e.start),end=start.plusMinutes(e.duration);
   if(now.isBefore(start)||!now.isBefore(end))continue;
   long seconds=Duration.between(now,end).getSeconds();
   out.add(new Due(key(e,date),(int)Math.max(1,Math.min(e.duration,(seconds+59)/60))));
  }
  return out;
 }

 /** The open, not yet used window that lasts longest, or null. */
 static Due due(List<Entry> entries,LocalDateTime now,Set<String> used){
  Due best=null;
  for(Entry e:entries)for(Due d:open(e,now))if(!used.contains(d.key)&&(best==null||d.minutes>best.minutes))best=d;
  return best;
 }

 private static String key(Entry e,LocalDate date){return e.id+"@"+date;}

 /**
  * When the phone must be awake next: an unused window opens, or the running lock ends inside one.
  * lockEnd is null outside a lock. Null when nothing is due within a week. A window that is already
  * open without a lock is skipped, because whoever asks has just tried to start it.
  */
 static LocalDateTime wake(List<Entry> entries,LocalDateTime now,LocalDateTime lockEnd,Set<String> used){
  LocalDateTime best=null;
  for(Entry e:entries){
   if(!e.enabled||!e.valid())continue;
   for(int day=-1;day<=7;day++){
    LocalDate date=now.toLocalDate().plusDays(day);if(!e.on(date.getDayOfWeek())||used.contains(key(e,date)))continue;
    LocalDateTime start=date.atStartOfDay().plusMinutes(e.start),end=start.plusMinutes(e.duration);
    LocalDateTime at=lockEnd!=null&&lockEnd.isAfter(start)?lockEnd:start;
    if(at.isAfter(now)&&at.isBefore(end)&&(best==null||at.isBefore(best)))best=at;
   }
  }
  return best;
 }

 /** Drops used-window keys that are too old to open again. */
 static Set<String> prune(Set<String> used,LocalDate today){
  Set<String> out=new HashSet<>();String oldest=today.minusDays(1).toString();
  for(String key:used){int at=key.indexOf('@');if(at>=0&&key.substring(at+1).compareTo(oldest)>=0)out.add(key);}
  return out;
 }
}

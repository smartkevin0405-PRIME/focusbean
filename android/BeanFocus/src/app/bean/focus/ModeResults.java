package app.bean.focus;
import java.util.*;

/**
 * What came of trying each mode, as one line of text per mode: "id=result|detail". The details are counts and
 * states only, never an address or a title. No Android types, so it is unit-tested.
 */
final class ModeResults {
 static final int OPEN=0,WORKS=1,FAILS=2;
 private ModeResults(){}
 private static Map<String,String> read(String stored){
  Map<String,String> map=new LinkedHashMap<>();
  if(stored!=null)for(String line:stored.split("\n")){int at=line.indexOf('=');if(at>0&&line.length()>at+2&&line.charAt(at+2)=='|')map.put(line.substring(0,at),line.substring(at+1));}
  return map;
 }
 static int result(String stored,ShortsMode mode){String v=read(stored).get(mode.id);int r=v==null?OPEN:v.charAt(0)-'0';return r==WORKS||r==FAILS?r:OPEN;}
 static String detail(String stored,ShortsMode mode){String v=read(stored).get(mode.id);return v==null?"":v.substring(2);}
 /** @param result OPEN keeps an earlier result and only renews the detail */
 static String mark(String stored,ShortsMode mode,int result,String detail){
  Map<String,String> map=read(stored);int kept=result==OPEN?result(stored,mode):result;
  map.put(mode.id,kept+"|"+(detail==null?"":detail.replaceAll("[\\r\\n]+"," · ")));
  StringBuilder out=new StringBuilder();for(ShortsMode m:ShortsMode.LIST){String v=map.get(m.id);if(v!=null)out.append(m.id).append('=').append(v).append('\n');}
  return out.toString();
 }
 static String word(int result){return result==WORKS?"막힘":result==FAILS?"안 막힘":"시험 전";}
 static List<ShortsMode> with(String stored,int result){List<ShortsMode> out=new ArrayList<>();for(ShortsMode m:ShortsMode.LIST)if(result(stored,m)==result)out.add(m);return out;}
 /** One line per mode for the copied report. */
 static String table(String stored){
  StringBuilder out=new StringBuilder();
  for(ShortsMode m:ShortsMode.LIST){String d=detail(stored,m);out.append(m.number()).append(' ').append(m.name).append(": ").append(word(result(stored,m))).append(d.isEmpty()?"":" · "+d).append('\n');}
  return out.toString();
 }
 /** Short summary for the card. */
 static String summary(String stored){
  List<ShortsMode> good=with(stored,WORKS);int tried=good.size()+with(stored,FAILS).size();
  if(tried==0)return "아직 시험한 모드가 없습니다.";
  if(good.isEmpty())return "시험한 "+tried+"개 중 막힌 모드가 없습니다.";
  StringBuilder names=new StringBuilder();for(ShortsMode m:good)names.append(names.length()==0?"":", ").append(m.name);
  return "막힌 모드: "+names;
 }
}

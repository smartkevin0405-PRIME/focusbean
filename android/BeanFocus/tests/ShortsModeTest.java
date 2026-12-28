package app.bean.focus;
import java.util.*;
/** The modes, their order, and what is remembered about trying them. */
public class ShortsModeTest {
 static int n;static void ok(boolean b,String message){n++;if(!b)throw new AssertionError(message);}
 public static void main(String[] a){
  Set<String> ids=new HashSet<>(),names=new HashSet<>();int all=ShortsMode.LIST.size();
  for(ShortsMode m:ShortsMode.LIST){
   ok(ids.add(m.id)&&m.id.matches("[a-z]+"),"own short id: "+m.id);ok(names.add(m.name)&&m.name.length()<=7,"own short name: "+m.name);
   ok(m.does.endsWith(".")&&m.limit.endsWith("."),"whole sentences: "+m.id);ok(ShortsMode.of(m.id)==m,"found by id");
   ok(m.step(1).step(-1)==m&&m.step(all)==m,"there and back");ok(m.title().startsWith(m.number()+"/"+all),"title: "+m.title());
  }
  // Stored on phones: these must never change their meaning.
  ok(String.valueOf(ShortsMode.LIST).equals("[auto, look, bar, assist, reader, rules, move, cover, cut]"),"order "+ShortsMode.LIST);
  ok(ShortsMode.of(null)==ShortsMode.AUTO&&ShortsMode.of("later")==ShortsMode.AUTO,"unknown is automatic");
  ShortsMode m=ShortsMode.AUTO;for(int i=0;i<all;i++)m=m.step(1);ok(m==ShortsMode.AUTO,"round and round");ok(ShortsMode.AUTO.step(-1).last()&&!ShortsMode.AUTO.last(),"back from the first is the last");
  for(ShortsMode k:ShortsMode.LIST)ok(k.whole==(k==ShortsMode.MOVE||k==ShortsMode.COVER||k==ShortsMode.CUT),"stops ordinary videos too: "+k);
  ok(ShortsMode.MOVE.policy==ShortsMode.ALL&&ShortsMode.COVER.policy==ShortsMode.ALL&&ShortsMode.CUT.policy==ShortsMode.NONE,"covers");

  String s=null;for(ShortsMode k:ShortsMode.LIST)ok(ModeResults.result(s,k)==ModeResults.OPEN&&ModeResults.detail(s,k).isEmpty(),"nothing yet");ok(ModeResults.summary(s).contains("아직"),"summary before");
  s=ModeResults.mark(s,ShortsMode.SHAPE,ModeResults.FAILS,"화면 8회");s=ModeResults.mark(s,ShortsMode.AUTO,ModeResults.WORKS,"화면 3회 | 주소 1/1\nx");
  ok(ModeResults.result(s,ShortsMode.SHAPE)==ModeResults.FAILS&&ModeResults.result(s,ShortsMode.AUTO)==ModeResults.WORKS&&ModeResults.result(s,ShortsMode.CUT)==ModeResults.OPEN,"kept apart");
  ok(ModeResults.detail(s,ShortsMode.AUTO).equals("화면 3회 | 주소 1/1 · x"),"one line: "+ModeResults.detail(s,ShortsMode.AUTO));
  ok(ModeResults.with(s,ModeResults.WORKS).equals(Arrays.asList(ShortsMode.AUTO))&&ModeResults.summary(s).equals("막힌 모드: 자동"),ModeResults.summary(s));
  s=ModeResults.mark(s,ShortsMode.SHAPE,ModeResults.OPEN,"화면 9회");ok(ModeResults.result(s,ShortsMode.SHAPE)==ModeResults.FAILS&&ModeResults.detail(s,ShortsMode.SHAPE).equals("화면 9회"),"new numbers, same answer");
  s=ModeResults.mark(s,ShortsMode.SHAPE,ModeResults.WORKS,null);ok(ModeResults.result(s,ShortsMode.SHAPE)==ModeResults.WORKS&&ModeResults.detail(s,ShortsMode.SHAPE).isEmpty(),"tried again");ok(ModeResults.summary(s).equals("막힌 모드: 자동, 화면 모양"),ModeResults.summary(s));
  String t=ModeResults.table(s);ok(t.split("\n").length==all&&t.startsWith("1 자동: 막힘 · ")&&t.contains("9 접속 끊기: 시험 전\n"),t);
  s=ModeResults.mark("junk\n=1|x\nauto=\nlook=7|odd\ngone=1|old\n",ShortsMode.BAR,ModeResults.FAILS,"");ok(ModeResults.result(s,ShortsMode.SHAPE)==ModeResults.OPEN&&ModeResults.result(s,ShortsMode.AUTO)==ModeResults.OPEN&&ModeResults.result(s,ShortsMode.BAR)==ModeResults.FAILS&&!s.contains("gone"),"damaged text: "+s);
  ok(ModeResults.summary(s).contains("시험한 1개 중 막힌 모드가 없습니다"),ModeResults.summary(s));
  System.out.println("Samsung Browser modes: "+n+" checks passed");
 }
}

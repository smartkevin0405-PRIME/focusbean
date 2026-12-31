package app.bean.focus;
import java.io.*;import java.util.*;
/** Name look-ups through the tunnel of the "cut off" mode. */
public class DnsRulesTest {
 static int n;static void ok(boolean b,String message){n++;if(!b)throw new AssertionError(message);}
 static byte[] question(int id,String name,int type){
  ByteArrayOutputStream o=new ByteArrayOutputStream();for(int v:new int[]{id>>8,id,1,0,0,1,0,0,0,0,0,1})o.write(v); // one extra record: EDNS
  for(String part:name.split("\\.")){o.write(part.length());for(char c:part.toCharArray())o.write(c);}for(int v:new int[]{0,type>>8,type,0,1, 0,0,41,16,0,0,0,0,0,0,0})o.write(v);return o.toByteArray();
 }
 static byte[] packet(byte[] dns,int options){
  int head=20+options;byte[] p=new byte[head+8+dns.length];p[0]=(byte)(0x40|head/4);p[2]=(byte)(p.length>>8);p[3]=(byte)p.length;p[6]=0x40;p[8]=64;p[9]=17;
  System.arraycopy(new byte[]{10,111,(byte)222,2,10,111,(byte)222,1},0,p,12,8);p[head]=(byte)0xc3;p[head+1]=0x50;p[head+3]=53;p[head+4]=(byte)(8+dns.length>>8);p[head+5]=(byte)(8+dns.length);System.arraycopy(dns,0,p,head+8,dns.length);return p;
 }
 static int sum(byte[] b,int from,int length,long s){for(int i=0;i<length;i++)s+=(b[from+i]&255)<<((i&1)==0?8:0);while(s>>16!=0)s=(s&0xffff)+(s>>16);return (int)s;}
 static void sound(byte[] p,int body){
  ok(p.length==28+body&&((p[2]&255)<<8|p[3]&255)==p.length,"length");ok(sum(p,0,20,0)==0xffff,"header checksum");ok(sum(p,20,p.length-20,sum(p,12,8,17+p.length-20))==0xffff,"packet checksum");
  ok(Arrays.equals(Arrays.copyOfRange(p,12,20),new byte[]{10,111,(byte)222,1,10,111,(byte)222,2}),"back to the one who asked");ok(p[20]==0&&p[21]==53&&p[22]==(byte)0xc3&&p[23]==0x50,"ports turned round");
 }
 static DnsRules.Ask ask(byte[] p){return DnsRules.read(p,p.length);}
 public static void main(String[] a){
  for(String s:new String[]{"youtube.com","m.youtube.com","M.YouTube.com.","www.youtube-nocookie.com","youtu.be","rr3---sn-abc.googlevideo.com","youtubei.googleapis.com"})ok(DnsRules.blocked(s),s+" is YouTube");
  for(String s:new String[]{null,"","com","notyoutube.com","youtube.com.example.org","google.com","fonts.googleapis.com","i.ytimg.com","naver.com","myoutu.be"})ok(!DnsRules.blocked(s),s+" is not");
  for(int options:new int[]{0,4})for(int type:new int[]{1,28,65}){
   byte[] q=question(0xbeef,"m.youtube.com",type),p=packet(q,options);DnsRules.Ask k=ask(p);ok(k!=null&&k.name.equals("m.youtube.com")&&Arrays.equals(k.data,q),"read type "+type);
   byte[] r=k.refusal();int body=q.length-11;sound(r,body);byte[] d=Arrays.copyOfRange(r,28,r.length);
   ok(d[0]==(byte)0xbe&&d[1]==(byte)0xef&&(d[2]&0x81)==0x81&&(d[3]&15)==3,"same question number, an answer, no such name");ok(d[5]==1&&d[7]==0&&d[9]==0&&d[11]==0&&Arrays.equals(Arrays.copyOfRange(d,12,d.length),Arrays.copyOfRange(q,12,q.length-11)),"question repeated, nothing else");
   byte[] answer=new byte[333];new Random(type).nextBytes(answer);byte[] w=k.reply(answer);sound(w,333);ok(Arrays.equals(Arrays.copyOfRange(w,28,w.length),answer),"a real answer passes unchanged");
  }
  byte[] good=packet(question(7,"a.naver.com",1),0);ok(ask(good)!=null&&DnsRules.read(Arrays.copyOf(good,2000),good.length)!=null,"longer buffer");
  // Everything else is dropped, never answered and never a crash.
  ok(DnsRules.read(null,0)==null&&DnsRules.read(new byte[0],0)==null&&DnsRules.read(good,good.length+1)==null,"nothing");
  byte[] x=good.clone();x[9]=6;ok(ask(x)==null,"TCP");x=good.clone();x[0]=0x65;ok(ask(x)==null,"IPv6");x=good.clone();x[23]=80;ok(ask(x)==null,"another port");x=good.clone();x[6]=0x20;ok(ask(x)==null,"a fragment");x=good.clone();x[30]|=(byte)0x80;ok(ask(x)==null,"an answer, not a question");x=good.clone();x[33]=2;ok(ask(x)==null,"two questions");
  x=good.clone();x[40]=(byte)0xc0;ok(ask(x)==null,"a pointer where a name belongs");
  char[] label=new char[64];Arrays.fill(label,'a');ok(ask(packet(question(1,new String(label)+".com",1),0))==null&&ask(packet(question(1,new String(label,0,63)+".com",1),0))!=null,"a part of a name has at most 63 letters");
  StringBuilder endless=new StringBuilder("a");for(int i=0;i<140;i++)endless.append(".a");ok(ask(packet(question(1,endless.toString(),1),0))==null,"a name longer than names can be");
  for(int cut=0;cut<good.length;cut++)DnsRules.read(Arrays.copyOf(good,cut),cut);
  Random random=new Random(5);for(int i=0;i<200000;i++){x=good.clone();for(int k=random.nextInt(4)+1;k>0;k--)x[random.nextInt(x.length)]=(byte)random.nextInt();DnsRules.Ask k=DnsRules.read(x,x.length);if(k!=null){k.refusal();k.reply(new byte[12]);}}
  n++;System.out.println("Name look-ups of the cut-off mode: "+n+" checks passed");
 }
}

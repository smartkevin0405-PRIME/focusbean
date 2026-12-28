package app.bean.focus;
import java.util.*;

/**
 * Name look-ups of one browser, as they come through a tunnel that carries nothing else: IPv4 packets with a
 * UDP question to port 53. YouTube's names are answered with "no such name"; the rest is passed on unchanged.
 * No Android types, so it is unit-tested.
 */
final class DnsRules {
 private static final String[] NAMES={"youtube.com","youtu.be","youtube-nocookie.com","googlevideo.com","youtubei.googleapis.com","youtube.googleapis.com"};
 private static final int IP=20,UDP=8,HEAD=12;
 private DnsRules(){}
 static boolean blocked(String name){
  if(name==null)return false;String n=name.toLowerCase(Locale.ROOT);if(n.endsWith("."))n=n.substring(0,n.length()-1);
  for(String s:NAMES)if(n.equals(s)||n.endsWith("."+s))return true;return false;
 }
 /** One question, and the way back to the one who asked. */
 static final class Ask {
  final String name;final byte[] data;private final byte[] from,to;private final int port;private final int questionEnd;
  private Ask(String name,byte[] data,byte[] from,byte[] to,int port,int questionEnd){this.name=name;this.data=data;this.from=from;this.to=to;this.port=port;this.questionEnd=questionEnd;}
  /** "No such name", with the question repeated as resolvers expect. */
  byte[] refusal(){
   byte[] a=Arrays.copyOf(data,questionEnd);a[2]=(byte)(0x80|data[2]&0x79);a[3]=(byte)0x83; // an answer, recursion available, code 3
   a[4]=0;a[5]=1;for(int i=6;i<HEAD;i++)a[i]=0;return reply(a);
  }
  /** The answer of a real name server, wrapped for the tunnel. */
  byte[] reply(byte[] answer){
   int length=IP+UDP+answer.length;byte[] p=new byte[length];
   p[0]=0x45;put(p,2,length);p[6]=0x40;p[8]=64;p[9]=17;System.arraycopy(to,0,p,12,4);System.arraycopy(from,0,p,16,4);put(p,10,~sum(p,0,IP,0));
   put(p,IP,53);put(p,IP+2,port);put(p,IP+4,UDP+answer.length);System.arraycopy(answer,0,p,IP+UDP,answer.length);
   int check=~sum(p,IP,UDP+answer.length,sum(p,12,8,17+UDP+answer.length))&0xffff;put(p,IP+6,check==0?0xffff:check);return p;
  }
 }
 /** Null for anything but a plain question to a name server. */
 static Ask read(byte[] p,int length){
  if(p==null||length<IP+UDP+HEAD||length>p.length||(p[0]&0xf0)!=0x40||p[9]!=17)return null;
  int head=(p[0]&15)*4,total=get(p,2);if(head<IP||total>length||total<head+UDP+HEAD||(get(p,6)&0x3fff)!=0||get(p,head+2)!=53)return null;
  int size=get(p,head+4)-UDP;if(size<HEAD||head+UDP+size>total)return null;
  byte[] data=Arrays.copyOfRange(p,head+UDP,head+UDP+size);if((data[2]&0xf8)!=0||get(data,4)!=1)return null;
  StringBuilder name=new StringBuilder();int at=HEAD;
  while(true){
   if(at>=size)return null;int part=data[at++]&255;if(part==0)break;if(part>63||at+part>size||name.length()+part>254)return null;
   if(name.length()>0)name.append('.');for(int i=0;i<part;i++)name.append((char)(data[at+i]&255));at+=part;
  }
  if(at+4>size)return null;
  return new Ask(name.toString(),data,Arrays.copyOfRange(p,12,16),Arrays.copyOfRange(p,16,20),get(p,head),at+4);
 }
 private static int get(byte[] b,int at){return (b[at]&255)<<8|b[at+1]&255;}
 private static void put(byte[] b,int at,int value){b[at]=(byte)(value>>8);b[at+1]=(byte)value;}
 /** Internet checksum before its final inversion. */
 private static int sum(byte[] b,int from,int length,int start){
  long s=start&0xffff;for(int i=0;i<length;i++)s+=(b[from+i]&255)<<((i&1)==0?8:0);while(s>>16!=0)s=(s&0xffff)+(s>>16);return (int)s;
 }
}

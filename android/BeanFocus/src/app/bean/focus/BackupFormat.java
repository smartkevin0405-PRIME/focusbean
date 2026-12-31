package app.bean.focus;
import java.io.*;
import java.time.LocalDate;
import java.util.*;

/**
 * The backup file: one record per line, fields separated by tabs, and a last line with the number of
 * records, so a file that was cut off is noticed. Everything is checked before anything is restored.
 * No Android types, so it is unit-tested.
 */
final class BackupFormat {
 static final int VERSION=1;
 private static final String HEAD="BEANFOCUS-BACKUP",SETTING="P",ROW="T",END="END";

 /** types: L whole number from 0, R number from 0, D date, S text. */
 static final class Table {
  final String name,types;final String[] columns;
  Table(String name,String types,String... columns){this.name=name;this.types=types;this.columns=columns;}
 }
 static final List<Table> TABLES=Collections.unmodifiableList(Arrays.asList(
  new Table("spans","LLSSS","s","e","k","detail","src"),new Table("blocks","LSS","t","k","detail"),
  new Table("channels","SSS","id","name","kind"),new Table("channel_alias","SS","alias","id"),
  new Table("growth","DLLR","day","ms","formula","xp"),new Table("game_daily","DSL","day","pkg","ms"),
  new Table("game_coverage","D","day"),new Table("meta","SR","k","v")));

 interface Sink {void setting(String key,String value) throws IOException;void row(Table table,String[] values) throws IOException;}
 /** What the person is shown before anything is replaced. */
 static final class Info {long created;String app="";double xp;int days,schedules;}

 static final class Writer implements Sink {
  private final java.io.Writer out;private long records;
  Writer(java.io.Writer out,long created,String app) throws IOException {this.out=out;line(HEAD,Integer.toString(VERSION),Long.toString(created),app);}
  @Override public void setting(String key,String value) throws IOException {line(SETTING,key,value);records++;}
  @Override public void row(Table table,String[] values) throws IOException {String[] all=new String[values.length+2];all[0]=ROW;all[1]=table.name;System.arraycopy(values,0,all,2,values.length);line(all);records++;}
  void end() throws IOException {line(END,Long.toString(records));out.flush();}
  private void line(String... fields) throws IOException {for(int i=0;i<fields.length;i++){if(i>0)out.write('\t');out.write(escape(fields[i]));}out.write('\n');}
 }

 /** Reads and checks the whole file. Settings and tables this version does not know are left out. */
 static Info read(BufferedReader in,Sink sink) throws IOException {
  Info info=new Info();String line=in.readLine();String[] f=line==null?new String[0]:line.split("\t",-1);
  if(f.length<4||!f[0].equals(HEAD))throw new IOException("집중콩 백업 파일이 아니에요");
  int version=(int)Math.min(Integer.MAX_VALUE,whole(f[1]));if(version>VERSION)throw new IOException("더 새로운 집중콩에서 만든 백업이에요. 앱을 먼저 업데이트하세요");
  info.created=whole(f[2]);info.app=unescape(f[3]);long records=0;
  while((line=in.readLine())!=null){
   f=line.split("\t",-1);
   if(f[0].equals(END)){if(f.length!=2||whole(f[1])!=records||in.readLine()!=null)throw broken();return info;}
   records++;for(int i=1;i<f.length;i++)f[i]=unescape(f[i]);
   if(f[0].equals(SETTING)){
    if(f.length!=3)throw broken();
    if(f[1].equals("schedules"))info.schedules=ScheduleRules.parse(f[2]).size();
    if(sink!=null)sink.setting(f[1],f[2]);
   }else if(f[0].equals(ROW)){
    if(f.length<2)throw broken();Table table=table(f[1]);if(table==null)continue;
    String[] values=Arrays.copyOfRange(f,2,f.length);check(table,values);
    if(table.name.equals("growth")){info.days++;info.xp+=Double.parseDouble(values[3]);}
    if(table.name.equals("meta"))info.xp+=Double.parseDouble(values[1]);
    if(sink!=null)sink.row(table,values);
   }else throw broken();
  }
  throw broken(); // the last line is missing
 }

 private static Table table(String name){for(Table t:TABLES)if(t.name.equals(name))return t;return null;}
 private static void check(Table t,String[] values) throws IOException {
  if(values.length!=t.columns.length)throw broken();
  try{
   for(int i=0;i<values.length;i++)switch(t.types.charAt(i)){
    case 'L':whole(values[i]);break;
    case 'R':double v=Double.parseDouble(values[i]);if(!(v>=0&&v<=1e12))throw broken();break;
    case 'D':if(!LocalDate.parse(values[i]).toString().equals(values[i]))throw broken();break;
    default:
   }
  }catch(RuntimeException e){throw broken();}
  // A lone wrong value here would break the XP total or the statistics for good.
  if(t.name.equals("meta")&&!values[0].equals("legacy_xp")||t.name.equals("growth")&&whole(values[2])>15||t.name.equals("spans")&&whole(values[1])<=whole(values[0]))throw broken();
 }
 private static long whole(String s) throws IOException {try{long v=Long.parseLong(s);if(v>=0)return v;}catch(NumberFormatException ignored){}throw broken();}
 private static IOException broken(){return new IOException("백업 파일이 손상됐어요. 기록은 바꾸지 않았어요");}

 /** Text to one field and back. Also used to put a list of names into one setting. */
 static String join(Collection<String> names){StringBuilder out=new StringBuilder();for(String s:new TreeSet<>(names)){if(out.length()>0)out.append('\n');out.append(s);}return out.toString();}
 static Set<String> split(String joined){Set<String> out=new HashSet<>();for(String s:joined.split("\n"))if(!s.isEmpty())out.add(s);return out;}
 static String escape(String s){return s==null?"":s.replace("\\","\\\\").replace("\t","\\t").replace("\n","\\n").replace("\r","\\r");}
 static String unescape(String s) throws IOException {
  if(s.indexOf('\\')<0)return s;StringBuilder out=new StringBuilder();
  for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c!='\\'){out.append(c);continue;}if(++i==s.length())throw broken();
   switch(s.charAt(i)){case '\\':out.append('\\');break;case 't':out.append('\t');break;case 'n':out.append('\n');break;case 'r':out.append('\r');break;default:throw broken();}}
  return out.toString();
 }
}

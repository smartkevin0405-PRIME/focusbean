package app.bean.focus;
import java.io.*;
import java.util.*;
public class BackupFormatTest {
 static int n;
 static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
 static BackupFormat.Info read(String file,BackupFormat.Sink sink) throws IOException {return BackupFormat.read(new BufferedReader(new StringReader(file)),sink);}
 static void refused(String file,String word){n++;try{read(file,null);}catch(IOException e){if(e.getMessage().contains(word))return;throw new AssertionError("wrong reason: "+e.getMessage());}throw new AssertionError("accepted: "+file);}
 static BackupFormat.Table table(String name){for(BackupFormat.Table t:BackupFormat.TABLES)if(t.name.equals(name))return t;throw new AssertionError(name);}
 static final Map<String,String> settings=new LinkedHashMap<>();static final List<String> rows=new ArrayList<>();
 static final BackupFormat.Sink KEEP=new BackupFormat.Sink(){
  public void setting(String key,String value){settings.put(key,value);}
  public void row(BackupFormat.Table t,String[] v){rows.add(t.name+Arrays.toString(v));}
 };
 public static void main(String[] args) throws IOException {
  String odd="탭\t줄\n역\\슬래시\\n\r끝";StringWriter text=new StringWriter();
  BackupFormat.Writer w=new BackupFormat.Writer(text,1798675200000L,"0.15-beta");
  w.setting("schedules","1,31,540,50,1;2,96,600,60,0");w.setting("focus_days","");
  w.row(table("channels"),new String[]{"/channel/x",odd,"lecture"});
  w.row(table("growth"),new String[]{"2026-12-30","3000000","8","50.5"});
  w.row(table("growth"),new String[]{"2026-12-31","60000","9","1"});
  w.row(table("meta"),new String[]{"legacy_xp","10.25"});
  w.row(table("spans"),new String[]{"5","9","lecture","","internal"});w.end();
  String file=text.toString();BackupFormat.Info info=read(file,KEEP);
  check(info.days==2&&info.schedules==2&&Math.abs(info.xp-61.75)<1e-9&&info.created==1798675200000L&&info.app.equals("0.15-beta"),"summary");
  check(settings.size()==2&&settings.get("focus_days").isEmpty(),"an empty value survives");
  check(rows.size()==5&&rows.get(0).equals("channels[/channel/x, "+odd+", lecture]"),"tabs and line breaks survive");
  check(rows.get(4).equals("spans[5, 9, lecture, , internal]"),"an empty column survives");
  for(BackupFormat.Table t:BackupFormat.TABLES)check(t.types.length()==t.columns.length,"one type per column: "+t.name);
  // Nothing that is cut off, changed or foreign is accepted.
  String[] lines=file.split("\n");
  refused("","백업 파일이 아니");refused("PK\u0003\u0004","백업 파일이 아니");
  refused(file.substring(0,file.lastIndexOf("END")),"손상");
  refused(file.replace(lines[3]+"\n",""),"손상");
  refused(file+"x\n","손상");
  refused(file.replace("BACKUP\t1\t","BACKUP\t2\t"),"업데이트");
  refused(file.replace("50.5","NaN"),"손상");refused(file.replace("50.5","-1"),"손상");refused(file.replace("10.25","many"),"손상");
  refused(file.replace("legacy_xp","other"),"손상");refused(file.replace("2026-12-30","2026-13-30"),"손상");
  refused(file.replace("3000000\t8","3000000\t16"),"손상");refused(file.replace("spans\t5\t9","spans\t9\t9"),"손상");
  refused(file.replace("\tinternal",""),"손상");refused(file.replace("\\\\n","\\q"),"손상");
  check(read(file.replace("END\t7","T\tlater\t1\nP\tlater\t1\nEND\t9"),null).days==2,"unknown tables and settings of the same version are left out");
  check(BackupFormat.split(BackupFormat.join(Arrays.asList("b.c","a.b"))).equals(new HashSet<>(Arrays.asList("a.b","b.c")))&&BackupFormat.split("").isEmpty(),"list of names");
  System.out.println("Backup format: "+n+" checks passed");
 }
}

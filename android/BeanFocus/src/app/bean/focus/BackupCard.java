package app.bean.focus;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;

/** Saves the records and settings to a file the person chooses, and brings them back after a reinstall. */
final class BackupCard {
 private static final int SAVE=73,OPEN=74;
 private static final long LIMIT=200L*1024*1024;
 private final MainActivity activity;private Button save,open;private TextView status;private boolean busy;
 BackupCard(MainActivity a){activity=a;}

 void build(){
  LinearLayout c=activity.card();c.addView(activity.text("기록 백업 · 복원",20,Color.rgb(29,60,49)));
  c.addView(activity.text("앱을 삭제하면 기록이 사라집니다. 삭제하거나 휴대폰을 바꾸기 전에 파일로 저장해 두세요.",14,Color.DKGRAY));
  save=activity.button(c,"백업 파일 저장",v->pick(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"집중콩-백업-"+LocalDate.now()+".beanfocus"),SAVE));
  open=activity.button(c,"백업 파일에서 복원",v->pick(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"),OPEN));
  status=activity.text("",13,Color.rgb(36,116,92));status.setVisibility(android.view.View.GONE);c.addView(status);
  activity.note(c,"파일에 담기는 것","XP, 집중 기록과 목표, 예약, 통계, 채널 분류, 차단 설정과 게임 목록을 담습니다. 채널 이름과 이용 시간이 암호 없이 들어 있으니 다른 사람과 공유하지 마세요. 진행 중인 잠금과 안드로이드 권한은 담지 않습니다. 복원하면 지금 기록은 백업 내용으로 바뀌며, 집중 잠금 중에는 복원할 수 없습니다.");
 }
 void refresh(){if(save==null)return;save.setEnabled(!busy);open.setEnabled(!busy&&!FocusLock.active(activity));}

 private void pick(Intent intent,int request){
  try{activity.startActivityForResult(intent.addCategory(Intent.CATEGORY_OPENABLE),request);}catch(RuntimeException e){say("파일 선택 화면을 열지 못했어요");}
 }
 void answered(int request,int result,Intent data){
  if(request!=SAVE&&request!=OPEN||result!=Activity.RESULT_OK||data==null||data.getData()==null)return;
  if(request==SAVE)save(data.getData());else check(data.getData());
 }

 private interface Work {Runnable run() throws Exception;}
 /** Off the main thread; what it returns then runs on the main thread. */
 private void work(String message,Work task){
  if(busy)return;busy=true;say(message);refresh();
  new Thread(()->{
   Runnable next;try{next=task.run();}catch(Exception e){String why=e instanceof IOException&&e.getMessage()!=null?e.getMessage():"작업하지 못했어요 · "+e.getClass().getSimpleName();next=()->say(why);}
   Runnable then=next;activity.runOnUiThread(()->{busy=false;if(!activity.isDestroyed()){then.run();refresh();}});
  },"BeanFocus-backup").start();
 }
 private void say(String text){status.setText(text);status.setVisibility(android.view.View.VISIBLE);}
 private File temp(String name){return new File(activity.getCacheDir(),name);}
 private static BufferedReader reader(File f) throws IOException {return new BufferedReader(new InputStreamReader(new FileInputStream(f),StandardCharsets.UTF_8));}
 private static BackupFormat.Info read(File f,BackupFormat.Sink sink) throws IOException {try(BufferedReader in=reader(f)){return BackupFormat.read(in,sink);}}
 private static void copy(InputStream in,OutputStream out) throws IOException {
  byte[] bytes=new byte[32768];long count=0;int n;while((n=in.read(bytes))!=-1){count+=n;if(count>LIMIT)throw new IOException("파일이 너무 커요");out.write(bytes,0,n);}
 }

 private void save(Uri target){
  Context app=activity.getApplicationContext();File file=temp("backup.part");
  work("백업 파일을 만드는 중…",()->{
   try{
    // Written here first: the chosen place may be a slow cloud folder, and the database is locked meanwhile.
    try(Writer out=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(file),StandardCharsets.UTF_8))){
     BackupFormat.Writer w=new BackupFormat.Writer(out,System.currentTimeMillis(),app.getPackageManager().getPackageInfo(app.getPackageName(),0).versionName);
     BackupSettings.write(app,w);AnalyticsDb.get(app).export(w);w.end();
    }
    BackupFormat.Info info=read(file,null); // better to learn now than after the app was removed
    try(InputStream in=new FileInputStream(file);OutputStream out=app.getContentResolver().openOutputStream(target,"w")){if(out==null)throw new IOException("선택한 위치에 저장하지 못했어요");copy(in,out);}
    return ()->say("백업했어요 · "+summary(info));
   }catch(Exception e){
    try{DocumentsContract.deleteDocument(app.getContentResolver(),target);}catch(Exception ignored){} // no half file that looks like a backup
    throw e;
   }finally{file.delete();}
  });
 }

 private void check(Uri source){
  Context app=activity.getApplicationContext();File file=temp("restore.part");
  work("백업 파일을 확인하는 중…",()->{
   try{
    try(InputStream in=app.getContentResolver().openInputStream(source);OutputStream out=new FileOutputStream(file)){if(in==null)throw new IOException("파일을 열지 못했어요");copy(in,out);}
    BackupFormat.Info info=read(file,null);
    return ()->{say("");status.setVisibility(android.view.View.GONE);new AlertDialog.Builder(activity).setTitle("이 백업으로 바꿀까요?").setMessage(summary(info)+"\n\n지금 앱에 있는 기록과 설정은 지워지고 백업 내용으로 바뀝니다. 되돌릴 수 없습니다.").setNegativeButton("취소",(d,w)->file.delete()).setOnCancelListener(d->file.delete()).setPositiveButton("복원",(d,w)->restore(file)).show();};
   }catch(Exception e){file.delete();throw e;}
  });
 }
 private void restore(File file){
  if(FocusLock.active(activity)){file.delete();say("집중 잠금 중에는 복원할 수 없어요");return;}
  Context app=activity.getApplicationContext();
  work("복원하는 중…",()->{
   try{
    Map<String,String> settings=new HashMap<>();
    AnalyticsDb.get(app).restore(into->read(file,new BackupFormat.Sink(){
     public void setting(String key,String value){settings.put(key,value);}
     public void row(BackupFormat.Table t,String[] values) throws IOException {into.row(t,values);}
    }));
    return ()->{
     boolean all=BackupSettings.restore(app,settings,LocalDateTime.now());
     FocusService.reload();ScheduleAlarm.sync(app);FocusWidget.refresh(app,true);
     say(all?"복원했어요. 접근성, 알림 같은 안드로이드 권한은 직접 켜 주세요.":"통계와 XP는 복원했지만, 그사이 집중 잠금이 시작돼 설정·예약·목표는 바꾸지 못했어요. 잠금이 끝난 뒤 다시 복원하세요.");
    };
   }finally{file.delete();}
  });
 }
 private static String summary(BackupFormat.Info i){
  return Instant.ofEpochMilli(i.created).atZone(ZoneId.systemDefault()).toLocalDate()+"에 저장 · "+(long)i.xp+" XP · 기록 "+i.days+"일 · 예약 "+i.schedules+"개";
 }
}

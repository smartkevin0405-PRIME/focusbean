package app.bean.focus;

import android.content.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Executes the real provider and blocker with host files and Android API fakes. */
public class SamsungContentBlockerCacheTest {
 static final Uri URI=Uri.parse("content://app.bean.focus.contentBlocker.contentProvider");
 static final AtomicInteger checks=new AtomicInteger();
 static void ok(boolean value,String message){checks.incrementAndGet();if(!value)throw new AssertionError(message);}
 static class TestContext extends Context {
  final File directory;final List<Intent> broadcasts=Collections.synchronizedList(new ArrayList<Intent>());
  TestContext(File directory){this.directory=directory;}
  @Override public File getFilesDir(){return directory;}
  @Override public void sendBroadcast(Intent intent){broadcasts.add(intent);}
 }
 static void await(CountDownLatch latch) {
  try{if(!latch.await(5,TimeUnit.SECONDS))throw new AssertionError("latch deadline");}
  catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
 }
 static ShortsFilterProvider provider(Context c,String caller){ShortsFilterProvider p=new ShortsFilterProvider();p.attach(c,caller);return p;}
 static String read(ParcelFileDescriptor descriptor) throws IOException {
  ByteArrayOutputStream out=new ByteArrayOutputStream();FileInputStream in=new FileInputStream(descriptor.getFileDescriptor());
  byte[] buffer=new byte[1024];int count;while((count=in.read(buffer))!=-1)out.write(buffer,0,count);
  return new String(out.toByteArray(),StandardCharsets.UTF_8);
 }
 static String fetch(ShortsFilterProvider provider) throws IOException {
  try(ParcelFileDescriptor fd=provider.openFile(URI,"r")){ok(fd.mode==ParcelFileDescriptor.MODE_READ_ONLY,"read-only mode");return read(fd);}
 }
 static void active(Context c,boolean value){Prefs.get(c).edit().putBoolean("enabled",true).putBoolean("shorts",value).apply();}
 static File directory(Path root,String name) throws IOException {return Files.createDirectory(root.resolve(name)).toFile();}
 static void unchanged(File file,long stamp) throws IOException {ok(Files.getLastModifiedTime(file.toPath()).toMillis()==stamp,"cached file was rewritten");}
 static void noTemp(File dir){String[] files=dir.list((d,name)->name.endsWith(".tmp"));ok(files!=null&&files.length==0,"partial file left behind");}
 static void rejected(ShortsFilterProvider provider,String mode) throws IOException {
  try{provider.openFile(URI,mode).close();throw new AssertionError("accepted mode: "+mode);}
  catch(FileNotFoundException expected){checks.incrementAndGet();}
 }
 static void lockIsolation(Path root) throws Exception {
  ExecutorService pool=Executors.newFixedThreadPool(2);
  CountDownLatch reading=new CountDownLatch(1),releaseRead=new CountDownLatch(1);
  File readDir=directory(root,"blocked-read");
  TestContext slowRead=new TestContext(readDir){@Override public File getFilesDir(){reading.countDown();await(releaseRead);return super.getFilesDir();}};
  TestContext ui=new TestContext(readDir);active(ui,true);
  Future<String> readTask=pool.submit(()->fetch(provider(slowRead,"external.reader")));
  try{
   await(reading);
   Future<?> sync=pool.submit(()->{SamsungContentBlocker.browserChanged(SamsungContentBlocker.BROWSERS[0]);SamsungContentBlocker.sync(ui);});
   sync.get(5,TimeUnit.SECONDS);
   ok(ui.broadcasts.size()==2,"slow file read must not block UI sync broadcasts");
   ok(!readTask.isDone(),"read still paused while sync completed");
  }finally{releaseRead.countDown();pool.shutdown();}
  ok(ShortsFilterRules.text(true).equals(readTask.get(5,TimeUnit.SECONDS)),"paused read result");
  ok(pool.awaitTermination(5,TimeUnit.SECONDS),"read workers terminated");

  // Reverse direction: a slow broadcast holding the sync monitor must not hold up reads.
  ExecutorService reverse=Executors.newFixedThreadPool(2);
  CountDownLatch broadcasting=new CountDownLatch(1),releaseBroadcast=new CountDownLatch(1);
  TestContext slowSync=new TestContext(readDir){@Override public void sendBroadcast(Intent intent){broadcasting.countDown();await(releaseBroadcast);super.sendBroadcast(intent);}};
  SamsungContentBlocker.browserChanged(SamsungContentBlocker.BROWSERS[0]);
  Future<?> syncTask=reverse.submit(()->SamsungContentBlocker.sync(slowSync));
  try{
   await(broadcasting);
   Future<String> fastRead=reverse.submit(()->fetch(provider(ui,"external.reader")));
   ok(ShortsFilterRules.text(true).equals(fastRead.get(5,TimeUnit.SECONDS)),"sync monitor must not block provider reads");
   ok(!syncTask.isDone(),"sync still paused while read completed");
  }finally{releaseBroadcast.countDown();reverse.shutdown();}
  syncTask.get(5,TimeUnit.SECONDS);ok(reverse.awaitTermination(5,TimeUnit.SECONDS),"sync workers terminated");
 }
 public static void main(String[] args) throws Exception {
  Path root=Files.createTempDirectory(Paths.get("build"),"samsung-cache-test-");
  TestContext context=new TestContext(directory(root,"states"));
  ShortsFilterProvider publicReader=provider(context,"external.reader");
  for(String mode:new String[]{null,"","w","rw","rwt","ra","rt","a"})rejected(publicReader,mode);
  rejected(new ShortsFilterProvider(),"r");
  active(context,true);
  File on;long stamp=1600000000000L;
  try(ParcelFileDescriptor initial=publicReader.openFile(URI,"r")){
   on=initial.file;ok(ShortsFilterRules.text(true).equals(read(initial)),"first ON rules");
  }
  Files.setLastModifiedTime(on.toPath(),FileTime.fromMillis(stamp));
  for(int i=0;i<50;i++)ok(ShortsFilterRules.text(true).equals(fetch(publicReader)),"repeat ON rules");
  unchanged(on,stamp);
  ok(Prefs.get(context).getLong("samsung_blocker_served_wall",0)==0,"unrestricted reader cannot overwrite Samsung fetch time");
  try(ParcelFileDescriptor heldOn=publicReader.openFile(URI,"r")){
   active(context,false);
   try(ParcelFileDescriptor heldOff=publicReader.openFile(URI,"r")){
    File off=heldOff.file;ok(!on.equals(off),"ON and OFF must have separate files");
    ok(ShortsFilterRules.text(false).equals(read(heldOff)),"OFF rules");
    Files.setLastModifiedTime(off.toPath(),FileTime.fromMillis(stamp));
    for(int i=0;i<50;i++)ok(ShortsFilterRules.text(false).equals(fetch(publicReader)),"repeat OFF rules");
    unchanged(off,stamp);
    active(context,true);ok(ShortsFilterRules.text(true).equals(fetch(publicReader)),"ON after OFF");
    unchanged(on,stamp);unchanged(off,stamp);
    ok(ShortsFilterRules.text(true).equals(read(heldOn)),"held ON descriptor survives OFF/ON transition");
   }
  }
  noTemp(context.directory);
  ok(ShortsFilterRules.text(true).equals(fetch(provider(context,SamsungContentBlocker.BROWSERS[0]))),"Samsung reader rules");
  ok(Prefs.get(context).getLong("samsung_blocker_served_wall",0)>0,"Samsung fetch time retained");
  // Correct preexisting bytes on first use in a process/directory, then leave the file alone.
  TestContext stale=new TestContext(directory(root,"stale"));
  Path old=stale.directory.toPath().resolve("samsung_shorts_filters_on.txt");Files.write(old,"outdated".getBytes(StandardCharsets.UTF_8));
  ok(ShortsFilterRules.text(true).equals(fetch(provider(stale,null))),"stale file replaced before publication");
  noTemp(stale.directory);
  Files.delete(old);
  ok(ShortsFilterRules.text(true).equals(fetch(provider(stale,null))),"missing cached file recovered");
  // Concurrent cold reads see complete, identical files, including callers without a package.
  TestContext parallel=new TestContext(directory(root,"parallel"));
  ExecutorService readers=Executors.newFixedThreadPool(8);List<Future<String>> results=new ArrayList<>();
  try{
   for(int i=0;i<32;i++)results.add(readers.submit(()->fetch(provider(parallel,null))));
   for(Future<String> result:results)ok(ShortsFilterRules.text(true).equals(result.get(5,TimeUnit.SECONDS)),"concurrent cold read");
  }finally{readers.shutdownNow();}
  ok(readers.awaitTermination(5,TimeUnit.SECONDS),"parallel workers terminated");noTemp(parallel.directory);
  // Failed preparation is not cached; a subsequent readable directory works.
  File bad=Files.createFile(root.resolve("not-a-directory")).toFile();
  rejected(provider(new TestContext(bad),"external.reader"),"r");
  ok(ShortsFilterRules.text(true).equals(fetch(provider(parallel,null))),"read recovers after preparation failure");
  Prefs.get(context).edit().putBoolean("enabled",false).apply();
  ok(ShortsFilterRules.text(false).equals(fetch(publicReader)),"master switch OFF selects OFF file");
  lockIsolation(root);
  ok("text/plain".equals(publicReader.getType(URI)),"MIME unchanged");
  ok(publicReader.query(URI,null,null,null,null)==null&&publicReader.insert(URI,new ContentValues())==null&&publicReader.update(URI,new ContentValues(),null,null)==0&&publicReader.delete(URI,null,null)==0,"provider still read-only");
  System.out.println("Samsung filter cache/provider: "+checks+" checks passed (host files and Android fakes, not a device test)");
 }
}

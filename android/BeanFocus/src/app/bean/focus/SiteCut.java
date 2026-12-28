package app.bean.focus;
import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.os.*;
import android.system.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Cuts YouTube off from Samsung Browser and from no other app. The tunnel carries nothing but the name look-ups
 * of that browser: YouTube's names do not exist there, all others are asked for unchanged. Pages and videos
 * never pass through this app, and nothing is written down but a count.
 */
public class SiteCut extends VpnService {
 /** Two free addresses inside the phone; nothing with them leaves it. */
 private static final String HERE="10.111.222.2",NAMES="10.111.222.1";
 private static volatile SiteCut current;private static volatile int refused;private static volatile String trouble="";
 /** Android or the person ended the connection; it comes back only when the mode is chosen again. */
 private static volatile boolean ended;
 private volatile ParcelFileDescriptor tunnel;private ExecutorService asks;private FileDescriptor stop;

 static boolean on(){SiteCut s=current;return s!=null&&s.tunnel!=null;}
 /** Only for the chosen mode: asking Android already ends another app's VPN once this one was allowed before. */
 private static boolean allowed(Context c){try{return prepare(c)==null;}catch(RuntimeException e){return false;}}
 static String missing(Context c){return on()?"":ended?"VPN 연결이 꺼졌어요. 다시 연결해 주세요":allowed(c)?"":"VPN 연결을 허용해 주세요";}
 static int refused(){return refused;}
 private static boolean wanted(Context c){return Prefs.shorts(c)&&ModeStore.mode(c)==ShortsMode.CUT;}
 static void chosen(Context c){ended=false;refused=0;trouble="";sync(c);}
 /** Follows the chosen mode and the blocking switches. */
 static void sync(Context c){
  SiteCut s=current;if(!wanted(c)){if(s!=null)s.finish();return;}
  if(ended||s!=null||!allowed(c))return;
  try{c.startService(new Intent(c,SiteCut.class));}catch(RuntimeException e){trouble="시작하지 못함 "+e.getClass().getSimpleName();}
 }
 static String state(Context c){return on()?"유튜브 접속 끊는 중 · 막은 요청 "+refused+"회"+trouble(c):trouble.isEmpty()?"연결 안 됨":trouble;}
 private static String trouble(Context c){String own=privateNames(c);return own.isEmpty()?trouble.isEmpty()?"":" · "+trouble:" · 휴대폰의 ‘프라이빗 DNS’가 켜져 있어 듣지 않을 수 있어요";}
 /** A private name server set by hand is asked instead of ours. */
 private static String privateNames(Context c){
  if(Build.VERSION.SDK_INT<28)return "";LinkProperties net=network(c);String name=net==null?null:net.getPrivateDnsServerName();return name==null?"":name;
 }
 private static LinkProperties network(Context c){
  try{ConnectivityManager m=(ConnectivityManager)c.getSystemService(CONNECTIVITY_SERVICE);Network n=m==null?null:m.getActiveNetwork();return n==null?null:m.getLinkProperties(n);}catch(RuntimeException e){return null;}
 }

 @Override public int onStartCommand(Intent i,int flags,int id){
  if(!wanted(this)||ended){finish();return START_NOT_STICKY;}
  current=this;if(tunnel==null)try{open();}catch(RuntimeException|IOException e){trouble="연결하지 못함 "+e.getClass().getSimpleName();}
  if(tunnel==null){finish();return START_NOT_STICKY;}
  return START_STICKY;
 }
 private void open() throws IOException {
  Builder b=new Builder().setSession("집중콩 · 삼성 브라우저 유튜브 끊기").setMtu(1500);
  int browsers=0;for(String p:DeviceConstants.SAMSUNG_BROWSERS)try{b.addAllowedApplication(p);browsers++;}catch(PackageManager.NameNotFoundException ignored){}
  if(browsers==0){trouble="삼성 브라우저가 없어요";return;} // without this list every app would be meant
  b.addAddress(HERE,32).addDnsServer(NAMES).addRoute(NAMES,32).allowFamily(OsConstants.AF_INET).allowFamily(OsConstants.AF_INET6);
  b.setConfigureIntent(PendingIntent.getActivity(this,2,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_IMMUTABLE));
  if(Build.VERSION.SDK_INT>=29)b.setMetered(false);
  ParcelFileDescriptor t=b.establish();if(t==null){trouble="VPN 연결이 허용되지 않았어요";return;}
  FileDescriptor[] pipe;try{pipe=Os.pipe();}catch(ErrnoException e){t.close();throw new IOException(e);}
  asks=new ThreadPoolExecutor(0,12,10,TimeUnit.SECONDS,new SynchronousQueue<>(),new ThreadPoolExecutor.DiscardPolicy()); // a dropped question is asked again
  ExecutorService pool=asks;stop=pipe[1];tunnel=t;trouble="";
  new Thread(()->serve(t,pipe[0],pool),"BeanFocus-names").start();
 }
 /** Sleeps until a question comes or the pipe is closed; only then is the tunnel closed, so Android ends it at once. */
 private void serve(ParcelFileDescriptor t,FileDescriptor closing,ExecutorService pool){
  byte[] buffer=new byte[4096];StructPollfd question=new StructPollfd(),end=new StructPollfd();
  question.fd=t.getFileDescriptor();question.events=(short)OsConstants.POLLIN;end.fd=closing;end.events=(short)OsConstants.POLLIN;
  try{
   while(tunnel==t){
    Os.poll(new StructPollfd[]{question,end},-1);if(end.revents!=0||(question.revents&OsConstants.POLLIN)==0)break;
    int n=Os.read(question.fd,buffer,0,buffer.length);DnsRules.Ask ask=n<=0?null:DnsRules.read(buffer,n);if(ask==null)continue;
    if(DnsRules.blocked(ask.name)){refused++;write(t,ask.refusal());}
    else pool.execute(()->{byte[] answer=forward(ask.data);if(answer!=null)write(t,ask.reply(answer));});
   }
  }catch(ErrnoException|IOException|RuntimeException broken){if(tunnel==t)trouble="연결 오류 "+broken.getClass().getSimpleName();}
  synchronized(this){if(tunnel==t)tunnel=null;try{t.close();}catch(IOException ignored){}try{Os.close(closing);}catch(ErrnoException ignored){}}
  pool.shutdownNow();
 }
 private synchronized void write(ParcelFileDescriptor t,byte[] packet){if(tunnel==t)try{Os.write(t.getFileDescriptor(),packet,0,packet.length);}catch(ErrnoException|IOException ignored){}}
 /** Asks the name servers of the network in use, as the browser would have done by itself. */
 private byte[] forward(byte[] question){
  LinkProperties net=network(this);if(net==null)return null;
  for(InetAddress server:net.getDnsServers())try(DatagramSocket socket=new DatagramSocket()){
   protect(socket);socket.setSoTimeout(2500);socket.connect(server,53);socket.send(new DatagramPacket(question,question.length));
   DatagramPacket p=new DatagramPacket(new byte[4096],4096);socket.receive(p);
   if(p.getLength()>12&&p.getData()[0]==question[0]&&p.getData()[1]==question[1])return Arrays.copyOf(p.getData(),p.getLength());
  }catch(IOException|RuntimeException next){}
  return null;
 }
 private synchronized void close(){tunnel=null;FileDescriptor end=stop;stop=null;if(end!=null)try{Os.close(end);}catch(ErrnoException ignored){}}
 private void finish(){close();if(current==this)current=null;stopSelf();}
 @Override public void onRevoke(){ended=true;finish();}
 @Override public void onDestroy(){close();if(current==this)current=null;super.onDestroy();}
}

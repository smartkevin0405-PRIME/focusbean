package app.bean.focus;
public class ConnectionNoticeTest {
 static int n;
 static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
 public static void main(String[] args){
  long late=ConnectionNotice.GRACE;
  check(ConnectionNotice.app(true,true,true,0).isEmpty(),"connected");
  check(ConnectionNotice.app(false,false,false,late).isEmpty(),"blocking off and no schedule");
  check(ConnectionNotice.app(true,false,false,0).contains("꺼져"),"switched off: said at once");
  check(ConnectionNotice.app(true,true,false,late-1).isEmpty(),"still connecting after the app started");
  check(ConnectionNotice.app(true,true,false,late).contains("끊겨"),"allowed but not connected");
  check(ConnectionNotice.widget(true,false).contains("꺼짐")&&ConnectionNotice.widget(true,true).isEmpty()&&ConnectionNotice.widget(false,false).isEmpty(),"widget follows the setting");
  System.out.println("Connection notice: "+n+" checks passed");
 }
}

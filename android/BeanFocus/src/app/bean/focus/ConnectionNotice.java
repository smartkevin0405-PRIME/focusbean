package app.bean.focus;

/** Says that blocking is not running, so a switch that still looks on is never the only sign. */
final class ConnectionNotice {
 /** After the app starts, Android needs a moment to connect the service again. */
 static final long GRACE=5000;
 private ConnectionNotice(){}

 /**
  * Text for the main screen, or "" when all is well.
  * @param needed blocking or a schedule is switched on
  * @param allowed accessibility is switched on in Android's settings
  * @param offline how long this screen has seen no connected service, in milliseconds
  */
 static String app(boolean needed,boolean allowed,boolean connected,long offline){
  if(!needed||connected)return "";
  if(!allowed)return "접근성이 꺼져 있어 게임과 외부 브라우저를 차단하지 못하고 있어요. 눌러서 켜기";
  return offline<GRACE?"":"접근성 연결이 끊겨 차단이 멈췄어요. 눌러서 집중콩을 껐다 켜 주세요";
 }

 /** One short line. The widget can only trust the setting: its process may have started just now. */
 static String widget(boolean needed,boolean allowed){return needed&&!allowed?"접근성 꺼짐 · 차단 안 됨":"";}
}

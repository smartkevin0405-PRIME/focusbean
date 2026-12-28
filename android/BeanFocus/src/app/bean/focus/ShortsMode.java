package app.bean.focus;
import java.util.*;

/**
 * Ways to deal with YouTube in Samsung Browser, which hides its page from accessibility services. Which of them
 * a phone allows only shows on that phone, so they ship together and exactly one is used at a time.
 * The list is in the order for trying them. No Android types, so it is unit-tested.
 */
final class ShortsMode {
 /** Who decides about a page: nobody here, its look and then its address, its look alone, its address alone; or everything is covered. */
 static final int NONE=0,BOTH=1,LOOK=2,ADDRESS=3,ALL=4;
 /** id is stored on the phone and must stay. does: what happens, in one sentence. limit: what to expect from it. */
 final String id,name,does,limit;final int policy;
 /** Ordinary videos in this browser are stopped too. */
 final boolean whole;
 private ShortsMode(String id,String name,int policy,boolean whole,String does,String limit){this.id=id;this.name=name;this.policy=policy;this.whole=whole;this.does=does;this.limit=limit;}

 static final ShortsMode AUTO=new ShortsMode("auto","자동",BOTH,false,"화면 모양으로 쇼츠를 알아채고, 주소창을 잠깐 열어 확인한 뒤 뒤로 보냅니다.","확인하는 1초 안팎에는 화면이 가려집니다.");
 static final ShortsMode SHAPE=new ShortsMode("look","화면 모양",LOOK,false,"세로 영상이 화면을 꽉 채우면 바로 뒤로 보냅니다. 주소는 보지 않습니다.","가장 빠르지만, 세로로 꽉 찬 일반 영상도 막힐 수 있습니다.");
 static final ShortsMode BAR=new ShortsMode("bar","주소창",ADDRESS,false,"화면이 바뀔 때마다 주소창을 열어 쇼츠 주소인지 확인합니다.","확인할 때마다 화면이 잠깐 가려집니다.");
 static final ShortsMode ASSIST=new ShortsMode("assist","어시스턴트",ADDRESS,false,"기본 어시스턴트 앱이 되어 전체 주소를 직접 받습니다. 주소창은 열지 않습니다.","확인할 때 화면 가장자리가 잠깐 빛날 수 있습니다. 그동안 제미나이·빅스비는 기본 어시스턴트가 아닙니다.");
 static final ShortsMode READER=new ShortsMode("reader","화면 읽기",NONE,false,"화면을 읽어 주는 앱처럼 연결해 페이지 내용을 직접 읽습니다.","삼성 브라우저가 내용을 주지 않으면 이 방식으로는 막지 못합니다.");
 static final ShortsMode RULES=new ShortsMode("rules","브라우저 규칙",NONE,false,"삼성 브라우저의 광고 차단 기능이 쇼츠를 직접 막습니다.","이 모드에서는 집중콩이 화면을 보지 않습니다. 규칙이 등록돼 있어야 막힙니다.");
 static final ShortsMode MOVE=new ShortsMode("move","옮겨 보기",ALL,true,"삼성 브라우저에서 유튜브를 열면 쇼츠를 막는 다른 화면으로 옮깁니다.","보던 영상의 주소를 읽지 못하면 유튜브 홈이 열립니다.");
 static final ShortsMode COVER=new ShortsMode("cover","모두 가리기",ALL,true,"삼성 브라우저의 유튜브를 모두 가립니다.","일반 영상도 가려집니다. 가려진 화면의 버튼으로 다른 곳에서 이어 볼 수 있습니다.");
 static final ShortsMode CUT=new ShortsMode("cut","접속 끊기",NONE,true,"삼성 브라우저에서만 유튜브 접속을 끊습니다. 화면을 읽지 못해도 막힙니다.","일반 영상도 열리지 않습니다. VPN 기능으로 유튜브 주소 찾기만 막고, 다른 VPN과는 함께 쓸 수 없습니다.");
 static final List<ShortsMode> LIST=Collections.unmodifiableList(Arrays.asList(AUTO,SHAPE,BAR,ASSIST,READER,RULES,MOVE,COVER,CUT));

 /** An unknown name, for example from a newer version, is the automatic mode. */
 static ShortsMode of(String id){for(ShortsMode m:LIST)if(m.id.equals(id))return m;return AUTO;}
 /** 1 for the first. */
 int number(){return LIST.indexOf(this)+1;}
 String title(){return number()+"/"+LIST.size()+"  "+name;}
 /** The next mode, or with -1 the one before; round and round. */
 ShortsMode step(int by){int n=LIST.size();return LIST.get(((LIST.indexOf(this)+by)%n+n)%n);}
 boolean last(){return number()==LIST.size();}
 @Override public String toString(){return id;}
}

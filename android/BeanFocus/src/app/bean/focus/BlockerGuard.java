package app.bean.focus;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

/** Native Samsung ad blocker rows only; unknown or incomplete trees never decide. */
final class BlockerGuard {
 static final int NONE=0,OFF=1,ON=2;
 private static final int ROW_LEVELS=4,ROW_NODES=24,NATIVE_NODES=180;
 private BlockerGuard(){}
 static boolean surface(String pkg){return pkg!=null&&DeviceConstants.SAMSUNG_BROWSERS.contains(pkg);}

 /** Remembers an observed ON for this lock and browser, including across screen changes. */
 static final class LockState {
  private String lock="";private final Set<String> enabled=new HashSet<>();
  void scope(String id){if(!lock.equals(id)){lock=id;enabled.clear();}}
  boolean observe(String id,String pkg,int state){
   scope(id);if(id.isEmpty()||!surface(pkg))return false;
   if(state==ON)enabled.add(pkg);
   return state==ON||state==OFF&&enabled.contains(pkg);
  }
 }
 /** Fed by the browser's existing native walk: no global text query or web descent. */
 static final class Collector implements AutoCloseable {
  private boolean settings;
  // A visible text label wins; a content description names the row only when no text does.
  private AccessibilityNodeInfo textLabel,describedLabel;private int textLabels,describedLabels;
  void visit(AccessibilityNodeInfo n){
   if(!BrowserInspector.onScreen(n)||n.isEditable()||web(n))return;
   String text=trim(n.getText()),description=trim(n.getContentDescription());
   settings|=heading(text)||heading(description);
   if(DeviceConstants.APP_LABEL.equals(text)){if(textLabels++==0)textLabel=AccessibilityNodeInfo.obtain(n);}
   else if(DeviceConstants.APP_LABEL.equals(description)){if(describedLabels++==0)describedLabel=AccessibilityNodeInfo.obtain(n);}
  }
  private AccessibilityNodeInfo label(){return textLabels>0?(textLabels==1?textLabel:null):(describedLabels==1?describedLabel:null);}
  int state(boolean complete){
   try(Row row=row(complete)){return row.state();}
  }
  public void close(){
   if(textLabel!=null){textLabel.recycle();textLabel=null;}
   if(describedLabel!=null){describedLabel.recycle();describedLabel=null;}
  }
  private Row row(boolean complete){AccessibilityNodeInfo label=label();return complete&&settings&&label!=null?rowSwitch(label):new Row();}
 }
 private static boolean heading(String text){return "광고 차단 기능".equals(text)||"광고 차단기".equals(text)||"ad blockers".equalsIgnoreCase(text)||"ad blocker".equalsIgnoreCase(text);}

 static int ownSwitch(AccessibilityNodeInfo root){try(Row row=read(root)){return row.state();}}
 /** A fresh, still-OFF verified switch is the only node this guard may click. */
 static boolean restore(AccessibilityNodeInfo root){
  try(Row row=read(root)){
   if(row.state()!=OFF||!row.toggle.refresh()||!BrowserInspector.onScreen(row.toggle))return false;
   return row.toggle.isChecked()||row.toggle.performAction(AccessibilityNodeInfo.ACTION_CLICK);
  }
 }
 private static Row read(AccessibilityNodeInfo root){
  if(root==null)return new Row();
  ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();q.add(AccessibilityNodeInfo.obtain(root));int seen=0;boolean complete=true;
  try(Collector collector=new Collector()){
   try{while(!q.isEmpty()){
    AccessibilityNodeInfo n=q.remove();seen++;
    try{
     if(!BrowserInspector.onScreen(n)||web(n))continue;
     collector.visit(n);
     for(int i=0;i<n.getChildCount();i++){
      if(seen+q.size()>=NATIVE_NODES){complete=false;break;}
      AccessibilityNodeInfo child=n.getChild(i);if(child==null)complete=false;else q.add(child);
     }
    }finally{n.recycle();}
   }}finally{while(!q.isEmpty())q.remove().recycle();}
   return collector.row(complete);
  }
 }
 private static final class Row implements AutoCloseable {
  int count;boolean complete=true,sameRow;AccessibilityNodeInfo toggle;
  int state(){return complete&&sameRow&&count==1&&toggle!=null?(toggle.isChecked()?ON:OFF):NONE;}
  public void close(){if(toggle!=null){toggle.recycle();toggle=null;}}
 }
 // Never climb through a collection. At the first switch-bearing ancestor require a
 // label branch and a switch branch without another row's label, not just one switch.
 private static Row rowSwitch(AccessibilityNodeInfo label){
  AccessibilityNodeInfo cur=AccessibilityNodeInfo.obtain(label);
  try{for(int level=0;cur!=null&&level<ROW_LEVELS;level++){
   if(!BrowserInspector.onScreen(cur)||web(cur)||collection(cur))return new Row();
   Row row=switches(cur);
   if(!row.complete||row.count>0)return row;
   row.close();AccessibilityNodeInfo parent=cur.getParent();cur.recycle();cur=parent;
  }}finally{if(cur!=null)cur.recycle();}
  return new Row();
 }
 private static Row switches(AccessibilityNodeInfo top){
  Row out=new Row();ArrayDeque<AccessibilityNodeInfo> q=new ArrayDeque<>();ArrayDeque<Integer> branches=new ArrayDeque<>();
  q.add(AccessibilityNodeInfo.obtain(top));branches.add(-1);int seen=0,textBranch=-2,describedBranch=-2,textLabels=0,describedLabels=0;
  Set<Integer> textBranches=new HashSet<>();
  try{while(!q.isEmpty()){
   AccessibilityNodeInfo n=q.remove();int branch=branches.remove();seen++;
   try{
    if(!BrowserInspector.onScreen(n))continue;
    if(web(n)||collection(n)||n.isEditable()){out.complete=false;continue;}
    String text=trim(n.getText()),description=trim(n.getContentDescription());
    if(DeviceConstants.APP_LABEL.equals(text)){textLabels++;textBranch=branch;}
    else if(DeviceConstants.APP_LABEL.equals(description)){describedLabels++;describedBranch=branch;}
    if(!status(text)||!status(description))textBranches.add(branch);
    if(toggle(n)){out.count++;if(out.toggle!=null)out.toggle.recycle();out.toggle=AccessibilityNodeInfo.obtain(n);}
    for(int i=0;i<n.getChildCount();i++){
     if(seen+q.size()>=ROW_NODES){out.complete=false;break;}
     AccessibilityNodeInfo child=n.getChild(i);if(child==null)out.complete=false;else{q.add(child);branches.add(branch<0?i:branch);}
    }
   }finally{n.recycle();}
  }}finally{while(!q.isEmpty())q.remove().recycle();}
  out.sameRow=textLabels>0?textLabels==1:describedLabels==1;
  int ownBranch=textLabels>0?textBranch:describedBranch;
  // Text on the switch's side can be another blocker's label. Only the own-label
  // branch may contain arbitrary text (its summary); other branches are status only.
  for(int branch:textBranches)if(branch!=ownBranch)out.sameRow=false;
  return out;
 }
 private static boolean status(String text){return text.isEmpty()||DeviceConstants.APP_LABEL.equals(text)||"on".equalsIgnoreCase(text)||"off".equalsIgnoreCase(text)||"켜짐".equals(text)||"꺼짐".equals(text);}
 private static boolean collection(AccessibilityNodeInfo n){String cls=trim(n.getClassName());return cls.endsWith("RecyclerView")||cls.endsWith("ListView")||cls.endsWith("ScrollView")||cls.endsWith("GridView");}
 private static boolean toggle(AccessibilityNodeInfo n){
  String cls=n.getClassName()==null?"":n.getClassName().toString(),id=n.getViewIdResourceName();
  return n.isCheckable()||cls.endsWith("Switch")||cls.endsWith("SwitchCompat")||cls.endsWith("CheckBox")||(id!=null&&DeviceConstants.SWITCH_IDS.contains(id.substring(id.lastIndexOf('/')+1)));
 }
 private static boolean web(AccessibilityNodeInfo n){return BrowserInspector.webRoot(n)||n.getExtras().getCharSequence(BrowserInspector.ROLE)!=null;}
 private static String trim(CharSequence s){return s==null?"":s.toString().trim();}
}

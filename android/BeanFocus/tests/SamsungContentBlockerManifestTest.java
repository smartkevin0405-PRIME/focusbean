package app.bean.focus;

import java.io.File;
import java.util.function.Consumer;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Samsung API 1.0 registration contract; these checks do not prove browser registration. */
public class SamsungContentBlockerManifestTest {
 static final String ANDROID="http://schemas.android.com/apk/res/android";
 static final String PREFIX="com.samsung.android.sbrowser.";
 static int fixtures;
 static String attr(Element e,String name){return e.getAttributeNS(ANDROID,name);}
 static void must(boolean value,String message){if(!value)throw new IllegalArgumentException(message);}
 static Element child(Element parent,String tag,String name){
  for(Node n=parent.getFirstChild();n!=null;n=n.getNextSibling())if(n instanceof Element){
   Element e=(Element)n;
   if(tag.equals(e.getTagName())&&(name==null||name.equals(attr(e,"name"))))return e;
  }
  return null;
 }
 static Element app(Document d){return child(d.getDocumentElement(),"application",null);}
 static Element provider(Document d){return child(app(d),"provider",".ShortsFilterProvider");}
 static Element metadata(Document d){return child(app(d),"meta-data",PREFIX+"contentBlocker.interfaceVersion");}
 static void validate(Document d){
  Element manifest=d.getDocumentElement(),application=app(d);
  must(application!=null,"missing application");
  must(!"false".equals(attr(application,"enabled")),"application disabled");
  must(child(manifest,"uses-permission",PREFIX+"permission.CONTENTBLOCKER")!=null,"missing uses-permission");
  Element version=metadata(d);
  must(version!=null&&"API_1.0".equals(attr(version,"value")),"API metadata must be in application");
  Element filters=provider(d);
  must(filters!=null,"missing filter provider");
  must((manifest.getAttribute("package")+".contentBlocker.contentProvider").equals(attr(filters,"authorities")),"wrong provider authority");
  must("true".equals(attr(filters,"exported"))&&!"false".equals(attr(filters,"enabled")),"provider not externally available");
  must(attr(filters,"permission").isEmpty()&&attr(filters,"readPermission").isEmpty(),"browser cannot require a private read permission");
  // ACTION_SETTING belongs to the browser. A <queries><intent> is outbound visibility,
  // not a blocker activity registration; AdGuard and ABP have no incoming filter for it.
  NodeList intents=application.getElementsByTagName("intent-filter");
  for(int i=0;i<intents.getLength();i++)must(child((Element)intents.item(i),"action",PREFIX+"contentBlocker.ACTION_SETTING")==null,"ACTION_SETTING must target the browser");
 }
 static void reject(Document original,Consumer<Document> breakContract,String label){
  Document broken=(Document)original.cloneNode(true);breakContract.accept(broken);
  boolean failed=false;try{validate(broken);}catch(IllegalArgumentException expected){failed=true;}
  if(!failed)throw new AssertionError("accepted invalid manifest: "+label);
  fixtures++;
 }
 public static void main(String[] args) throws Exception {
  DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();factory.setNamespaceAware(true);
  Document manifest=factory.newDocumentBuilder().parse(new File("AndroidManifest.xml"));
  validate(manifest);fixtures++;
  reject(manifest,d->provider(d).setAttributeNS(ANDROID,"android:authorities","app.bean.focus.wrong"),"authority");
  reject(manifest,d->provider(d).setAttributeNS(ANDROID,"android:exported","false"),"exported");
  reject(manifest,d->provider(d).setAttributeNS(ANDROID,"android:enabled","false"),"disabled provider");
  reject(manifest,d->provider(d).setAttributeNS(ANDROID,"android:readPermission","app.bean.focus.PRIVATE"),"read permission");
  reject(manifest,d->d.getDocumentElement().removeChild(child(d.getDocumentElement(),"uses-permission",PREFIX+"permission.CONTENTBLOCKER")),"uses-permission");
  reject(manifest,d->metadata(d).setAttributeNS(ANDROID,"android:value","API_2.0"),"API version");
  reject(manifest,d->d.getDocumentElement().appendChild(metadata(d)),"metadata outside application");
  reject(manifest,d->{
   Element filter=d.createElement("intent-filter"),action=d.createElement("action"),category=d.createElement("category");
   action.setAttributeNS(ANDROID,"android:name",PREFIX+"contentBlocker.ACTION_SETTING");
   category.setAttributeNS(ANDROID,"android:name","android.intent.category.DEFAULT");
   filter.appendChild(action);filter.appendChild(category);child(app(d),"activity",".MainActivity").appendChild(filter);
  },"incoming settings activity");
  System.out.println("Samsung content blocker manifest: "+fixtures+" fixtures passed (source contract, not device registration)");
 }
}

"""Source integration guards; runtime behavior is covered by the Java suites."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
src = root / 'src/app/bean/focus'
service = (src / 'FocusService.java').read_text(encoding='utf-8-sig')
shield = (src / 'GameShield.java').read_text(encoding='utf-8-sig')

def body(signature):
    start = service.index('{', service.index(signature))
    depth, end = 1, start + 1
    while depth:
        depth += (service[end] == '{') - (service[end] == '}')
        end += 1
    return service[start:end]

assert service.count('performGlobalAction(') == 2
assert 'performGlobalAction(' in body('boolean userGlobalAction(')
assert 'performGlobalAction(' in body('boolean globalActionFor(')
assert 'performGlobalAction(' not in shield
assert not re.search(r'\baction\s*\(\s*[12]\s*\)', service)
windows = body('void checkBlockedWindows(')
assert windows.count('blockApp(') == 1 and windows.index('blockApp(') > windows.index('shield.show(')
assert 'SHIELD_DISMISS_PIP' in windows and 'ACTION_DISMISS' in windows
assert 'isInPictureInPictureMode()' in body('boolean globalActionFor(')
assert 'emergencySurface' in body('boolean blockedApp(')
assert 'protectedForeground' in windows and 'shield.hide()' in windows
assert 'FocusLock.active(this)' in body('boolean guard(AccessibilityNodeInfo root,String p,int blockerState)') and 'guard_locked_settings' in body('boolean guard(AccessibilityNodeInfo root,String p,int blockerState)')
assert 'surface(p)' in body('boolean guard(AccessibilityNodeInfo root,String p,int blockerState)')
assert 'windowCheck,300' in body('void handleEvent(')
assert 'BrowserInspector.read(' not in body('void handleEvent(')
assert 'queueBrowserScan(' in body('void handleEvent(')
# Click evidence only arms a scan. It must never itself deliver BACK/HOME.
click = body('void queueClickedShorts(')
assert 'browserBudget.navigation(' in click and 'queueBrowserScan(' in click
assert 'globalActionFor(' not in click and 'readBrowser(' not in click
inspect = body('void inspect(')
assert inspect.index('browserBudget.delay(') < inspect.index('readBrowser(')
assert 'BlockPolicy.browserShorts(' in inspect
assert 'browserBudget.retryDelay(' in inspect
assert 'if(result.editing)browserBudget.endNavigation()' in inspect
assert 'globalActionFor(GLOBAL_ACTION_BACK,p,window)' in body('void backFromShorts(')
assert 'browserBudget.endNavigation()' in body('void backFromShorts(')
assert 'globalActionFor(GLOBAL_ACTION_HOME,p,window)' in body('void verifyExit(')
assert 'latest.getWindowId()!=expectedWindow' in body('boolean globalActionFor(')
assert service.count('BrowserInspector.read(') == 1
assert 'confirmAction||browserBudget.navigating(started)' in body('BrowserInspector.Result readBrowser(')
assert '.commit()' not in (src / 'FocusLock.java').read_text(encoding='utf-8-sig') + (src / 'RemovalAccess.java').read_text(encoding='utf-8-sig')
# Handoff 1: a briefly missing root keeps a bounded retry; another app/window ends it.
check = service[service.index('Runnable browserCheck='):service.index('private void retryMissingRoot(')]
assert 'if(root==null){retryMissingRoot(p,window);return;}' in check and 'if(root==null){browserBudget.endNavigation()' not in check
retry = body('void retryMissingRoot(')
assert 'browserBudget.missingRootDelay(' in retry and 'frontMayBe(p,window)' in retry and 'browserBudget.endNavigation()' in retry
# Hidden toolbar: only a host class (YouTube/other/unknown) is remembered per window.
reader = body('BrowserInspector.Result readBrowser(')
assert 'browserBudget.host()' in reader and 'browserBudget.rememberHost(r.hostEvidence())' in reader
# Handoff 6: native YouTube throttles before tree/window queries and keeps its window for BACK/HOME.
event = body('void handleEvent(')
assert event.index('youtubeEventDue(p)') < event.index('activeRoot(p,-1)')
youtube = body('void inspectYouTube(')
assert 'globalActionFor(GLOBAL_ACTION_BACK,p,window)' in youtube and 'globalActionFor(GLOBAL_ACTION_HOME,p,window)' in youtube
assert 'globalActionFor(GLOBAL_ACTION_BACK,p)' not in youtube and 'globalActionFor(GLOBAL_ACTION_HOME,p)' not in youtube
# Samsung Internet content blocker: read-only provider, sync on state change, Shorts-only rules.
assert 'SamsungContentBlocker.sync(this)' in body('void sampleExternal(')
provider = (src / 'ShortsFilterProvider.java').read_text(encoding='utf-8-sig')
assert "mode.indexOf('w')>=0" in provider and 'MODE_READ_ONLY' in provider and 'MODE_READ_WRITE' not in provider
assert 'return null;}' in provider  # query exposes no rows
rules = (src / 'ShortsFilterRules.java').read_text(encoding='utf-8-sig')
assert '"||youtube.com/shorts"' in rules and '"||youtube.com/youtubei/v1/reel/"' in rules
assert 'watch' not in rules.split('static final String[] BLOCK=')[1].split(';')[0]
manifest = (root / 'AndroidManifest.xml').read_text(encoding='utf-8-sig')
assert 'android:authorities="app.bean.focus.contentBlocker.contentProvider" android:exported="true"' in manifest
assert 'com.samsung.android.sbrowser.contentBlocker.interfaceVersion" android:value="API_1.0"' in manifest
assert 'com.samsung.android.sbrowser.permission.CONTENTBLOCKER' in manifest
# Trial (11-10): Samsung Browser 30 gives this service no page nodes; see if it does for an accessibility tool.
assert 'android:isAccessibilityTool="true"' in (root / 'res/xml/accessibility.xml').read_text(encoding='utf-8-sig')
# During a lock, Samsung Internet's ad blocker list cannot turn BeanFocus off.
service = (src / 'FocusService.java').read_text(encoding='utf-8-sig')
assert 'SettingsGuard.surface(p)||BlockerGuard.surface(p)' in service and 'blockerLock.observe(' in service and 'BlockerGuard.restore(root)' in service
# Samsung Browser that cannot be checked is restricted during a strict lock unless its filter is live.
assert 'BlockPolicy.uncheckableBrowser(FocusLock.active(this),strict(),BlockerGuard.surface(p),SamsungContentBlocker.live(this)' in service
assert 'SamsungBrowserCheck.run(' in (src / 'MainActivity.java').read_text(encoding='utf-8-sig')
card = (src / 'ModeCard.java').read_text(encoding='utf-8-sig')
assert 'activity.runSamsungCheck()' in card
# Main screen tabs: every card belongs to a tab page; nothing is added to a shared long body.
main_src = (src / 'MainActivity.java').read_text(encoding='utf-8-sig')
assert 'showTab(' in main_src and 'body.addView' not in main_src and 'page.addView(c,p)' in main_src
# The blocking tab keeps its explanations folded; a long text put there in full would be a wall again.
blocking = ''.join(p.split('page=pages[')[0] for p in main_src[main_src.index('private void build(){'):main_src.index('private void showTab(')].split('page=pages[TAB_BLOCK]')[1:])
assert blocking.count('note(c,') == 6 and all(len(t) < 60 for t in re.findall(r'text\("([^"]*)"', blocking))
blocker = (src / 'SamsungContentBlocker.java').read_text(encoding='utf-8-sig')
assert 'ShortsFilterRules.announce(' in blocker and 'samsung_blocker_notified_wall' in blocker
# Personal development setup must remain explicit, including when accessibility is disconnected.
resources = ET.parse(root / 'res/values/strings.xml').getroot()
strings = {e.get('name'): ''.join(e.itertext()) for e in resources.findall('string')}
setup = strings['samsung_blocker_setup']
hint = strings['samsung_blocker_development_hint']
for text in (setup, hint, strings['service_description']):
    assert 'internet://contentblock' in text and '개인' in text and '일반 사용자 배포용' in text
assert '애드온/광고 차단 기능' in setup and '모드가 풀려' in setup
assert '확인할 수 없음' in hint and '현재 모드나 차단 활성 상태를 증명하지 않음' in hint
assert 'getString(R.string.samsung_blocker_setup)' in card
assert 'c.getString(R.string.samsung_blocker_development_hint)' in blocker
diagnostics = body('String diagnostics(')
assert 'String samsung=SamsungContentBlocker.diagnostics(c);' in diagnostics
assert diagnostics.count('+samsung') == 2  # Both connected and disconnected return paths.
assert 'ACTION_UPDATE);update.setData(Uri.parse("package:"+c.getPackageName()));update.setPackage(pkg)' in blocker
assert 'SamsungContentBlocker.browserChanged(' in (src / 'FocusService.java').read_text(encoding='utf-8-sig')
assert 'versionCode="15"' in manifest and 'versionName="0.15-beta"' in manifest
assert 'QUERY_ALL_PACKAGES' in manifest and 'WRITE_SECURE_SETTINGS' not in manifest
# Scheduled locks: an exact alarm wakes a sleeping phone, and every beat keeps it on the next due moment.
beat = body('void sampleExternal(')
assert 'ScheduleAlarm.start(this)' in beat and 'ScheduleAlarm.sync(this)' in beat
assert '<receiver android:name=".ScheduleAlarm" android:exported="false"/>' in manifest
# The end of a lock is told even while the phone sleeps; an early release goes through the schedules.
assert 'LockNotice.tick(this)' in beat and '<receiver android:name=".LockNotice" android:exported="false"/>' in manifest
assert 'ScheduleStore.release(this)' in main_src and 'FocusLock.release(' not in main_src
# A backup is complete: every table of the database, checked before the old records go, and never during a lock.
database = (src / 'AnalyticsDb.java').read_text(encoding='utf-8-sig')
layout = {t: [c.split()[0] for c in re.sub(r',PRIMARY KEY\(.*', '', cols).split(',')] for t, cols in re.findall(r'CREATE TABLE (\w+)\((.*?)\)"', database)}
carried = {m[0]: re.findall(r'"(\w+)"', m[1]) for m in re.findall(r'new Table\("(\w+)","[LRDS]+",([^)]*)\)', (src / 'BackupFormat.java').read_text(encoding='utf-8-sig'))}
assert {t: [c for c in cols if c != 'id' or t in ('channels', 'channel_alias')] for t, cols in layout.items()} == carried, (layout, carried)
assert "=='R'?Double.toString(c.getDouble(i))" in database  # Android's getString keeps six digits only
backup = (src / 'BackupCard.java').read_text(encoding='utf-8-sig')
assert backup.index('BackupFormat.Info info=read(file,null);\n    return') < backup.index('AnalyticsDb.get(app).restore(')
assert 'if(FocusLock.active(activity))' in backup[backup.index('private void restore('):]
assert 'android.permission.USE_EXACT_ALARM"' in manifest and 'android.permission.SCHEDULE_EXACT_ALARM" android:maxSdkVersion="32"' in manifest
# The lecture screen survives split screen, folding and dark mode, and reopens its page after a restart.
android = '{http://schemas.android.com/apk/res/android}'
study = next(a for a in ET.parse(root / 'AndroidManifest.xml').getroot().iter('activity') if a.get(android + 'name') == '.StudyActivity')
assert {'orientation', 'screenSize', 'smallestScreenSize', 'screenLayout', 'uiMode'} <= set(study.get(android + 'configChanges').split('|'))
study_src = (src / 'StudyActivity.java').read_text(encoding='utf-8-sig')
assert 'UrlRules.resume(' in study_src and 'lost=web.getUrl()' in study_src and 'out.putString("url",lost)' in study_src
# A page process ended by Android must not take the app, and the blocking service in it, down with it.
assert 'public boolean onRenderProcessGone(' in study_src and 'recreate()' in study_src
# A lost accessibility connection shows on the main screen and the widget, not only in the diagnostics.
assert 'ConnectionNotice.app(' in main_src and 'ConnectionNotice.widget(' in (src / 'FocusWidget.java').read_text(encoding='utf-8-sig')
assert 'FocusWidget.refresh(this,true)' in body('void cleanup(')
# Release notes carry the install steps, so they must belong to the version in this source.
notes = (root.parents[1] / 'release/release-notes.md').read_text(encoding='utf-8-sig')
assert notes.splitlines()[0] == '집중콩 ' + re.search(r'versionName="([^"]+)"', manifest).group(1)
# Samsung Browser 30 hides its page: YouTube there is looked at, checked by address, or covered, also outside a lock.
inspect = body('void inspect(')
assert 'samsungYoutube.scan(p,root.getWindowId(),result,SamsungYoutube.all(this))' in inspect
assert inspect.index('samsungYoutube.scan(') < inspect.index('BlockPolicy.uncheckableBrowser(')
hidden = (src / 'SamsungYoutube.java').read_text(encoding='utf-8-sig')
assert 'performGlobalAction(' not in hidden and 'service.globalActionFor(' in hidden
# One mode at a time, never a weaker one during a focus lock, and every reload starts it afresh.
store = (src / 'ModeStore.java').read_text(encoding='utf-8-sig')
assert re.search(r'static boolean choose\(Context c,ShortsMode m\)\{\s*if\(FocusLock\.active\(c\)\)return false;', store)
assert '!FocusLock.active(c)' in store[store.index('static boolean testing(Context c)'):store.index('static void testing(')]
assert 'samsung_mode"' in store and all('"samsung_mode"' not in p.read_text(encoding='utf-8-sig') for p in src.glob('*.java') if p.name != 'ModeStore.java')
assert 'modes.build()' in main_src and 'modes.refresh()' in main_src
# The assistant hands over page content too: only the address leaves this class, and only for the browser asked about.
assist = (src / 'AssistPage.java').read_text(encoding='utf-8-sig')
assert 'browser.equals(page.getActivityComponent().getPackageName())' in assist and 'setUiEnabled(false)' in assist
assert 'content.isAppProvidedWebUri()&&content.getWebUri()' in assist  # else it is only the address the browser was once started with
assert 'SHOW_WITH_SCREENSHOT' not in assist and not re.search(r'putString\(|FileOutputStream|android\.util\.Log', assist)
# The cut-off applies to Samsung Browser alone and carries name look-ups only.
cut = (src / 'SiteCut.java').read_text(encoding='utf-8-sig')
assert cut.index('if(browsers==0)') < cut.index('b.establish()') and 'addAllowedApplication(p)' in cut and 'DeviceConstants.SAMSUNG_BROWSERS' in cut
assert '.addRoute(NAMES,32)' in cut and cut.count('.addRoute(') == 1 and not re.search(r'putString\(|FileOutputStream|android\.util\.Log', cut)
assert 'prepare(' not in store and 'SiteCut.missing(c)' in store
for name in ('.AssistPage', '.AssistPage$Sessions', '.SiteCut'):
    entry = next(s for s in ET.parse(root / 'AndroidManifest.xml').getroot().iter('service') if s.get('{http://schemas.android.com/apk/res/android}name') == name)
    assert entry.get('{http://schemas.android.com/apk/res/android}permission') in ('android.permission.BIND_VOICE_INTERACTION', 'android.permission.BIND_VPN_SERVICE')
assert 'FocusLock.active(c)&&Prefs.get(c).getBoolean("strict_locked_web",true)&&!SamsungContentBlocker.live(c)' in hidden
assert 'BrowserAddress.known(result.url)||samsungYoutube.elsewhere(' in inspect  # reading another site with its toolbar scrolled away
for name in ('void cleanup(', 'void onInterrupt('):
    assert 'stopYoutube()' in body(name)
assert 'y.reload()' in body('void reload(') and 'SiteCut.sync(' in body('void reload(') and 'checkYoutubeCover()' in body('void sampleExternal(')
# Pictures are judged in memory only. Neither they nor the address may be stored, logged or shown.
shot = (src / 'PageShot.java').read_text(encoding='utf-8-sig')
assert 'recycle()' in shot and 'try(HardwareBuffer' in shot
for text in (shot, hidden, (src / 'PageLook.java').read_text(encoding='utf-8-sig'), (src / 'AddressCheck.java').read_text(encoding='utf-8-sig')):
    assert not re.search(r'compress\(|FileOutputStream|MediaStore|android\.util\.Log|putString\(', text)
report = re.sub(r'/\*.*?\*/', '', hidden[hidden.index('String status()'):], flags=re.S)
assert 'address' not in report and 'url' not in report
access = (root / 'res/xml/accessibility.xml').read_text(encoding='utf-8-sig')
assert 'android:canTakeScreenshot="true"' in access and 'canPerformGestures' not in access
assert '화면을 캡처해' in strings['service_description'] and '저장하거나 보내지 않습니다' in strings['service_description']
# The list for other blocker apps carries exactly the rules this app serves.
listed = [l for l in (root.parents[1] / 'filters/youtube-shorts.txt').read_text(encoding='utf-8').splitlines() if l and l[0] not in '![']
served = re.findall(r'"([^"]+)"', rules.split('static final String[] BLOCK=')[1].split(';')[0]) + re.findall(r'"([^"]+)"', rules.split('static final String[] HIDE=')[1].split(';')[0])
assert listed == served
for path in src.glob('*.java'):
    assert 'androidx.' not in path.read_text(encoding='utf-8-sig')
print('0.15 source invariants: passed (navigation routing, missing-root retry, host memory, native YouTube window guards, Samsung content blocker, PiP, settings, persistence, manifest)')

[CmdletBinding()]
param([string]$JdkHome = $env:JAVA_HOME)

$ErrorActionPreference = 'Stop'
if (-not $JdkHome) { throw 'Set -JdkHome or JAVA_HOME to a JDK (17 or newer).' }
$java = Join-Path $JdkHome 'bin/java.exe'
$javac = Join-Path $JdkHome 'bin/javac.exe'
foreach ($tool in @($java, $javac)) {
    if (-not (Test-Path -LiteralPath $tool -PathType Leaf)) { throw "JDK tool not found: $tool" }
}
$node = (Get-Command node -ErrorAction Stop).Source
$projectRoot = Split-Path -Parent $PSScriptRoot
$work = Join-Path $projectRoot ('build/windows-tests/run-' + [Guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $work -Force | Out-Null
$script:javaTests = 0

function Source-Files([string]$Prefix, [string[]]$Names) {
    return @($Names | ForEach-Object { "$Prefix/$_.java" })
}
function Invoke-Checked([string]$Program, [string[]]$Arguments) {
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$([IO.Path]::GetFileName($Program)) failed with exit code $LASTEXITCODE." }
}
function Run-Suite([string]$Name, [string[]]$Sources, [string[]]$Tests) {
    $out = Join-Path $work $Name
    New-Item -ItemType Directory -Path $out -Force | Out-Null
    Invoke-Checked $javac (@('--release', '8', '-Xlint:-options', '-encoding', 'UTF-8', '-d', $out) + $Sources + (Source-Files 'tests' $Tests))
    foreach ($test in $Tests) {
        Invoke-Checked $java @('-cp', $out, "app.bean.focus.$test")
        $script:javaTests++
    }
}

Push-Location $projectRoot
try {
    Run-Suite 'pure' (Source-Files 'src/app/bean/focus' @('UrlRules', 'BrowserAddress', 'BrowserScanPolicy', 'BlockPolicy', 'DeviceConstants',
        'UpdateRules', 'WindowPolicy', 'PipDismissTracker', 'RecentClose', 'InstallTimePolicy', 'TimerRules', 'GrowthRules', 'XpMath', 'ShortsFilterRules', 'ApkStrings', 'ScheduleRules', 'GoalRules', 'ConnectionNotice', 'BackupFormat', 'PageLook', 'YoutubeGuard', 'AddressCheck', 'ShortsMode', 'ModeResults', 'DnsRules')) @(
        'UrlRulesTest', 'BrowserAddressTest', 'BrowserScanPolicyTest', 'BlockPolicyTest', 'WindowPolicyTest', 'UpdateRulesTest', 'RecentCloseTest', 'TimerRulesTest', 'GrowthRulesTest', 'XpMathTest', 'ShortsFilterRulesTest', 'ApkStringsTest', 'SamsungContentBlockerManifestTest', 'ScheduleRulesTest', 'GoalRulesTest', 'ConnectionNoticeTest', 'PageLookTest', 'YoutubeGuardTest', 'AddressCheckTest', 'ShortsModeTest', 'DnsRulesTest', 'BackupFormatTest')
    Run-Suite 'state' ((Source-Files 'tests/fakes/android' @('content/Context', 'content/SharedPreferences', 'os/SystemClock', 'os/Build', 'provider/Settings')) +
        @('tests/fakes/app/bean/focus/Prefs.java', 'tests/backup_fakes/app/bean/focus/ModeStore.java') + (Source-Files 'src/app/bean/focus' @('FocusLock', 'TimerRules', 'NetworkTime', 'RemovalAccess',
        'BlockPolicy', 'BrowserAddress', 'UrlRules', 'DeviceConstants', 'NewPackageLedger', 'ShortcutCheck', 'InstallTimePolicy', 'FocusHistory', 'GoalRules', 'ScheduleRules', 'ScheduleStore', 'LockEnd', 'BackupFormat', 'BackupSettings'))) @(
        'FocusLockStateTest', 'RemovalAccessTest', 'LedgerShortcutTest', 'NetworkTimeTest', 'FocusPlanStateTest', 'LockEndTest', 'BackupSettingsTest')
    Run-Suite 'alarm' ((Source-Files 'tests/alarm_fakes/android' @('app/AlarmManager', 'app/PendingIntent', 'content/BroadcastReceiver', 'content/Context', 'content/Intent', 'widget/Toast')) +
        @('tests/alarm_fakes/app/bean/focus/FocusService.java', 'tests/alarm_fakes/app/bean/focus/LockNotice.java', 'tests/fakes/app/bean/focus/Prefs.java') +
        (Source-Files 'tests/fakes/android' @('content/SharedPreferences', 'os/SystemClock', 'os/Build', 'provider/Settings')) +
        (Source-Files 'src/app/bean/focus' @('ScheduleAlarm', 'WakeAlarm', 'ScheduleStore', 'ScheduleRules', 'FocusLock', 'TimerRules', 'NetworkTime', 'FocusHistory', 'GoalRules', 'ShortcutCheck', 'DeviceConstants'))) @('ScheduleAlarmTest')
    Run-Suite 'growth' ((Source-Files 'tests/fakes/android' @('content/Context', 'content/SharedPreferences', 'os/SystemClock')) +
        (Source-Files 'tests/fakes/app/bean/focus' @('Prefs', 'AnalyticsDb')) + (Source-Files 'src/app/bean/focus' @('GrowthTracker', 'GrowthRules'))) @('GrowthTrackerTest')
    Run-Suite 'telemetry' ((Source-Files 'tests/fakes/android' @('content/Context', 'os/SystemClock')) +
        @('tests/fakes/app/bean/focus/AnalyticsDb.java', 'src/app/bean/focus/TelemetrySession.java')) @('TelemetrySessionTest')
    Run-Suite 'content-blocker' ((Source-Files 'tests/content_blocker_fakes/android' @('content/Context', 'content/ContentProvider', 'content/ContentValues', 'content/SharedPreferences',
        'content/Intent', 'content/pm/PackageManager', 'database/Cursor', 'net/Uri', 'os/ParcelFileDescriptor')) +
        @('tests/fakes/android/os/SystemClock.java') +
        (Source-Files 'tests/content_blocker_fakes/app/bean/focus' @('Prefs', 'FocusLock', 'R')) +
        (Source-Files 'src/app/bean/focus' @('SamsungContentBlocker', 'ShortsFilterProvider', 'ShortsFilterRules'))) @('SamsungContentBlockerCacheTest')
    Run-Suite 'browser' ((Source-Files 'tests/browser_fakes/android' @('os/Bundle', 'graphics/Rect', 'view/accessibility/AccessibilityNodeInfo')) +
        (Source-Files 'src/app/bean/focus' @('BrowserInspector', 'BrowserPlayerInspector', 'BrowserScanPolicy', 'WebShortsRules', 'BrowserAddress', 'UrlRules',
        'BlockPolicy', 'YouTubeInspector', 'SettingsGuard', 'SettingsNodeCollector', 'DeviceConstants', 'ViewIdSnapshot', 'RecentsInspector', 'BlockerGuard', 'PageArea'))) @(
        'BrowserInspectorTest', 'YouTubeSettingsTest', 'SettingsGuardDecideTest', 'BrowserPlayerTest', 'BrowserNavigationTest', 'BrowserHiddenAddressTest', 'BrowserEmptyPageTest', 'HiddenPageAreaTest', 'BlockerGuardTest', 'BlockerGuardLockTest')
    $nodeTests = @('guard_test.cjs', 'channel_test.cjs', 'stats_test.cjs', 'stats_dashboard_test.cjs')
    foreach ($test in $nodeTests) { Invoke-Checked $node @("tests/$test") }
    Write-Output "PASS: $script:javaTests Java test programs and $($nodeTests.Count) Node test programs. Android node fakes do not replace device tests."
} finally { Pop-Location }

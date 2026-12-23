# 삼성 인터넷 차단기 목록 누락 조사

2026-11-16 · 개인 개발·시험용 작업. 실기기 등록 복구는 아직 검증하지 않았다.

## 결론과 수정

현재 Manifest는 삼성 Content Blocker API 1.0의 필수 선언을 충족한다. `ACTION_SETTING`은 앱에서 **삼성 인터넷 설정을 여는** 액션이며, 집중콩의 exported 설정 액티비티를 등록하는 액션이 아니다. 수신 intent-filter를 추가하지 않았다.

[삼성 공식 가이드](https://developer.samsung.com/browser/android/adblockers-guide.html)는 일반 목록의 사전 검증·등록(패키지명과 서명)과 미검증 앱의 개발자 시험을 구분한다. 미등록 개인 시험 빌드는 삼성 인터넷 주소창에 `internet://contentblock`을 입력해 개발자 모드를 켠 뒤 애드온/광고 차단 기능에서 선택한다. 이는 **개발자 개인 시험 전용이며 일반 사용자 배포 안내가 아니다**. 일반 배포에는 삼성의 검증·등록 절차가 별도로 필요하다.

과거에 동작하다 목록에서 사라진 증상은 개발자 모드 해제로 설명될 수 있지만, 업데이트·초기화가 실제 원인이었는지는 확인하지 못했다. 앱은 삼성의 등록 여부·현재 개발자 모드·브라우저의 차단기 활성 상태를 읽지 않는다. `ACTION_UPDATE` 전송과 과거 provider 조회 시각도 이 상태를 증명하지 않는다.

- 메인 카드와 접근성 설명에 개인 시험 절차, 모드 해제 시 재설정, 일반 사용자 배포용이 아니라는 점을 추가했다.
- 설정 열기 버튼을 다시 누르면 목록 등록이 복구된다는 기존 안내를 고쳤다.
- 진단 복사에 개발자 모드 확인 힌트를 추가했다. 접근성 미연결 상태에서도 삼성 진단을 복사할 수 있다.
- `ShortsFilterRules`, provider, Manifest의 기능 선언은 변경하지 않았다.

## 소스 1:1 대조

확인한 고정 소스:

- AdGuard Content Blocker `aaa3dac58551d05fab4d515f94cd7af48e18dab9`: [Manifest](https://github.com/AdguardTeam/ContentBlocker/blob/aaa3dac58551d05fab4d515f94cd7af48e18dab9/adguard_cb/src/main/AndroidManifest.xml), [앱 BrowserUtils](https://github.com/AdguardTeam/ContentBlocker/blob/aaa3dac58551d05fab4d515f94cd7af48e18dab9/adguard_cb/src/main/java/com/adguard/android/contentblocker/commons/BrowserUtils.java), [SDK BrowserUtils](https://github.com/AdguardTeam/ContentBlocker/blob/aaa3dac58551d05fab4d515f94cd7af48e18dab9/lite-sdk/src/main/java/com/adguard/lite/sdk/commons/BrowserUtils.java).
- Adblock Plus for Samsung Browser `7f900229e0754043927e0b993f5a6981ec1d31e2`: [Manifest](https://github.com/adblockplus/adblockplussbrowser/blob/7f900229e0754043927e0b993f5a6981ec1d31e2/adblockplussbrowser/src/main/AndroidManifest.xml), [Engine](https://github.com/adblockplus/adblockplussbrowser/blob/7f900229e0754043927e0b993f5a6981ec1d31e2/adblockplussbrowser/src/main/java/org/adblockplus/sbrowser/contentblocker/engine/Engine.java).

| 항목 | AdGuard | Adblock Plus | 집중콩 / 판단 |
|---|---|---|---|
| provider authority | `com.adguard.android.contentblocker.contentBlocker.contentProvider` | `${applicationId}.contentBlocker.contentProvider` | `app.bean.focus.contentBlocker.contentProvider`; 모두 `<앱 패키지>.contentBlocker.contentProvider` 형식 |
| provider exported | `true` | `true` | `true`; 일치 |
| provider enabled | `true` | 미선언 | 미선언; 기본 활성 상태 |
| 앱 uses-permission | `com.samsung.android.sbrowser.permission.CONTENTBLOCKER` | 동일 | 동일; 삼성 문서 조건 충족 |
| provider permission/readPermission | 미선언 | 미선언 | 미선언; 일치 |
| application meta-data | `com.samsung.android.sbrowser.contentBlocker.interfaceVersion` / `API_1.0` | 동일 | 동일; 삼성 문서 조건 충족 |
| provider grantUriPermissions | `true` | 미선언 | 미선언; 삼성 필수 조건에 없고 ABP도 요구하지 않아 추가하지 않음 |
| 메인 액티비티 intent-filter | `MAIN` + `LAUNCHER`, exported `true` | `MAIN` + `LAUNCHER`, exported 미선언(구형 Manifest) | `MAIN` + `LAUNCHER`, exported `true` |
| 앱의 `ACTION_SETTING` + `DEFAULT` 수신 필터 | 없음 | 없음 | 없음; 수신 액티비티 추가 가설 폐기 |
| `ACTION_SETTING` 사용 방향 | 브라우저 설정 액티비티 조회·실행 | 브라우저 설정 조회·실행 | 브라우저 패키지 지정 후 조회·실행; `<queries>`는 외부 조회용 |
| `ACTION_UPDATE` 전송 | action + `package:<자기 패키지>` data + 수신 브라우저 package 지정 | action + 같은 data, package 미지정 | AdGuard처럼 브라우저 package를 지정한 방송; 일치 |

삼성의 브라우저 내부 목록 검색 구현은 공개 자료로 확인하지 못했다. 따라서 위 구조 일치와 목록에 실제로 나타나는지는 별도로 판정해야 한다.

## isAccessibilityTool 제안

`res/xml/accessibility.xml`의 `android:isAccessibilityTool="true"`는 이번에 변경하지 않았다. 제거를 권고한다. [Android API 설명](https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo#attr_android:isAccessibilityTool)은 장애인 보조 용도의 선언으로 정의하며, [Google Play 정책](https://support.google.com/googleplay/android-developer/answer/10964491?hl=en)은 장애인 지원이 주목적인 앱에 사용을 제한한다. 현재 집중콩의 개인 디지털 디톡스 목적과 맞지 않으며 삼성 웹 트리 제공 개선 효과도 입증되지 않았다. 이 속성은 Content Blocker 등록 선언과 별개다.

## 로컬 검증

- `tests/run-tests.ps1 -JdkHome 'C:\Program Files\Android\Android Studio\jbr'`: **Java 26개 + Node 4개 통과**.
- 새 `SamsungContentBlockerManifestTest`: 실제 XML 정상 사례와 authority·exported·활성화·읽기 권한·uses-permission·API 값·메타데이터 위치·잘못된 수신 액티비티의 **총 9개 사례 통과**. 단순 문자열 위치가 아닌 XML 부모/자식 구조를 검사한다.
- `python tests/audit_015.py`: **통과**. 개인 시험 안내·불확실성 문구·연결/미연결 진단 경로·기존 업데이트 방송 형식을 검사한다.
- 기존 Shorts 규칙 테스트 **41개 검사 통과**: 일반 `/watch`, 홈, 검색, 채널, player/next/browse 요청의 허용 범위를 유지한다.
- 서명 없는 `build.ps1` 빌드 및 ZIP 정렬 검사 **통과**(API 37.0 android.jar / Build Tools 36.0.0). Windows PowerShell의 첫 실행은 `IO.Compression.ZipArchiveMode` 형식 로드 오류로 종료했고, 같은 프로세스에서 `Add-Type -AssemblyName System.IO.Compression`을 먼저 실행한 뒤 성공했다. 빌드 스크립트는 수정하지 않았다.
- `aapt2 dump xmltree`로 실제 미서명 APK 안의 authority·exported·권한·API 메타데이터와 `ACTION_SETTING`이 `<queries>`에만 있는 것을 확인했다.
- 산출물: `build/windows/aligned.apk`(미서명, 설치 불가), SHA-256 `c2f5ebd42eb680faff3a0c32d0064a8fe64545066717ea939ebcd94e171c106c`.
- 서명키 탐색·사용, 설치, `release/` 변경, push, 태그, 게시, 기기 데이터 업로드는 수행하지 않았다.

## 분리된 실기기 확인 목록

아래는 모두 미실행이다. 기존 앱 삭제나 기기 데이터 초기화 없이, 집중 잠금이 끝난 상태에서 개인 개발·시험으로 진행한다.

1. 삼성 인터넷·Android·One UI·집중콩 버전과 기존 목록 상태를 기록한다. `internet://contentblock`을 입력한 후 애드온/광고 차단 기능에 집중콩이 나타나는지 비교한다. 모드가 꺼져 있었다는 사실은 이 비교 전에는 확정하지 않는다.
2. 집중콩을 켠 후 provider 조회 시각이 새로 바뀌는지 확인한다. 과거 시각만으로 현재 활성화를 판정하지 않는다.
3. 홈 쇼츠 썸네일(SPA), 쇼츠 탭, `/shorts/` 직접 주소, 공유 링크, 일반 영상에서 쇼츠로 이동을 확인한다. 일반 `/watch`·홈·검색·채널이 정상인지 별도로 확인한다.
4. 집중 잠금 밖에서 전체 차단/쇼츠 스위치를 껐다 켜도 브라우저 목록에 남는지, 쇼츠 규칙이 설정대로 적용되는지 확인한다.
5. 브라우저 재시작·기기 재부팅 뒤 목록과 실제 차단을 확인한다. 향후 실제 브라우저 업데이트 후 목록이 사라지면 개발자 모드 재설정으로 복구되는지 비교한다. 원인 확인을 위해 데이터 삭제·초기화를 유도하지 않는다.
6. 접근성을 연결하지 않은 상태에서도 진단 복사에 모드 상태 확인 불가 힌트가 포함되는지 확인한다. 콘텐츠 차단기와 접근성 웹 트리 문제를 구분한다.

개발자 모드 설정 후에도 목록에 나타나지 않으면 해당 브라우저 버전의 동작을 추가 조사해야 한다. 이 변경은 안내와 진단을 바로잡은 것이며 실기기 쇼츠 차단 복구를 완료했다는 의미가 아니다.

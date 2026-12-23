# 삼성 콘텐츠 차단기 파일 캐시·락 분리

2026-11-16 후속 작업. 실기기·서명·설치·배포 검증은 수행하지 않았다.

## 변경

- `SamsungContentBlocker.filterFile()`은 ON/OFF 규칙의 UTF-8 바이트와 파일을 각각 캐시한다. 상태별 최초 요청 때만 임시 파일을 쓰고 원자적으로 교체한 뒤 게시한다. 준비된 같은 상태를 다시 읽을 때는 파일을 쓰지 않는다. 캐시 파일이 없어지면 다시 준비한다.
- 상태별 파일 이름이 달라 설정 전환 때 이미 열어 둔 FD의 내용을 바꾸지 않는다. 새 프로세스의 최초 준비 때는 기존 파일을 교체하므로 앱 업데이트 뒤 오래된 규칙을 그대로 재사용하지 않는다.
- 파일 준비는 전용 `FILTER_LOCK`만 사용한다. UI/접근성 경로의 `sync`, `browserChanged`, `openSettings`가 쓰는 클래스 모니터와 공유하지 않는다. 최초 준비 I/O 중에도 갱신 방송이 진행되고, 느린 방송 중에도 provider 읽기가 진행된다.
- provider의 읽기 전용 FD, authority, 임의 외부 호출자의 읽기 허용, 삼성 조회 시각 기록 방식은 유지한다. `ShortsFilterRules`의 내용은 변경하지 않았다.
- 지정된 수정 금지 파일(`BlockerGuard`, `FocusService`, `BrowserInspector`, `BrowserScanPolicy`, `WebShortsRules`)은 변경하지 않았다.

## 검증

- `tests/run-tests.ps1 -JdkHome 'C:\Program Files\Android\Android Studio\jbr'`: **Java 27개·Node 4개 통과**.
- 새 실제 provider/cache 테스트 **311개 검사 통과**: ON/OFF 반복 읽기 시 파일 수정 시각 유지, 상태 전환과 열린 FD 내용 유지, 외부/패키지 미확인 호출자의 읽기, 32개 동시 최초 읽기, 기존 파일 교체·삭제 후 복구·준비 실패 후 복구, 쓰기 모드 거부, MIME·읽기 전용 동작, 두 방향의 락 독립성.
- `python tests/audit_015.py`, `git diff --check`: **통과**.
- 회귀 검출력 확인: 작업 소스를 변경하지 않고 `build/` 아래 임시 복제본에서 캐시 반환을 제거한 변형은 `cached file was rewritten` 단언 실패, 클래스 모니터를 다시 공유한 변형은 락 독립성 검사 시간 초과로 각각 실패했다.
- 서명 없는 Windows Android 빌드·ZIP 정렬 검사 **통과**: JBR JDK / API 37.0 / Build Tools 36.0.0. PowerShell에서 `Add-Type -AssemblyName System.IO.Compression`을 먼저 실행했다.
- 미서명 산출물 `build/windows/aligned.apk` SHA-256: `76e9e6f2697d649d235ea6480815dfc11cf7e029f5e230eb0245beb6cccd9495`.

호스트 파일과 Android API 대역을 사용한 테스트이며 Android Binder의 FD 전달이나 삼성 실기기의 실제 동작·성능 수치를 증명하지 않는다. 최초 상태 준비에는 파일 I/O가 남고 저장 공간 부족·파일시스템 오류 시 기존처럼 파일 열기 실패를 반환한다. 실기기에서는 차단기 재조회·ON/OFF 전환·열린 FD/설정 갱신과 UI 반응을 확인해야 한다.

# 부모님 안부 앱

앱 두 개로 이루어져 있습니다.

| 앱 | 설치할 폰 | 하는 일 |
|---|---|---|
| **안부 (부모님)** `parent-app` | 부모님 폰 | 화면 켜짐·잠금 해제 시각, 15분마다 "폰 살아 있음" 신호와 대략의 위치, 배터리를 서버에 올림. "지금 위치" 요청이 오면 정확한 위치를 새로 잡아 올림 |
| **안부 (SunB)** `sunb-app` | SunB님 폰 | 연결 코드로 부모님 폰과 연결. 최신 상태 보기, "지금 위치 요청", 15분마다 확인해서 화면이 6시간 넘게 안 켜지면 알림 |

서버는 Supabase 무료 요금제를 씁니다. 두 폰이 다른 네트워크에 있어도 됩니다. 서버에는 기기당 최신 상태 한 줄만 남고 기록은 쌓이지 않습니다.

## 폴더

- `core/` 앱 공통 로직(순수 Kotlin). 서버 연결은 `StatusBackend` 인터페이스로 떼어 두었고, 지금 구현은 `SupabaseStatusBackend` 입니다.
- `android-common/` 두 앱이 같이 쓰는 안드로이드 코드(자동 업데이트 등)
- `parent-app/`, `sunb-app/` 각 앱
- `supabase/schema.sql` 테이블·권한 설정
- `.github/workflows/android.yml` GitHub 자동 빌드와 릴리스

## 처음 설정 (한 번만)

### 1. Supabase
1. supabase.com 에서 새 프로젝트를 만듭니다(무료).
2. SQL Editor 에 `supabase/schema.sql` 을 붙여 넣고 Run.
3. Authentication > Sign In / Providers 에서 **Allow anonymous sign-ins** 를 켭니다.
4. Project Settings > API 에서 Project URL 과 anon(public) key 를 확인합니다.

무료 요금제는 일주일쯤 아무 요청이 없으면 프로젝트가 일시 정지됩니다. 이 앱은 15분마다 신호를 보내므로 보통은 멈추지 않습니다.

### 2. 서명 키 (업데이트가 되려면 늘 같은 키로 서명해야 합니다)
```
keytool -genkeypair -v -keystore anbu.jks -alias anbu -keyalg RSA -keysize 2048 -validity 36500
base64 -w0 anbu.jks > anbu.jks.b64
```
`anbu.jks` 는 저장소에 올리지 말고 안전한 곳에 따로 보관하세요. 잃어버리면 기존 설치본을 업데이트할 수 없습니다.

### 3. GitHub
1. 공개 저장소를 만들고 이 폴더를 올립니다(공개여야 부모님 폰이 로그인 없이 업데이트를 받습니다).
2. Settings > Secrets and variables > Actions 에 아래 값을 넣습니다.

| 이름 | 값 |
|---|---|
| `SUPABASE_URL` | Supabase Project URL |
| `SUPABASE_ANON_KEY` | Supabase anon key |
| `ANBU_KEYSTORE_BASE64` | `anbu.jks.b64` 내용 |
| `ANBU_KEYSTORE_PASSWORD` | 키스토어 비밀번호 |
| `ANBU_KEY_ALIAS` | `anbu` |
| `ANBU_KEY_PASSWORD` | 키 비밀번호 |

## 릴리스와 다운로드 주소
```
git tag v0.1.0
git push origin v0.1.0
```
태그를 올리면 Actions 가 서명된 APK 두 개를 만들어 릴리스에 붙입니다. 내려받는 주소는 늘 같습니다.

- 부모님 앱: `https://github.com/<계정>/<저장소>/releases/latest/download/anbu-parent.apk`
- SunB님 앱: `https://github.com/<계정>/<저장소>/releases/latest/download/anbu-sunb.apk`

새 태그(예: `v0.1.1`)를 올리면 두 앱이 하루 한 번 확인해서 "새 버전" 알림을 띄우고, 누르면 내려받아 설치 화면을 엽니다.

`main` 에 올릴 때마다 디버그 APK 도 빌드되어 Actions 실행 결과의 `debug-apks` 에 붙습니다(확인용).

## 폰에 설치하기

**부모님 폰**: APK 설치 → 앱을 열고 1~4단계를 차례로 "설정" → 위치는 꼭 **항상 허용** → 화면에 뜬 8자리 연결 코드를 확인. 삼성 폰은 설정 > 배터리 > 백그라운드 사용 제한에서 이 앱을 **절전 예외**로 두는 게 좋습니다.

**SunB님 폰**: APK 설치 → 알림 허용 → 부모님 폰의 연결 코드 입력.

## 알아 둘 점
- 6시간 기준은 `core/.../Inactivity.kt` 의 `DEFAULT_THRESHOLD` 입니다. 주무시는 동안 6시간이 넘으면 아침에 알림이 올 수 있습니다.
- 안드로이드 절전(도즈) 때문에 15분 주기 작업과 "지금 위치" 응답이 늦어질 수 있습니다.
- 부모님 앱의 데이터를 지우거나 다시 설치하면 연결 코드가 바뀌어 다시 연결해야 합니다.

## 내 컴퓨터에서 빌드
Android Studio 로 이 폴더를 열고, 루트에 `local.properties` 를 만들어 `SUPABASE_URL=...`, `SUPABASE_ANON_KEY=...` 를 넣은 뒤 빌드합니다.

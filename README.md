# 두피케어기록

![두피케어기록](docs/assets/feature-graphic.png)

지난 사진에 겹쳐 같은 각도로 찍고, 약과 관리를 챙기는 안드로이드 앱입니다. 사진과 기록은 휴대폰 안에만 저장되고, 앱에는 인터넷 권한이 없습니다.

기록을 돕는 도구이며 의료기기가 아닙니다. 탈모를 진단하거나 치료 효과를 판정하는 기능은 넣지 않습니다.

## 기능

- **같은 각도로 찍기**: 지난 사진을 카메라에 비쳐 보이고, 기울기와 밝기를 지난번과 견줍니다. 화면을 볼 수 없는 정수리는 지난번 각도에 맞춰 멈추면 저절로 찍고 진동으로 알립니다
- **변화**: 두 날짜를 골라 밀어 보기·나란히 보기, 두 손가락 확대, 어긋난 사진 손으로 맞추기, 비교 그림 저장
- **챙길 것**: 매일·요일마다·며칠마다·할 때마다, 하루 세 번까지. 시간 알림에서 바로 '했어요', 남은 약 세기, 알림에서 이름 숨기기
- **상태**: 빠진 정도, 두피와 머리카락, 스트레스, 잠, 술, 운동, 메모
- **파일**: 사진까지 담은 백업과 되살리기, 진료용 PDF, 갤러리에서 가져오기
- 휴대폰의 지문·PIN으로 앱 잠금(켜면 화면 갈무리도 막음), 어두운 화면

## 구조

MVVM 한 모듈입니다. 화면은 상태를 받아 그리고, 바꾸는 일은 `LogActions`로만 부탁합니다.

| 패키지 | 맡은 일 |
| --- | --- |
| `domain` | 화면과 저장소를 모르는 규칙. 챙길 날과 비율·남은 양(`LogBook`), 기울기와 자동 촬영(`Tilt`, `AutoShutter`), 밝기(`Light`), 백업 형식, 1.0 기록 바꾸기(`OldLog`) |
| `data` | Room 표와 마이그레이션, `LogRepository`, 설정, 사진 파일과 백업 zip 읽고 쓰기 |
| `camera` | CameraX로 찍기, 기울기 센서, 밝기 읽기 |
| `notification` | 기록에서 울릴 알람을 계산해 맞추고, 울릴 때 기록을 다시 읽어 글을 만듦 |
| `report` | 진료용 PDF, 비교 그림. `PhotoDraw`는 화면과 파일이 함께 쓰는 그리기 |
| `viewmodel` | 저장·되돌리기·가져오기·백업 흐름 |
| `ui` | `theme`(색·글꼴), `components`, `screens` |

지킬 것

- 데이터베이스를 바꾸면 버전을 올리고 마이그레이션과 `MigrationTest`를 함께 고칩니다. `app/schemas/`에 표 구조가 남습니다. 기록을 비우고 새로 만드는 방식(`fallbackToDestructiveMigration`)은 쓰지 않습니다.
- 사진 파일은 기록에서 먼저 지우고, 되돌리기가 사라진 뒤에 지웁니다. 가져온 사진은 부가 정보(위치 등)를 지우고 저장합니다.
- 사진 맞추기(`Fit`)는 값만 저장하고 원래 사진은 바꾸지 않습니다.
- 화면 견본과 스토어 그림의 앞뒤 사진은 같은 가상 인물 사진을 구도만 바꿔 쓰고, 효과가 있는 것처럼 꾸미지 않습니다.

## 빌드와 확인

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

JDK 21이 필요합니다. 시험은 모든 화면을 `app/build/screens/`에 그림으로 남기며, CI에서는 `screens` 산출물로 받습니다.

- Application ID: `com.jeiel85.daddylog`
- 버전: 2.0.0 (`versionCode` 2), minSdk 24, targetSdk 36
- 릴리스 서명 파일은 `.keystore/`에만 두고 Git에 넣지 않습니다. 서명 값은 `KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD` 환경 변수로 넘깁니다.
- `./gradlew :app:exportReleaseToDesktop`은 Play용 AAB와 릴리스 노트를 바탕화면 Build 폴더로 내보냅니다.

## 글꼴과 그림

- Pretendard: SIL Open Font License 1.1. 필요한 글자만 추려 이름을 바꿔 넣었고, 전문은 `app/src/main/assets/licenses/`에 있습니다.
- 아이콘 원본: `art/icon-1024.png`
- 시험에 쓰는 사진(`app/src/test/resources/`)은 만들어 낸 가상 인물입니다.

## 라이선스

모든 권리를 보유합니다. 저장소는 공개돼 있지만 오픈소스가 아닙니다. 자세한 조건은 [LICENSE](LICENSE)에 있습니다.

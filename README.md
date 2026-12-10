# kkudaero-server

꾸대로 웹과 iOS가 함께 쓰는 API 서버입니다. 제품 개요는 [docs/PRODUCT.md](docs/PRODUCT.md), 작업 규칙은 [AGENTS.md](AGENTS.md)에 있습니다.

## 준비물

- JDK 21
- PostgreSQL

## 로컬 실행

1. `src/main/resources/application-local.example.yml`을 같은 폴더에 `application-local.yml`로 복사하고 DB 접속 정보를 채웁니다. 이 파일은 git에서 제외됩니다.
2. `kkudaero.jwt.secret`에 Base64로 인코딩한 32바이트 이상의 값을 넣습니다. `openssl rand -base64 32`로 만들 수 있습니다.
3. `kkudaero.encryption.key`에 Base64로 인코딩한 32바이트 값을 넣습니다. 같은 명령으로 만들되 JWT 시크릿과 다른 값을 씁니다.
4. 서버를 실행합니다.

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

- API 문서: http://localhost:8080/swagger-ui.html
- OpenAPI 명세: http://localhost:8080/v3/api-docs

`application-local.yml` 없이 실행하려면 `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `PERSONAL_DATA_ENCRYPTION_KEY` 환경변수를 줍니다.

## 인증

`POST /api/v1/sellers`로 가입하고 `POST /api/v1/sellers/login`으로 받은 `accessToken`을 `Authorization: Bearer <토큰>` 헤더에 넣습니다. 결정 배경은 [docs/decisions/0001-seller-authentication.md](docs/decisions/0001-seller-authentication.md)에 있습니다.

액세스 토큰이 만료되면 로그인 때 함께 받은 `refreshToken`을 `POST /api/v1/sellers/token`에 보내 새 토큰 한 쌍을 받습니다. 리프레시 토큰은 한 번 쓰면 바뀌므로 응답의 새 값을 저장합니다. 이미 쓴 값을 다시 보내면 모든 기기에서 다시 로그인해야 합니다. 다만 쓴 지 `JWT_REFRESH_TOKEN_REUSE_GRACE`(기본 10초)가 지나지 않은 값은 동시에 온 요청으로 보고 새 토큰을 줍니다. `POST /api/v1/sellers/logout`은 리프레시 토큰을 무효로 만듭니다. 두 API는 `Authorization` 헤더 없이 부릅니다. 유효기간은 `JWT_REFRESH_TOKEN_TTL`(기본 14일)로 바꿉니다. 배경은 [docs/decisions/0011-refresh-token.md](docs/decisions/0011-refresh-token.md)와 [docs/decisions/0016-refresh-token-reuse-grace.md](docs/decisions/0016-refresh-token-reuse-grace.md)에 있습니다.

`POST /api/v1/sellers/login/kakao`는 카카오 인가 코드와 Redirect URI를 받아 로그인하고, 처음이면 가입시킵니다. 응답은 이메일 로그인과 같은 토큰 한 쌍입니다. 쓰려면 카카오 개발자 사이트에서 앱을 만들어 `KAKAO_REST_API_KEY`, `KAKAO_CLIENT_SECRET`, `KAKAO_ADMIN_KEY`를 환경변수나 `application-local.yml`의 `kkudaero.kakao`에 넣습니다. REST API 키가 없으면 503을 돌려줍니다. 카카오로 가입한 계정은 비밀번호가 없어 비밀번호 변경을 쓸 수 없고, 비밀번호 없이 탈퇴합니다. 로그인과 이미 쓴 인가 코드의 401은 실제 카카오 서버로 확인했고, 탈퇴할 때 연결 끊기는 확인하지 못했습니다. 배경은 [docs/decisions/0019-kakao-login.md](docs/decisions/0019-kakao-login.md)에 있습니다.

같은 이메일로 로그인에 5번 실패하면 15분 동안 그 이메일로는 로그인할 수 없고 429를 돌려줍니다. 기준은 `kkudaero.login-attempt`에 있습니다. 배경은 [docs/decisions/0012-login-attempt-limit.md](docs/decisions/0012-login-attempt-limit.md)에 있습니다.

만료된 리프레시 토큰과 오래된 로그인 실패 기록은 하루에 한 번 지웁니다. 주기는 `kkudaero.cleanup.interval`로 바꿉니다. 배경은 [docs/decisions/0014-expired-record-cleanup.md](docs/decisions/0014-expired-record-cleanup.md)에 있습니다.

## 프로필과 사업자 정보

`GET /api/v1/sellers/me`는 이메일과 함께 `name`, `business`(상호, 사업자등록번호, 통신판매업 신고번호, 전자상거래업자부호)를 돌려줍니다. 입력하지 않은 항목은 `null`입니다. `PATCH /api/v1/sellers/me/profile`은 이름을, `PUT /api/v1/sellers/me/business`는 사업자 정보를 한꺼번에 바꿉니다. 이름, 사업자등록번호, 통신판매업 신고번호는 암호화해 저장하고, 응답은 가리지 않은 값이라 화면에서 가려서 보여 줍니다. 배경은 [docs/decisions/0017-seller-profile-business.md](docs/decisions/0017-seller-profile-business.md)에 있습니다.

## 비밀번호 변경

`PATCH /api/v1/sellers/me/password`에 `currentPassword`와 `newPassword`를 보내면 비밀번호를 바꿉니다. 바꾸면 이전 리프레시 토큰이 모두 무효가 되고, 응답으로 새 토큰 한 쌍을 받습니다. 현재 비밀번호가 틀리면 403, 새 비밀번호가 현재와 같으면 400입니다. 배경은 [docs/decisions/0015-password-change.md](docs/decisions/0015-password-change.md)에 있습니다.

## 탈퇴

`POST /api/v1/sellers/me/withdrawal`에 현재 비밀번호를 보내면 계정과 주문, 알림, 체크리스트 기록, 리프레시 토큰을 모두 지웁니다. 되돌릴 수 없고, 이미 받은 토큰은 401이 됩니다. 셀러 데이터를 담는 테이블을 새로 만들면 `SellerService.deleteSeller`에서 함께 지워야 합니다. 배경은 [docs/decisions/0009-seller-withdrawal.md](docs/decisions/0009-seller-withdrawal.md)에 있습니다.

## 개인정보 암호화

개인통관고유부호, 이름, 주소, 전화번호 컬럼에는 `@Convert(converter = EncryptedStringConverter.class)`를 붙여 암호화해서 저장합니다. 로그에 꼭 남겨야 하면 `MaskingUtil`로 가립니다. 암호화 키를 잃으면 저장된 값을 복구할 수 없습니다. 배경은 [docs/decisions/0004-personal-data-encryption.md](docs/decisions/0004-personal-data-encryption.md)에 있습니다.

## 시작 체크리스트

`GET /api/v1/checklist-steps`는 구매대행 시작 준비 5단계와 내가 완료한 단계를 돌려주고, `PATCH /api/v1/checklist-steps/{step}`은 단계를 완료로 표시하거나 되돌립니다. 배경은 [docs/decisions/0007-checklist.md](docs/decisions/0007-checklist.md)에 있습니다.

## 관부가세·마진 예상 계산

`POST /api/v1/duty-estimates`에 물품 금액, 배송비, 관세율, 판매가를 보내면 목록통관 여부와 합산과세 위험, 예상 관부가세와 마진을 돌려줍니다. 결과는 언제나 예상치입니다. 계산 방식은 [docs/decisions/0002-duty-estimate-calculation.md](docs/decisions/0002-duty-estimate-calculation.md)에 있습니다.

환율을 비우면 관세청 과세환율을 조회해 씁니다. 조회하려면 공공데이터포털에서 `관세청_관세환율정보(GW)` 활용 신청을 하고, 일반 인증키(Decoding)를 `CUSTOMS_EXCHANGE_SERVICE_KEY` 환경변수나 `application-local.yml`의 `kkudaero.exchange.service-key`에 넣습니다. 키가 없으면 환율을 직접 넣은 요청만 계산됩니다. 배경은 [docs/decisions/0003-customs-exchange-rate.md](docs/decisions/0003-customs-exchange-rate.md)에 있습니다.

## 주문 추적 보드

`/api/v1/orders`로 주문을 등록·조회·수정·삭제하고 `PATCH /api/v1/orders/{orderId}/status`로 진행 상태를 바꿉니다. 셀러는 자기 주문만 볼 수 있고, 수취인 이름과 개인통관고유부호는 암호화해서 저장합니다. 배경은 [docs/decisions/0005-order-board.md](docs/decisions/0005-order-board.md)에 있습니다.

## 통관 진행 조회

`GET /api/v1/orders/{orderId}/customs-status`는 주문의 국제 운송장번호로 관세청 화물통관 진행정보를 조회합니다. 조회하려면 UNIPASS에서 화물통관진행정보조회 OpenAPI 인증키를 받아 `UNIPASS_API_KEY` 환경변수나 `application-local.yml`의 `kkudaero.unipass.api-key`에 넣습니다. 키가 없으면 503을 돌려줍니다. 일본에서 특송으로 들어온 화물은 운송장번호 그대로 조회되는 것을 실제 응답으로 확인했습니다. 배경은 [docs/decisions/0006-customs-status.md](docs/decisions/0006-customs-status.md)에 있습니다.

## 통관 자동 조회와 알림

국제 운송장번호가 있고 끝나지 않은 주문의 통관 상태를 30분마다 조회합니다. 상태가 바뀌면 알림을 한 번 만들고, `GET /api/v1/notifications`로 확인해 `PATCH /api/v1/notifications/{notificationId}`로 읽음 표시합니다. `POST /api/v1/notifications/read-all`은 읽지 않은 알림을 한 번에 모두 읽음으로 표시합니다. 주기는 `kkudaero.customs.poll-interval`로 바꿉니다. 메일과 푸시는 보내지 않습니다. 배경은 [docs/decisions/0008-customs-notification.md](docs/decisions/0008-customs-notification.md)에 있습니다.

## 합산과세 주의 알림

주문을 등록하거나 고쳤을 때, 같은 셀러의 주문 가운데 수취인(개인통관고유부호), 구매처, 구매일이 모두 같은 주문이 더 있으면(해외 판매자를 둘 다 적었으면 판매자도 같아야 합니다) 알림(`COMBINED_TAXATION_WARNING`)을 하나 만듭니다. 금액은 보지 않습니다. 해외 판매자(`overseasSellerName`)가 같은 주문이 있으면 합산과세될 수 있다고 알리고, 판매자를 적지 않은 주문과는 "해외 판매자까지 같으면"이라는 조건을 붙여 알립니다. 판매자가 서로 다르면 알리지 않습니다. 취소한 주문과 개인통관고유부호가 없는 주문은 대상에서 뺍니다. 기준의 근거는 [docs/references/combined-taxation.md](docs/references/combined-taxation.md)에, 배경은 [docs/decisions/0020-combined-taxation-warning.md](docs/decisions/0020-combined-taxation-warning.md)에 있습니다.

## 알림 설정

`GET /api/v1/sellers/me/notification-settings`는 알림 채널(카카오 알림톡과 받을 전화번호, 이메일), 알림을 받을 상황, 방해 금지 시간을 돌려주고, 저장한 적이 없으면 기본값을 돌려줍니다. `PUT`은 전체를 한꺼번에 저장합니다. 입항, 통관 완료·반출, 합산과세 주의 알림을 끄면 그 상황의 알림을 만들지 않고, 통관 보류 알림은 끌 수 없습니다. 채널, 방해 금지 시간, 체크리스트 마감은 저장만 하고 아직 쓰지 않습니다. 전화번호는 암호화해 저장합니다. 배경은 [docs/decisions/0018-notification-setting.md](docs/decisions/0018-notification-setting.md)에 있습니다.

## 상황별 대응 매뉴얼

`GET /api/v1/manuals`는 통관 보류, 개인통관고유부호 오류·만료, 해외 품절, 배송 지연·파손 매뉴얼의 목록을, `GET /api/v1/manuals/{situation}`은 대응 순서와 고객 안내 문구를 돌려줍니다. 내용은 `src/main/resources/manual/manuals.json`에 있고 지금은 모두 검수 전 초안(`isReviewed: false`)입니다. 검수가 끝나면 이 파일만 고칩니다. 배경은 [docs/decisions/0010-manual.md](docs/decisions/0010-manual.md)에 있습니다.

## 빌드 확인

```bash
./gradlew clean build
```

테스트는 PostgreSQL 없이 H2(PostgreSQL 모드)로 돕니다.

`PostgresIntegrationTest`는 실제 PostgreSQL에서 마이그레이션, 암호화 컬럼, 연쇄 삭제, 탈퇴 삭제를 확인합니다. `POSTGRES_TEST_URL` 환경변수가 있을 때만 돌고, 없으면 건너뜁니다. 로컬에서 돌리려면 비어 있는 테스트용 DB를 만들고 접속 정보를 줍니다. 쓰던 DB를 주지 마세요. 마이그레이션이 그 DB에 적용됩니다.

```bash
POSTGRES_TEST_URL=jdbc:postgresql://localhost:5432/kkudaero_test POSTGRES_TEST_USERNAME=<사용자> POSTGRES_TEST_PASSWORD=<비밀번호> ./gradlew clean build
```

## 배포

AWS 서울 리전의 Lightsail에 Docker 이미지로 올릴 계획입니다. 아직 배포하지 않았습니다. 순서는 [docs/deployment.md](docs/deployment.md)에, 배경은 [docs/decisions/0013-deployment.md](docs/decisions/0013-deployment.md)에 있습니다. 배포는 GitHub Actions의 `Deploy` 워크플로를 손으로 실행합니다.

```bash
docker build --tag kkudaero-server .
```

설정은 모두 환경변수로 줍니다. 이미지에는 비밀값이 들어가지 않습니다.

| 환경변수 | 필수 | 설명 |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | 예 | PostgreSQL 접속 정보 |
| `JWT_SECRET` | 예 | Base64로 인코딩한 32바이트 이상의 값 |
| `PERSONAL_DATA_ENCRYPTION_KEY` | 예 | Base64로 인코딩한 32바이트 값. 잃으면 저장된 개인정보를 복구할 수 없습니다 |
| `CORS_ALLOWED_ORIGINS` | 아니요 | 웹 주소. 기본값 `http://localhost:3000` |
| `UNIPASS_API_KEY` | 아니요 | 없으면 통관 조회가 503을 돌려줍니다 |
| `KAKAO_REST_API_KEY` | 아니요 | 없으면 카카오 로그인이 503을 돌려줍니다 |
| `KAKAO_CLIENT_SECRET` | 아니요 | 카카오 앱에서 클라이언트 시크릿을 켰으면 넣습니다 |
| `KAKAO_ADMIN_KEY` | 아니요 | 없으면 탈퇴할 때 카카오 연결을 끊지 못합니다 |
| `CUSTOMS_EXCHANGE_SERVICE_KEY` | 아니요 | 없으면 환율을 직접 넣은 계산만 됩니다 |
| `JWT_ACCESS_TOKEN_TTL`, `JWT_REFRESH_TOKEN_TTL` | 아니요 | 기본값 1시간, 14일 |
| `JWT_REFRESH_TOKEN_REUSE_GRACE` | 아니요 | 방금 쓴 리프레시 토큰을 다시 받아 주는 시간. 기본값 10초 |
| `FORWARD_HEADERS_STRATEGY` | 아니요 | 프록시 뒤에서 띄울 때 `native`. 기본값 `none` |
| `API_DOCS_ENABLED` | 아니요 | `false`면 Swagger 화면과 OpenAPI 명세를 끕니다. 운영에서는 끕니다 |

- 상태 확인: `GET /actuator/health`는 인증 없이 `{"status":"UP"}`을 돌려줍니다. DB에 연결하지 못하면 503과 `DOWN`입니다.
- 종료 신호를 받으면 처리 중인 요청을 최대 30초 기다린 뒤 내려갑니다.

## CI

`dev`와 `main`으로 가는 PR, 그리고 `dev` 푸시마다 GitHub Actions(`.github/workflows/ci.yml`)가 PostgreSQL 17을 띄우고 `./gradlew clean build`를 돌립니다. PostgreSQL 검증 테스트가 건너뛰어지면 실패로 처리합니다. 이어서 Docker 이미지를 만들고, 컨테이너를 띄워 상태 확인이 `UP`인지 봅니다. 실패하면 테스트 리포트가 실행 결과에 첨부됩니다.

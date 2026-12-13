# 배포 절차

AWS 서울 리전의 Lightsail에 서버를 올리는 순서다. 구성을 정한 이유는 [decisions/0013-deployment.md](decisions/0013-deployment.md)에 있다.

**이 절차로 실제 배포를 해 보지 않았다.** 처음 따라 할 때 막히는 곳이 있으면 이 문서를 고친다.

## 구성

```
인터넷 ── 443 ── Caddy(HTTPS 인증서 자동 발급) ── 8080 ── kkudaero-server ── Lightsail 관리형 PostgreSQL
```

- 서버 한 대에서 Docker Compose로 Caddy와 서버 컨테이너 두 개를 띄운다. 파일은 `deploy/compose.yml`, `deploy/Caddyfile`이다.
- 이미지는 GitHub Container Registry(`ghcr.io/kkudaero/kkudaero-server`)에 올린다. 태그는 커밋 해시다.
- 배포는 GitHub Actions의 `Deploy` 워크플로를 손으로 실행한다. 실행할 때 고른 브랜치의 커밋이 올라간다.
- 비밀값은 서버의 `.env` 파일에만 둔다. 저장소, 이미지, 워크플로 파일에는 없다.

## 처음 한 번 준비할 것

### 1. AWS

1. Lightsail 서울 리전에 Linux 인스턴스를 만든다. JVM과 Caddy가 함께 도니 메모리 1GB 이상을 고른다. 실제 사용량은 재 보지 않았다.
2. 고정 IP를 만들어 인스턴스에 붙인다.
3. 인스턴스 방화벽에서 80, 443을 연다. 22는 자기 IP에서만 열 수 있으면 그렇게 한다. GitHub Actions가 SSH로 들어오므로 22를 막으면 배포 워크플로를 쓸 수 없다.
4. 같은 리전에 관리형 PostgreSQL을 만든다. 공개 모드는 끄고, 자동 백업을 켠다. 테스트는 PostgreSQL 17로 돌리므로 고를 수 있는 가장 가까운 버전을 쓴다.
5. 결제 알림(예산)을 설정한다.

### 2. 도메인

API에 쓸 도메인(예: `api.<도메인>`)의 A 레코드를 고정 IP로 향하게 한다. Caddy가 이 도메인으로 인증서를 받는다. 도메인이 없으면 HTTPS를 쓸 수 없다.

### 3. 서버

1. Docker와 Compose 플러그인을 설치한다.
2. 배포 폴더를 만든다. 기본값은 `/opt/kkudaero`이고, 배포에 쓸 사용자가 쓸 수 있어야 한다.
3. `deploy/.env.example`을 그 폴더에 `.env`로 복사하고 값을 채운 뒤 `chmod 600 .env`를 한다.
   - `JWT_SECRET`, `PERSONAL_DATA_ENCRYPTION_KEY`는 `openssl rand -base64 32`로 새로 만든다. 로컬에서 쓰던 값을 쓰지 않는다.
   - `PERSONAL_DATA_ENCRYPTION_KEY`는 서버 밖 안전한 곳에 따로 보관한다. 잃으면 저장된 개인정보를 복구할 수 없다.
   - `CORS_ALLOWED_ORIGINS`에는 웹 주소를 넣는다.
4. 배포 전용 SSH 키를 새로 만들어 공개 키를 서버에 등록한다. 개인용 키를 쓰지 않는다.

### 4. GitHub

저장소 Settings에서 설정한다.

1. Environments에 `production`을 만들고 Required reviewers에 자신을 넣는다. 배포 전에 승인 단계가 생긴다.
2. `production` 환경의 Secrets에 넣는다.

   | 이름 | 값 |
   |---|---|
   | `DEPLOY_HOST` | 서버의 고정 IP나 도메인 |
   | `DEPLOY_USER` | 배포에 쓸 서버 사용자 |
   | `DEPLOY_SSH_KEY` | 배포 전용 SSH 개인 키 |
   | `DEPLOY_KNOWN_HOSTS` | `ssh-keyscan <서버 주소>`의 출력. 서버에서 본 호스트 키와 같은지 확인한다 |

3. 배포 폴더가 `/opt/kkudaero`가 아니면 Variables에 `DEPLOY_PATH`를 넣는다.
4. 첫 배포에서 이미지 패키지가 만들어지면 비공개다. 서버가 받을 수 있도록 패키지를 공개로 바꾸거나, 서버에서 읽기 전용 토큰으로 `docker login ghcr.io`를 한다. 이미지는 이 공개 저장소의 코드로만 만들어지고 비밀값이 들어 있지 않다.

### 5. 외부 서비스

- 카카오 개발자 콘솔: 운영 웹 주소의 Redirect URI를 등록한다.
- 관세청 UNIPASS, 공공데이터포털: 서버 IP를 등록해야 하는 키라면 고정 IP를 등록한다. 해외가 아닌 서울 리전 IP에서 호출되는지는 배포 뒤에 확인한다.

## 배포하기

1. GitHub Actions에서 `Deploy` 워크플로를 고르고 Run workflow를 누른다. 브랜치는 `main`을 고른다.
2. `image` 작업이 이미지를 만들어 올린다.
3. `deploy` 작업이 승인을 기다린다. 승인하면 compose 파일을 서버에 복사하고 새 이미지로 컨테이너를 다시 띄운 뒤, 상태 확인이 `UP`이 될 때까지 기다린다.
4. `https://<도메인>/actuator/health`가 `{"status":"UP"}`을 돌려주는지 확인한다.

DB 마이그레이션은 서버가 뜰 때 Flyway가 적용한다.

## 되돌리기

서버에서 이전 커밋 해시로 다시 띄운다.

```bash
cd /opt/kkudaero
echo 'IMAGE_TAG=<이전 커밋 해시>' > image.env
docker compose --env-file .env --env-file image.env up --detach
```

이미 적용된 DB 마이그레이션은 되돌아가지 않는다. 컬럼을 지우거나 바꾸는 마이그레이션이 들어간 배포는 이전 이미지로 돌아갈 수 없을 수 있으니, 그런 배포 전에는 DB 스냅샷을 만든다.

## 로그 보기

```bash
cd /opt/kkudaero
docker compose --env-file .env --env-file image.env logs --tail 200 server
```

컨테이너 로그는 파일 하나에 10MB, 다섯 개까지 남는다.

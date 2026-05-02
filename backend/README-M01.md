# M01 Backend

## Services

- `app-server`: `http://localhost:8080`

## Local Environment

M01 is now fixed to MySQL. Default connection:

```text
host: 127.0.0.1
port: 3306
database: wanyue_knowledge_payment
username: root
password: 123456
```

JWT secret is configured in the unified app config:

```text
Set `JWT_SECRET` in your local `.env` or deployment environment.
```

Create the database before starting services:

```sql
CREATE DATABASE IF NOT EXISTS wanyue_knowledge_payment
DEFAULT CHARACTER SET utf8mb4
DEFAULT COLLATE utf8mb4_unicode_ci;
```

## Build

```powershell
mvn -f backend/pom.xml -DskipTests package
```

## Start

If you use NATAPP or another changing public address, update [backend/shared-public-url.yml](/c:/Users/lok/Desktop/Wanyue-knowledge-payment-UNI-APP-master/backend/shared-public-url.yml:3) first, then start the app:

```powershell
java -jar backend/app-server/target/app-server-0.1.0-SNAPSHOT.jar
```

## Smoke Test

```powershell
$mobile='13800000000'
$sms = Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/api/auth/v1/sms/send-code' -ContentType 'application/json' -Body (@{mobile=$mobile;bizType='register'} | ConvertTo-Json)
$register = Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/api/auth/v1/register' -ContentType 'application/json' -Body (@{mobile=$mobile;code=$sms.data.devCode;password='abc123456'} | ConvertTo-Json)
$token = $register.data.accessToken
Invoke-RestMethod -Method Get -Uri 'http://localhost:8080/api/user/v1/profile' -Headers @{Authorization="Bearer $token"}
Invoke-RestMethod -Method Put -Uri 'http://localhost:8080/api/user/v1/profile' -Headers @{Authorization="Bearer $token"} -ContentType 'application/json' -Body (@{nickname='测试用户';avatar='';gender=1;province='浙江省';city='杭州市';district='西湖区';addressDetail='文三路100号'} | ConvertTo-Json)
```

`wanyue.sms.provider` defaults to `aliyun-auth`, which uses Aliyun Phone Number Verification Service SMS authentication APIs:

- `SendSmsVerifyCode`: sends the verification code.
- `CheckSmsVerifyCode`: verifies the code.

Fill these values in `backend/app-server/src/main/resources/application.yml`:

```yaml
wanyue:
  sms:
    provider: aliyun-auth
    debug-return-code: false
    aliyun-auth:
      access-key-id: your_access_key_id
      access-key-secret: your_access_key_secret
      endpoint: dypnsapi.aliyuncs.com
      scheme-name: your_scheme_name
      country-code: 86
      sign-name: your_system_sign_name
      template-code: your_system_template_code
```

For local development without Aliyun, set `provider: console` and `debug-return-code: true`. That mode generates a real random code locally, stores the BCrypt hash in MySQL, writes a send log, and returns `devCode` only for testing.

## WeChat Mini Program Login

The project now supports real WeChat Mini Program login in `auth-service`.

1. Fill the Mini Program AppID in `frontend/user-app/src/manifest.json`:

```json
{
  "mp-weixin": {
    "appid": "your_wechat_mini_program_appid"
  }
}
```

2. Fill the backend config in `backend/app-server/src/main/resources/application.yml` or environment variables:

```yaml
wanyue:
  wechat:
    mock-enabled: false
    app-id: your_wechat_mini_program_appid
    app-secret: your_wechat_mini_program_app_secret
```

Equivalent environment variables:

```text
WECHAT_MOCK_ENABLED=false
WECHAT_APP_ID=your_wechat_mini_program_appid
WECHAT_APP_SECRET=your_wechat_mini_program_app_secret
```

3. Rebuild and start `app-server`.

4. Build the Uni App Mini Program bundle:

```powershell
cd frontend/user-app
npm run build:mp-weixin
```

5. Open `frontend/user-app/dist/build/mp-weixin` in WeChat Developer Tools, then click `Continue with WeChat` on `/pages/login/index`.

Implementation path:

- Frontend calls `uni.login({ provider: 'weixin' })`.
- The returned `code` is sent to `/api/auth/v1/wechat/mini/login`.
- `auth-service` exchanges the code for `openid` via WeChat `jscode2session`.
- If the user does not exist, the backend creates a new student account automatically and returns the normal JWT token pair.

Notes:

- Real WeChat login must be tested in the WeChat Mini Program runtime. Plain H5 browser login is still not the primary path in this project.
- If you keep `mock-enabled: true`, the backend will generate a mock WeChat identity instead of calling WeChat.

## Shared Public URL

Payment callbacks and the WeChat H5 callback now read the shared config file [backend/shared-public-url.yml](/c:/Users/lok/Desktop/Wanyue-knowledge-payment-UNI-APP-master/backend/shared-public-url.yml:1).

For local NATAPP-based debugging, edit this one line only:

```yaml
wanyue:
  shared:
    public-base-url: http://your-current-natapp-domain.natappfree.cc
```

After NATAPP gives you a new domain, update that one line and restart `app-server`.

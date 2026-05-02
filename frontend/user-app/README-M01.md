# M01 User App

当前用户端仅保留 H5 版本。

## Install

```powershell
cd frontend/user-app
npm install
```

## Start H5

```powershell
npm run dev:h5
```

H5 默认运行在 `http://localhost:5173`，开发期通过代理访问 `http://localhost:8080`。

## Build

```powershell
npm run build:h5
```

如需在构建产物中指定后端地址，可在 `frontend/user-app/.env.local` 中配置：

```env
VITE_API_BASE_URL=https://your-api.example.com
```

## Pages

- `/pages/mine/index`: 个人中心和登录入口。
- `/pages/login/index`: 短信登录、密码登录、微信 H5 登录。
- `/pages/register/index`: 手机号注册。
- `/pages/forgot/index`: 密码重置。
- `/pages/profile/index`: 个人资料和地址编辑。

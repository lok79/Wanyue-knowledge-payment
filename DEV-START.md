# 开发启动说明

本仓库使用项目内置启动器来管理整合后的 Spring Boot 应用和前端应用。

## 快速命令

在仓库根目录执行下面命令可重启全部服务：

```powershell
.\run-dev.cmd
```

会自动读取本地环境变量文件：

- `.env`：后端与通用运行参数。
- `.env.player`：AliPlayer 相关参数（可由 `.env.player.example` 复制）。

## 仅后端命令

仅重启后端：

```powershell
.\run-dev.cmd -BackendOnly
```

仅重启后端且跳过构建：

```powershell
.\run-dev.cmd -BackendOnly -SkipBuild
```

仅停止后端服务：

```powershell
powershell -NoLogo -NoProfile -ExecutionPolicy Bypass -File .\scripts\dev\stop-all.ps1 -BackendOnly
```

## 仅前端命令

仅重启全部前端：

```powershell
.\run-dev.cmd -FrontendOnly
```

## 启动内容

`full` 和 `core` 两种后端分组都会启动：

- `app-server`，端口 `8080`

前端应用：

- `user-app`，端口 `5173`
- `admin-web`，端口 `5174`
- `teacher-web`，端口 `5175`

## 说明

- 启动后端时会先执行 `mvn -f backend/pom.xml -DskipTests package`，再通过 `java -jar` 启动 `app-server`。
- 如果只想基于现有 jar 快速重启，可使用 `-SkipBuild`。
- `run-dev.cmd` 是幂等重启行为：先停止选中的服务，再重新启动。
- 日志输出目录为 `.dev/logs/`。
- 运行状态文件位于 `.dev/run/state.json`。
- 前端开发服务器已配置 `strictPort: true`，端口冲突会直接报错，不会静默切换端口。

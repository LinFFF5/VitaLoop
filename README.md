# 基于用户健康画像与动态反馈的个性化运动饮食管理系统

本项目为毕业设计《基于用户健康画像与动态反馈的个性化运动饮食管理系统》配套代码工程。

## 目录结构
- `backend/`：Spring Boot 3（JDK 17 + Maven + Spring Data JPA + Spring Security + DeepSeek API 集成，默认端口 `8088`）
- `frontend/`：Vue 3（Vite + Element Plus + ECharts + Axios，默认端口 `5173`，自动代理 `/api` 到 `8088`）
- `../sql/`：MySQL 8.0 建表脚本（16 张表）与演示数据
- `../docker-compose.yml`：一键启动本地 MySQL 8 容器（端口 `3306`，密码 `root`）

## 启动步骤

### 1. 确认 MySQL 8 容器运行中
在 `d:\job` 目录执行：
```powershell
docker compose up -d
```

### 2. 启动后端（推荐用 IntelliJ IDEA）
1. 打开 **IntelliJ IDEA → Open**，选择 `d:\job\health-diet-fitness-system\backend`。
2. 等待 Maven 自动加载依赖后，运行 `com.dietfitness.DietFitnessApplication`。
3. 如需启用 DeepSeek AI 协同生成方案，可在 IDEA Run Configuration 的环境变量中添加：
   - `DEEPSEEK_API_KEY=sk-你的密钥`
   （未配置时自动降级为本地多因子评分规则引擎，不影响演示。）

### 3. 启动前端
在 `d:\job\health-diet-fitness-system\frontend` 目录执行：
```powershell
npm run dev
```
浏览器访问 `http://localhost:5173` 即可使用。

## 演示账号（密码均为 `123456`）
- **普通用户（减脂 + 护膝）**：`user1`
- **普通用户（控糖）**：`user2`
- **营养师**：`dietitian1`
- **管理员**：`admin`

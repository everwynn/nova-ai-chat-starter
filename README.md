# Nova AI Chat Starter

[![build](https://github.com/Everwynn/nova-ai-chat-starter/actions/workflows/build.yml/badge.svg)](https://github.com/Everwynn/nova-ai-chat-starter/actions/workflows/build.yml)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.everwynn/nova-ai-chat-spring-boot-starter)](https://central.sonatype.com/artifact/io.github.everwynn/nova-ai-chat-spring-boot-starter)

JDK8 / Spring Boot 2.3–2.7 的 SSE 对话生命周期 Starter。不升级 JDK，不引入完整 AI 框架，把连接、会话、停止、心跳和有界队列管好。

> **Status: 0.1.0 / 0.1.1 / 0.1.2 均已发布到 Maven Central。**
> 推荐 `io.github.everwynn:nova-ai-chat-spring-boot-starter:0.1.2`：支持 Spring Boot 2.3.x–2.7.x；0.1.1 起修复 Boot 2.3–2.6 自动配置不加载，0.1.2 起未连接的 `send` 直接返回失败。
> 截至 0.1.2：18 个自动化测试 + 1 个 2.3.7 冒烟测试通过；SSE 流式、停止生成、刷新回显已在浏览器实测。0.x API 仍可能调整，暂不建议直接用于生产。
> 如果这个方向对你有用，请通过 Issue 告诉我你的场景。

> **第一次接入？** 直接跳到 [Quick start](#quick-start)。不需要写 Controller：加依赖、打开两个开关、用 `/api/ai/chat/online` 自检，再用 `EventSource` 连接。完整可运行页面见 [示例 chat.html](examples/spring-boot-demo/src/main/resources/static/chat.html)。

**一句话定位：**

> Bring your own model client; we handle the SSE chat lifecycle.

---

## 目录

- [Why this exists](#why-this-exists)
- [Why not just use AI4J or Solon AI?](#why-not-just-use-ai4j-or-solon-ai)
- [What it does](#what-it-does)
- [What it will NOT do](#what-it-will-not-do)
- [Who it's for](#who-its-for)
- [Who it's NOT for](#who-its-not-for)
- [Compatibility](#compatibility)
- [Design notes](#design-notes)
- [Repository status](#repository-status)
- [Roadmap](#roadmap)
- [Quick start](#quick-start)
- [Documentation](#documentation)
- [Feedback wanted](#feedback-wanted)
- [License](#license)

---

## Why this exists

很多 JDK8 / Spring Boot 2.3–2.7 项目不是不想升级，而是升不动：`javax` 迁移、依赖树、停机窗口、合规审批，每一项都要时间。

与此同时，AI 接入已经有两类成熟方案：

- **完整框架**：Spring AI、LangChain4j、Solon AI。
- **JDK8 SDK**：AI4J。

但它们解决的主要是「怎么调模型」「怎么做 RAG/Agent」。真正让对话上线的，是另一层问题：

- `EventSource` 不能自定义 Header，鉴权怎么做？
- 连接断了怎么清理？心跳怎么发？
- 用户点「停止生成」，是断开上游，还是只停止推送？
- 会话历史什么时候写？半截回答要不要落库？
- 生成线程池多大？队列满了怎么办？
- 多实例部署，会话放内存还是 Redis？

**这一层，通常要靠复制博客代码，然后每个人踩一遍坑。**

这个项目只做这一层。

---

## Why not just use AI4J or Solon AI?

| 你的需求 | 建议 |
|---|---|
| 多模型接入、RAG、Tool Call、Agent | 直接用 AI4J 或 Solon AI |
| 新项目，可以升级 JDK17 / Boot 3 | 直接用 Spring AI 或 LangChain4j |
| 已有模型调用，只想把 SSE 对话跑稳 | 用这个 Starter |
| 不想引入完整框架，想保持低锁定 | 用这个 Starter |
| 需要开箱即用的完整 AI 平台 | 不适合这个项目 |

这个 Starter 不替代 AI4J / Solon AI。它甚至可以和它们共存：

- 你可以用 AI4J 作为模型客户端，把它包装成 `LlmClient`。
- 你也可以用公司现有网关，只把 SSE 生命周期交给这个 Starter。
- 内置的 OpenAI 兼容客户端只是「默认实现」，不是唯一选择。

---

## What it does

- SSE 连接管理：注册、心跳、断线清理、在线数监控（`SseChatGateway`）。
- 会话历史：按 sessionId 存取，保留最近 N 轮，内存实现带 TTL 清扫与上限淘汰，支持自定义 SPI。
- 停止生成：收到停止请求后由 HTTP 线程立即收尾——写已生成部分、推 `stopped`、释放运行位；`hard` 额外 best-effort 断开上游连接，`soft` 不打断上游。
- 生成调度：固定线程池 + 有界队列，队列满返回「服务繁忙」。
- 事件协议：`start` / `delta` / `end` / `stopped` / `error`，外加 `connect` / `ping`；统一 `message` 事件 + `type` 字段。
- 模型客户端：`LlmClient` SPI，内置 OpenAI 兼容实现与 Mock 实现（`nova.ai.mock=true` 可离线演示）。
- 自动配置：Boot 2.3–2.7 双注册（`AutoConfiguration.imports` + `spring.factories`），两级开关。
- 可选端点：9 个 HTTP 端点，`nova.ai.endpoint.enabled=true` 才暴露；两级开关默认关闭；自定义 `LlmClient` / `ChatSessionStore` 不会被覆盖，自定义 `ChatGateway` 需标 `@Primary`。

---

## What it will NOT do

- 不做 RAG / Agent / Tool Calling。
- 不做模型路由 / AI 网关。
- 不做产品级前端 UI；示例工程提供一个可复制的联调页。
- 不做托管服务。
- 不承诺 SLA，不承诺长期维护（验证阶段）。

---

## Who it's for

- 仍在 JDK8 / Spring Boot 2.3–2.7 的存量 Spring MVC 项目。
- 已有模型调用方式（自研 HttpClient、AI4J、公司网关），只缺 SSE 治理；或者没有现成客户端，但接受 OpenAI 兼容接口。
- 不想引入完整 AI 框架，想保持低锁定。
- 需要会话、停止、心跳、断线、队列这些生产细节。

## Who it's NOT for

- 新项目，已经升级 JDK17 / Boot 3。
- 需要 RAG / Agent / Tool Calling。
- 想要开箱即用的完整 AI 平台。
- 只需要一次性非流式调用。

---

## Compatibility

| 项目 | 支持范围 |
|---|---|
| JDK | 8 |
| Spring Boot | 2.3.x – 2.7.x（0.1.1 起）；0.1.0 仅 2.7.x |
| Servlet | `javax.servlet` 3.1+ |
| Web 栈 | Spring MVC（不要求 WebFlux） |
| 模型服务 | OpenAI 兼容（OpenAI / DeepSeek / 通义兼容 / vLLM / Ollama） |
| 构建 | 项目自身用 Maven；使用方可用 Maven 或 Gradle |

不支持的组合：

- **0.1.0 + Spring Boot 2.3.x – 2.6.x**：不支持，需升级到 0.1.1+（走 `spring.factories`）；0.1.0 在这些版本下**启动正常、无任何报错，但 `/api/ai/chat/*` 全部 404**。
- **Spring Boot 2.2 及以下**：未适配。
- **Spring Boot 3.x**：`javax.servlet` → `jakarta.servlet`，需另发适配版。
- **WebFlux**、**JDK 7 及以下**。

---

## Design notes

- **自动配置注册**：同时提供 `META-INF/spring/...AutoConfiguration.imports`（2.7 读取）与 `META-INF/spring.factories`（2.3–2.6 读取）；2.7 会按类名去重，Boot 3 只读 `imports`。
- **命名空间**：`javax.servlet`，不是 `jakarta.servlet`。
- **命名**：`nova-ai-chat-spring-boot-starter` 遵循第三方 Starter 的 `*-spring-boot-starter` 约定；`spring-boot-starter-*` 前缀留给官方 Starter。
- **SSE 实现**：Spring MVC `SseEmitter`，不引入 WebFlux。
- **上游调用**：`HttpURLConnection`，零第三方 SDK。
- **默认关闭**：`nova.ai.enabled=false` 不装配核心 Bean；`nova.ai.endpoint.enabled=false` 不暴露端点，避免和现有安全体系冲突。
- **错误统一为事件**：HTTP 层尽量不抛 500，用 `error` 事件把上游错误透给前端。
- **历史写入策略**：`end` 写完整问答；用户主动 `stopped` 写已生成部分（历史只存 `role` + `content`，不带状态标记）；`error` 不落半截回答。
- **停止语义（0.1.0 起）**：停止请求在 HTTP 线程内**同步完成收尾**——快照已生成内容、写历史、推 `stopped`、释放运行位，不等待 worker 或上游连接。JDK8 下 `HttpURLConnection.disconnect()` 是 best-effort，UI 收尾不依赖它。
- **两种停止模式**：`hard` 注册断开钩子尝试中断上游（省 token），`soft` 完全不打断上游、worker 侧丢弃迟到增量。两种模式的前端表现一致。
- **唯一收尾权**：`GenerationHandle.markFinished()` 用 CAS 保证 stop 与 worker 之间只有一个执行写历史并推送收尾事件，`end` / `stopped` 互斥、不重复写历史。
- **会话存储 SPI**：默认内存，实现 `ChatSessionStore` 即可替换为文件 / Redis / DB。
- **事件出口 SPI**：内置 `SseChatGateway`；实现 `ChatGateway` 并加 `@Primary` 可双写 MQ 或换成 WebSocket。
- **优雅关闭**：`close()` 会取消运行中任务并把已生成部分落库，避免重启后历史只剩提问。

**模块关系：**

```text
your Spring MVC app
        |
        v
nova-ai-chat-spring-boot-starter   (auto-config, endpoints, properties)
        |
        v
nova-ai-core                       (SSE lifecycle, session, scheduler, SPI)
        |
        +--> LlmClient (SPI) --> OpenAI-compatible / AI4J / company gateway
        |
        +--> ChatSessionStore (SPI) --> memory / file / Redis / DB
```

---

## Repository status

| 内容 | 状态 |
|---|---|
| README / 模块文档 | README 覆盖接入步骤；core、starter、examples 各有模块文档 |
| `nova-ai-core` | 已实现：模型、SPI、SSE 抽象、会话存储、调度、停止收尾 |
| `nova-ai-spring-boot-starter` | 已实现：properties、自动配置、9 个端点；发布 artifact 名为 `nova-ai-chat-spring-boot-starter` |
| examples | `spring-boot-demo` 与 `spring-boot-demo-237` 已实现并可运行；其余示例见 Roadmap |
| 自动化测试 | 18 个通过（core 12 + starter 6）；另有 2.3.7 冒烟测试 1 个 |
| Boot 兼容验证 | 2.3.7 与 2.7.18 均跑通（示例在 `examples/`） |
| 浏览器实测 | 流式 / 停止 / 刷新回显，通过 |
| LICENSE / NOTICE | 已添加（Apache-2.0） |
| Maven 发布 | 已发布 0.1.0 / 0.1.1 / 0.1.2 到 Maven Central（parent + core + starter） |
| CI | GitHub Actions：JDK 8 测试 + 2.3.7 冒烟 + 版本一致性校验 |

---

## Roadmap

- [ ] 需求验证（进行中）
- [x] 抽取 `nova-ai-core`
- [x] 写 Starter 自动配置与 properties
- [x] `spring-boot-demo` 示例
- [ ] 其余示例：plain-html、vue-chat
- [x] Maven Central 发布（0.1.0，2026-11-26）
- [x] Boot 2.3–2.6 兼容（`spring.factories`，0.1.1）
- [x] Maven Central 发布（0.1.1）
- [x] GitHub Actions CI（JDK 8 + 2.3.7 冒烟）
- [x] 冷启动验收修复：未连接 `clientId` 的 `send` 返回失败（0.1.2）
- [x] Maven Central 发布（0.1.2）

---

## Quick start

`0.1.2` 已发布到 Maven Central，业务项目直接引依赖即可，不需要先本地 `install`。

> **前置条件：JDK 8 + Spring Boot 2.3.x–2.7.x（推荐 0.1.2；0.1.0 仅支持 2.7.x）。** Spring Boot 2.3–2.6 必须用 0.1.1+，0.1.0 在这些版本下不会加载自动配置（`AutoConfiguration.imports` 机制 2.7 才引入），端点会静默 404；Spring Boot 3.x 因 `jakarta.servlet` 不兼容。

**先选接入方式：**

| 方式 | 适合 | 做法 |
|---|---|---|
| **A. 用内置端点**（推荐先跑通） | 内部工具、Demo、没有现成对话 API | 打开两个开关，直接使用 `/api/ai/chat/*` |
| **B. 只借生命周期** | 已有 API 规范、网关、鉴权或自定义路径 | 关闭 `endpoint.enabled`，注入 `ChatEngine` 自己写 Controller，见文末“自定义接入” |

下面按方式 A 走一遍，全程**不需要写 Controller 或 SSE 管理代码**。

### 1. 添加依赖

Maven：

```xml
<dependency>
  <groupId>io.github.everwynn</groupId>
  <artifactId>nova-ai-chat-spring-boot-starter</artifactId>
  <version>0.1.2</version>
</dependency>
```

Gradle：

```groovy
implementation 'io.github.everwynn:nova-ai-chat-spring-boot-starter:0.1.2'
```

`nova-ai-core` 作为传递依赖自动引入；父 POM `nova-ai-chat-parent` 会作为依赖元数据从中央仓库解析，业务项目**不需要**继承它（Maven 和 Gradle 都一样）。

### 2. 配置

#### 2.1 先用 mock 跑通

两个开关默认都是 `false`，必须同时打开。第一次接入建议先用 `mock` 跑通，不依赖 API Key：

```yaml
spring:
  mvc:
    async:
      request-timeout: -1       # 防止容器层掐断 SSE 长连接

nova:
  ai:
    enabled: true               # 装配核心 Bean（默认 false）
    endpoint:
      enabled: true             # 暴露 /api/ai/chat/*（默认 false）
    mock: true                  # 逐字输出，不访问网络
```

#### 2.2 接入 DeepSeek / 自己的模型

内置了 OpenAI 兼容流式客户端。**DeepSeek 属于兼容接口，不需要自己写 HTTP 调用或 SSE 解析代码**；把 `mock` 设为 `false`，填好 `base-url`、`api-key`、`model` 即可：

```yaml
nova:
  ai:
    enabled: true
    endpoint:
      enabled: true
    mock: false
    base-url: https://api.deepseek.com
    api-key: ${DEEPSEEK_API_KEY}
    model: deepseek-chat
```

`DEEPSEEK_API_KEY` 用环境变量注入，不要写进 YAML：

```powershell
# Windows PowerShell（设置后在同一窗口启动应用）
$env:DEEPSEEK_API_KEY="sk-..."
mvn spring-boot:run
```

```bash
# macOS / Linux
export DEEPSEEK_API_KEY=sk-...
mvn spring-boot:run
```

IntelliJ IDEA：Run/Debug Configurations → Environment variables 填 `DEEPSEEK_API_KEY=sk-...`。Gradle 项目把启动命令换成 `./gradlew bootRun`。

API Key 放在后端环境变量、配置中心或密钥管理系统，不要提交到仓库或下发浏览器；前端只调用你自己的 `/api/ai/chat/*`。

换其他兼容服务通常只改 `base-url`、`model`、`api-key` 三项：

| 模型服务 | `base-url` | `model` | 说明 |
|---|---|---|---|
| DeepSeek | `https://api.deepseek.com` | `deepseek-chat` | 也允许写 `.../v1` |
| OpenAI | `https://api.openai.com` | 按服务商文档填 | 需要对应 API Key |
| vLLM / Ollama | 你的本地地址，如 `http://localhost:11434` | 你拉取的模型名 | 本地无鉴权也要给 `api-key` 填一个非空值（如 `ollama`） |

> 内置客户端会自动拼 `/v1/chat/completions`；`base-url` 写到根地址或 `/v1` 即可，不要带 `/chat/completions`。
>
> 它只发送 `model` / `stream` / `messages`，只读取 `delta.content`；需要 `temperature`、`tools`、`reasoning_content` 等字段时，实现 `LlmClient`。

配置或上游出错时，不会静默失败；启动失败或 SSE 的 `error` 事件会给出原因：

- 启动报 `Could not resolve placeholder 'DEEPSEEK_API_KEY'`：环境变量没设置，或 IDE 没把变量传给启动进程；
- SSE error 提示 `nova.ai.xxx 未配置`：`mock` 已为 `false`，但对应的 `base-url` / `api-key` / `model` 是空值；
- `HTTP 401/403`：Key 无效、过期或无权限，错误内容会带上游响应体（截断）；
- `HTTP 404`（常见原因）：`base-url` 写成了完整的 `/v1/chat/completions`，只写到根地址或 `/v1`。

如果你要接的是**非 OpenAI 兼容**接口（自定义签名 / Header、私有协议、需要按用户动态换 Key），实现 `LlmClient` 并注册为 Bean，内置客户端会自动退让；RAG / Tool Calling 也不在 Starter 范围内。

其余可选项都有默认值，先不用改；完整清单见 [配置项速查](#配置项速查)。

### 3. 启动并自检

你的 Spring Boot 启动类不需要改，也不需要加 `@Enable*` 注解。启动应用后：

```bash
# macOS / Linux / Git Bash
curl http://localhost:8080/api/ai/chat/online
# {"code":0,"msg":"success","data":0}
```

```powershell
# Windows PowerShell
Invoke-RestMethod http://localhost:8080/api/ai/chat/online
```

用 `curl` 自测 `POST /send` 这类带 JSON 请求体的接口时，Windows PowerShell 会剥离 `-d '{"..."}'` 里的双引号，服务端收到非法 JSON 返回 400。把请求体写进无 BOM 的 UTF-8 文件再 `--data-binary @body.json`，或直接用联调页；浏览器的 `fetch` 不受影响。

如果这里 404，先查版本与两个开关，见 [接入前必看](#接入前必看)。

### 4. 前端最小接入

把下面代码放到任意同源页面（例如 `src/main/resources/static/chat.html`）。`clientId` 标识一条 SSE 连接，`sessionId` 标识一段对话；两个 ID 都只能用字母、数字、`_`、`-`，最长 64 位。

```html
<div id="output"></div>
<button id="send">发送</button>
<button id="stop">停止</button>

<script>
  const clientId = 'c-' + Math.random().toString(36).slice(2, 8);
  const sessionId = 's-' + Math.random().toString(36).slice(2, 8);
  const output = document.getElementById('output');
  const sendBtn = document.getElementById('send');
  sendBtn.disabled = true;
  let closed = true;

  const es = new EventSource('/api/ai/chat/connect/' + encodeURIComponent(clientId));
  es.onmessage = (e) => {
    const evt = JSON.parse(e.data);
    if (evt.type === 'connect') { closed = false; sendBtn.disabled = false; }
    if (evt.type === 'start') closed = false;
    if (evt.type === 'delta' && !closed) output.textContent += evt.content;
    if (evt.type === 'end' || evt.type === 'stopped' || evt.type === 'error') {
      closed = true;
      if (evt.type === 'error') output.textContent += '\n[错误] ' + evt.content;
    }
  };

  async function send(message) {
    const res = await fetch('/api/ai/chat/send', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ clientId, sessionId, message })
    });
    const result = await res.json();
    if (result.code !== 0) console.error(result.msg);
  }

  document.getElementById('send').onclick = () => send('你好');
  document.getElementById('stop').onclick = () => {
    fetch('/api/ai/chat/stop/' + encodeURIComponent(sessionId), { method: 'POST' });
  };
</script>
```

上面的片段已经在收到 `connect` 后启用发送按钮；完整可运行页面 [chat.html](examples/spring-boot-demo/src/main/resources/static/chat.html) 还处理了连接状态、历史回显、停止收尾和迟到 `delta`。

片段为了简单，每次刷新都会生成新的 `clientId` / `sessionId`；要支持刷新回显，把这两个值换成稳定的用户/会话 ID（示例页面用 `sessionStorage` 保存）。

`stopped` / `end` 之后仍可能滑入一个迟到的 `delta`，前端必须用 `closed` 标志忽略它。

### 5. 停止、历史回显、清空

```javascript
// 停止当前生成：HTTP 返回时已收尾，SSE 会收到 stopped
fetch('/api/ai/chat/stop/' + encodeURIComponent(sessionId), { method: 'POST' });

// 页面刷新后回显历史：data 为 [{ role: 'user', content: '...' }, ...]
fetch('/api/ai/chat/history/' + encodeURIComponent(sessionId))
  .then((r) => r.json())
  .then((result) => console.log(result.data));

// 清空会话历史
fetch('/api/ai/chat/session/' + encodeURIComponent(sessionId) + '/clear', { method: 'POST' });
```

`stop` 只能停止当前正在生成的回答；没有生成任务时返回 `code=1`（`当前会话没有生成中的回答`）。`sessionId` 在 `send` 时为空会默认取 `clientId`，后续 `stop` / `history` / `clear` 必须使用同一个 ID。

### 联调测试页（可选）

**不是 Starter 自带页面**：加完依赖后访问 `/chat.html` 不会自动出现。需要现成 UI 时，可以把本仓库示例页复制到自己项目的静态目录，仅用于本地联调。下面的命令里，`path\to\nova-ai-chat-starter` / `path/to/nova-ai-chat-starter` 要换成你克隆仓库的实际路径。

Windows PowerShell：

```powershell
New-Item -ItemType Directory -Force 'src\main\resources\static' | Out-Null
Copy-Item 'path\to\nova-ai-chat-starter\examples\spring-boot-demo\src\main\resources\static\chat.html' `
          'src\main\resources\static\chat-test.html'
```

macOS / Linux：

```bash
mkdir -p src/main/resources/static
cp path/to/nova-ai-chat-starter/examples/spring-boot-demo/src/main/resources/static/chat.html \
   src/main/resources/static/chat-test.html
```

前提是 `nova.ai.enabled=true` 且 `nova.ai.endpoint.enabled=true`。启动后访问：

```text
http://localhost:8080/chat-test.html
```

页面支持连接状态、发送、停止、历史回显和清空。先保持 `mock: true` 可以验证 SSE 链路；要验证 DeepSeek 时再改 `mock: false` 并配置好 Key，否则页面里看到的是固定演示文案。

注意事项：

- 页面本身没有鉴权，不要部署到生产；生产环境删除，或用 Spring Security 只在开发环境放行。
- 项目设置了 `server.servlet.context-path` 时，访问地址也要带前缀，并把页面里的 `var API = '/api/ai/chat';` 改成 `var API = 'api/ai/chat';`（去掉开头的 `/`）。
- 页面通过 `EventSource` 连接，不能自定义 Header；项目有登录鉴权时，用 Cookie / Session 或网关放行，不要把 API Key 写进页面。
- 2.3.7 兼容示例里也有同名页面，见 [examples/README.md](examples/README.md)。

### 事件协议

所有事件都走 SSE 的 `message`，`data` 是 JSON，前端按 `type` 分发：

| `type` | `content` | 前端处理 |
|---|---|---|
| `connect` | `connected` | 连接就绪，可以发送 |
| `ping` | `heartbeat` | 心跳，忽略 |
| `start` | `null` | 新建一个回答气泡 |
| `delta` | 增量文本 | 追加到当前回答 |
| `end` | 完整回答 | 结束，替换为完整内容 |
| `stopped` | 已生成部分 | 结束，标记「已停止」 |
| `error` | 错误信息 | 结束并提示错误 |

`start` 一定先于 `delta`；`end` 与 `stopped` 互斥；`error` 之后不会再有 `delta`。每个事件还带 `timestamp`（毫秒时间戳），前端通常忽略。

### 端点

`nova.ai.endpoint.enabled=true` 时注册，前缀 `/api/ai/chat`：

| 方法 | 路径 | 说明 |
|---|---|---|
| `GET` | `/connect/{clientId}` | 建立 SSE 连接，立即收到 `connect` 事件 |
| `POST` | `/send` | 发送消息并触发流式生成 |
| `POST` | `/stop/{sessionId}` | 停止该会话当前生成 |
| `POST` | `/session/{sessionId}/clear` | 清空会话历史 |
| `GET` | `/history/{sessionId}` | 查询会话历史 |
| `GET` | `/sessions` | 列出会话 |
| `DELETE` | `/session/{sessionId}` | 删除会话 |
| `POST` | `/close/{clientId}` | 主动关闭 SSE 连接 |
| `GET` | `/online` | 在线连接数 |

`send` 请求体：

```json
{"clientId":"c-1","sessionId":"s-1","message":"你好"}
```

调用顺序必须是：先 `GET /connect/{clientId}` 建立 SSE，再 `POST /send`；`send` 会立即返回 `code=0`，回答通过 SSE 推送，不在 HTTP 响应里。`send` 的 `clientId` 必须处于已连接状态，未连接时返回 `code=1`（「clientId 未连接」），不会触发生成。

约束：`clientId` / `sessionId` 匹配 `[A-Za-z0-9_-]{1,64}`；`message` 非空且不超过 4000 字符；`sessionId` 为空时默认取 `clientId`。响应统一为 `Result`，`code=0` 成功，`code=1` 表示业务失败（重复发送、未连接、队列已满、参数不合法）。

### 接入前必看

| 事项 | 说明 |
|---|---|
| 404 | 先确认 Boot 2.3–2.6 用的是 **0.1.1+**；再确认 `nova.ai.enabled` 与 `nova.ai.endpoint.enabled` 都是 `true`；设置 `server.servlet.context-path` 时调用路径要带前缀 |
| Spring Boot 2.3–2.6 | 用 **0.1.1+**（走 `spring.factories`）；0.1.0 在这些版本下启动正常但端点全部 404（无报错） |
| Spring Boot 3.x | **不支持**：`javax.servlet` → `jakarta.servlet`，需另发适配版 |
| Web 栈 | 仅 Spring MVC；WebFlux 项目不适用 |
| 鉴权 | Starter 本身不带鉴权；引入 Spring Security 后端点受其过滤链保护，需按需放行。`EventSource` 不能自定义 Header，需用 Cookie 或网关兜住 |
| CSRF | 启用 Spring Security 时，`POST /send`、`/stop` 等需要 CSRF token 或仅对开发环境豁免；不要直接全局关闭 CSRF |
| 跨域 | 前后端不同源时，需给 `/api/ai/chat/**` 配 CORS；带 Cookie 时 `EventSource` 用 `withCredentials: true`，服务端不能返回 `Access-Control-Allow-Origin: *` |
| 多实例 | 默认内存会话，不跨实例共享；实现 `ChatSessionStore` 换 Redis / DB |
| 反向代理 | Nginx 需 `proxy_buffering off`，`proxy_read_timeout` 大于心跳间隔 |
| 线程池 | 队列满时 `send` 返回「服务繁忙」，按并发调 `worker-threads` / `queue-capacity` |
| 国内镜像 | 镜像同步 Central 有延迟，拉不到时可临时指定 `https://repo1.maven.org/maven2` |

### 配置项速查

以下配置均使用 `nova.ai` 前缀；`mock=false` 时，`base-url`、`api-key`、`model` 必填。

| 配置 | 默认值 | 说明 |
|---|---|---|
| `nova.ai.enabled` | `false` | 总开关；关闭时不装配核心 Bean |
| `nova.ai.endpoint.enabled` | `false` | 是否注册 `/api/ai/chat/*` |
| `nova.ai.mock` | `false` | 本地演示，不访问网络 |
| `nova.ai.mock-interval-millis` | `40` | Mock 逐字输出间隔（毫秒） |
| `nova.ai.base-url` | 空 | OpenAI 兼容服务根地址；可带 `/v1` |
| `nova.ai.api-key` | 空 | Bearer Key；建议用环境变量或密钥管理注入 |
| `nova.ai.model` | 空 | 模型名 |
| `nova.ai.system-prompt` | 空 | 可选系统提示词，会拼在历史消息前 |
| `nova.ai.max-turns` | `10` | 每个会话保留的历史轮数 |
| `nova.ai.ttl-minutes` | `120` | 会话空闲过期时间（分钟） |
| `nova.ai.max-sessions` | `1000` | 内存会话上限；仅内置内存存储生效 |
| `nova.ai.session-store` | `memory` | 内置只识别 `memory`；配成其他值时必须提供自定义 `ChatSessionStore` Bean，否则启动失败 |
| `nova.ai.worker-threads` | `4` | 生成线程数 |
| `nova.ai.queue-capacity` | `200` | 有界队列长度；满后返回「服务繁忙」 |
| `nova.ai.stop-mode` | `hard` | `hard` 尝试断开上游；`soft` 只丢弃迟到增量 |
| `nova.ai.sse-timeout-millis` | `0` | SSE 超时（毫秒）；`0` 表示不超时 |
| `nova.ai.heartbeat-millis` | `15000` | 心跳间隔（毫秒） |

`spring.mvc.async.request-timeout: -1` 不是 `nova.ai` 配置，但建议设置，避免容器层提前结束 SSE。

### 自定义接入（方式 B）

不想暴露 `/api/ai/chat/*` 时，把端点开关关掉，核心生命周期仍然可用：

```yaml
nova:
  ai:
    enabled: true
    endpoint:
      enabled: false
```

自己写 Controller，直接调用这些 Bean：

| 需求 | 调用 |
|---|---|
| 建立 SSE 连接 | `SseChatGateway.connect(clientId)` |
| 发送消息 | `ChatEngine.send(clientId, sessionId, message)` |
| 停止生成 | `ChatEngine.stop(sessionId)` |
| 查询历史 | `ChatEngine.history(sessionId)` |
| 清空会话 | `ChatEngine.clear(sessionId)` |
| 在线连接数 | `ChatEngine.onlineCount()` |

需要自己处理参数校验、鉴权、异常到 `Result` 的转换；默认端点 `NovaAiChatController` 已经实现了这些，可以直接参考。`SseChatGateway.connect` 返回 `SseEmitter`，自定义 Controller 方法需声明 `produces = MediaType.TEXT_EVENT_STREAM_VALUE`。已有模型客户端就实现 `LlmClient`，已有会话存储就实现 `ChatSessionStore`，已有推送通道就实现 `ChatGateway` 并加 `@Primary`（接口说明见 [nova-ai-core/README.md](nova-ai-core/README.md)）。

### 本地运行示例

以下命令是运行本仓库的示例工程，**不是接入你自己项目的步骤**；接入只需要上面的依赖 + 配置。

```bash
mvn test
mvn -DskipTests install
cd examples/spring-boot-demo
mvn spring-boot:run
```

打开 <http://localhost:8080/chat.html>（默认 mock 模式，不需要 API Key）。2.3.7 兼容示例见 [examples/README.md](examples/README.md)。

完整配置项见 [配置项速查](#配置项速查)。

---

## Documentation

- [nova-ai-core/README.md](nova-ai-core/README.md)：核心模块结构与设计。
- [nova-ai-spring-boot-starter/README.md](nova-ai-spring-boot-starter/README.md)：Starter 配置与端点。
- [examples/README.md](examples/README.md)：示例运行方式。

---

## Feedback wanted

如果你也在 JDK8 / Spring Boot 2.3–2.7 上做 AI 接入，想请教：

1. 你们现在 JDK / Spring Boot 版本？为什么没有升级？
2. 现在怎么接大模型：自研 HTTP、AI4J、Solon AI、公司网关，还是别的？
3. 最大的卡点是什么：升级、SSE、会话、鉴权、运维，还是成本？
4. 如果有一个只做 SSE 生命周期的 Starter，你会引入吗？需要什么条件？

---

## License

Apache-2.0。Copyright 2026 Everwynn。

- [LICENSE](LICENSE)：Apache-2.0 官方协议文本。
- [NOTICE](NOTICE)：版权声明。

import { existsSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { createApp } from "./app.js";
import { loadConfig } from "./config.js";

// 빌드 후: dist/server/index.js 옆의 dist/client. 개발 중(tsx)에는 없으므로 Vite가 화면을 맡는다.
const built = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../client");
const clientDir = existsSync(path.join(built, "index.html")) ? built : null;

let config;
try {
  config = loadConfig(process.env, clientDir);
} catch (error) {
  console.error(error instanceof Error ? error.message : error);
  process.exit(1);
}

createApp(config).listen(config.port, () => {
  console.log(`MCBOT 관리 홈페이지: ${config.publicUrl} (포트 ${config.port})`);
  console.log(`Discord Redirects 에 등록할 주소: ${config.publicUrl}/auth/callback`);
  if (!clientDir) console.log("빌드된 화면이 없어 API만 제공합니다. (개발 중에는 npm run dev)");
});

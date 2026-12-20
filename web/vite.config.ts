import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";

// 개발 중에는 Vite(5173)가 화면을, 웹 서버(8080)가 /api 와 /auth 를 맡는다.
const server = process.env.DEV_SERVER_URL ?? "http://localhost:8080";

export default defineConfig({
  plugins: [react()],
  build: { outDir: "dist/client", emptyOutDir: true },
  server: {
    port: 5173,
    proxy: { "/api": server, "/auth": server },
  },
});

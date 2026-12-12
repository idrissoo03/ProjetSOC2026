import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

// En développement, /api est relayé vers la Gateway publiée en local.
// Le port vient de deploy/.env (GATEWAY_PORT), 8080 par défaut.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '../deploy', '');
  const port = env.GATEWAY_PORT || '8080';
  return {
    plugins: [react()],
    server: {
      port: 5173,   // 3000 est pris par le conteneur web de Docker
      proxy: {
        '/api': { target: `http://localhost:${port}`, changeOrigin: true },
      },
    },
    test: {
      environment: 'jsdom',
      setupFiles: ['./src/test-setup.js'],
    },
  };
});

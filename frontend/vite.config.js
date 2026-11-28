import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const apiTarget = env.VITE_API_BASE_URL || 'https://scholarsphere.duckdns.org';

  return {
    base: '/',
    plugins: [react()],
    server: {
      port: 5173,
      open: false,
      // Proxy API requests to Spring Cloud Gateway / Nginx HTTPS endpoint
      proxy: {
        '/api': {
          target: apiTarget,
          changeOrigin: true,
          secure: true,
        },
        '/content': {
          target: apiTarget,
          changeOrigin: true,
          secure: true,
        },
        '/access': {
          target: apiTarget,
          changeOrigin: true,
          secure: true,
        },
        '/usage': {
          target: apiTarget,
          changeOrigin: true,
          secure: true,
        },
      },
    },
  };
});

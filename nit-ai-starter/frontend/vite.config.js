import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const apiProxy = {
  '/api/v1': {
    target: 'http://127.0.0.1:5000',
    changeOrigin: true,
    secure: false,
    configure: (proxy) => {
      proxy.on('proxyReq', (proxyReq) => {
        proxyReq.setHeader('origin', 'http://127.0.0.1:3000');
      });
      proxy.on('error', () => {});
    }
  }
};

export default defineConfig({
  plugins: [react()],
  build: {
    sourcemap: false,
    minify: true
  },
  server: {
    port: 3000,
    host: '0.0.0.0',
    allowedHosts: true,
    proxy: apiProxy
  },
  preview: {
    port: 3000,
    host: '0.0.0.0',
    allowedHosts: true,
    proxy: apiProxy
  }
});

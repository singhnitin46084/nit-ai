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

const basePath = process.env.VITE_BASE_PATH || '/';
const publicAppUrl = (process.env.VITE_PUBLIC_APP_URL || '').replace(/\/+$/, '');

function publicMetaPlugin() {
  return {
    name: 'nit-ai-public-meta',
    transformIndexHtml(html) {
      let updated = html;
      if (basePath !== '/') {
        const normalizedBase = basePath.endsWith('/') ? basePath : `${basePath}/`;
        updated = updated.replaceAll(
          /(href=")\/(manifest\.webmanifest|favicon\.svg|favicon-32\.png|icon-192\.png|apple-touch-icon\.png)"/g,
          `$1${normalizedBase}$2"`
        );
      }
      if (publicAppUrl) {
        updated = updated
          .replaceAll(/content="([^"]*\/)?og-preview\.png"/g, `content="${publicAppUrl}/og-preview.png"`)
          .replace(
            '<meta property="og:type" content="website" />',
            `<meta property="og:type" content="website" />\n    <meta property="og:url" content="${publicAppUrl}/" />`
          );
      }
      return updated;
    }
  };
}

export default defineConfig({
  base: basePath,
  plugins: [react(), publicMetaPlugin()],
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

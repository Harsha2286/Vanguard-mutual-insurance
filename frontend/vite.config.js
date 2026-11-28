import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/auth': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/policies': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/claims': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/settlements': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
      '/gateway': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
});

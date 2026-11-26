import { defineConfig } from 'vite';

export default defineConfig({
  build: {
    // MapLibre GL JS ships as a single ~1.1 MB ESM distribution. Keep the
    // application code in separately cacheable chunks and set the warning
    // threshold just above that unavoidable upstream engine bundle.
    chunkSizeWarningLimit: 1200,
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: [
            {
              name: 'maplibre-engine',
              test: /node_modules[\\/]maplibre-gl[\\/]/,
              priority: 10,
            },
            {
              name: 'vendor',
              test: /node_modules[\\/]/,
              maxSize: 350 * 1024,
              priority: 1,
            },
          ],
        },
      },
    },
  },
  server: {
    host: '127.0.0.1',
    port: 5173,
    strictPort: true,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:7070',
        changeOrigin: true,
      },
    },
  },
});

import importMetaEnv from '@import-meta-env/unplugin';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vitest/config';
import { loadEnv } from 'vite';
import { visualizer } from 'rollup-plugin-visualizer';

export default ({ mode }) => {
  const env = loadEnv(mode, process.cwd());
  // https://vitejs.dev/config/
  return defineConfig({
    server: {
      host: 'local.radar-dev.orbit.corp.entsec.com',
      port: 9090,
      open: env.VITE_ROUTE_BASE || true,
    },
    plugins: [
      react(),
      visualizer(),
      mode === 'production'
        ? importMetaEnv.vite({
            env: '.env',
            example: '.env',
            transformMode: 'runtime',
          })
        : undefined,
    ],
    test: {
      environment: 'jsdom',
      reporters: ['default', 'junit'],
      outputFile: {
        junit: 'coverage/unit-test-results.xml',
      },
      coverage: {
        provider: 'istanbul',
      },
      setupFiles: 'src/test/setup.ts',
    },
    build: {
      rollupOptions: {
        output: {
          manualChunks: id => {
            if (id.indexOf('highcharts') !== -1) {
              return 'highcharts';
            } else if (id.indexOf('node_modules') !== -1) {
              return 'vendor';
            } else {
              return 'default';
            }
          },
        },
      },
    },
    css: {
      preprocessorOptions: {
        scss: {
          api: 'modern-compiler',
          silenceDeprecations: ['color-functions', 'global-builtin', 'import', 'mixed-decls'],
        },
      },
    },
  });
};

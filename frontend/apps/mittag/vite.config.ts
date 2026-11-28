import path from 'node:path';

import tailwindcss from '@tailwindcss/vite';
import { tanstackRouter } from '@tanstack/router-plugin/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

export default defineConfig({
    plugins: [tanstackRouter({ target: 'react', autoCodeSplitting: true }), react(), tailwindcss()],
    resolve: {
        alias: {
            '@': path.resolve(import.meta.dirname, './src'),
        },
        dedupe: ['react', 'react-dom'],
    },
    server: {
        port: 3001,
        // Dev is same-origin like production: /api goes to the mittag backend on 8081.
        proxy: {
            '/api': 'http://localhost:8081',
        },
    },
});

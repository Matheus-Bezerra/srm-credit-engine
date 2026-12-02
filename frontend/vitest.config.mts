import { fileURLToPath } from 'node:url';

import { defineConfig } from 'vitest/config';

// Testes de unidade das funções puras (formatação, tratamento de erro). Rodam em Node: sem DOM, sem browser.
export default defineConfig({
  resolve: {
    alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) },
  },
  test: {
    include: ['src/**/*.test.ts'],
  },
});

import type { NextConfig } from 'next';

const nextConfig: NextConfig = {
  // Gera um server.js com só o que roda em produção: a imagem Docker não precisa de node_modules.
  output: 'standalone',
  turbopack: {
    rules: {
      '*.css': {
        loaders: ['@tailwindcss/turbopack'],
        as: '*.css',
      },
    },
  },
};

export default nextConfig;

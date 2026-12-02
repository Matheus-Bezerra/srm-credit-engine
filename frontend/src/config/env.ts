import { z } from '@/lib/zod';

const envSchema = z.object({
  NEXT_PUBLIC_API_URL: z.url(),
});

// O Next só embute no bundle as variáveis NEXT_PUBLIC_ lidas pelo nome literal; por isso o objeto é montado à mão.
// Falha no build (e não na primeira chamada) se a URL faltar ou vier malformada.
export const env = envSchema.parse({
  NEXT_PUBLIC_API_URL: process.env.NEXT_PUBLIC_API_URL,
});

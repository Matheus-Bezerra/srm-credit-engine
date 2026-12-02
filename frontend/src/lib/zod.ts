import { z } from 'zod';

// Mensagens padrão do zod em português; os schemas só sobrescrevem quando a regra pede texto próprio.
z.config(z.locales.ptBR());

export { z };

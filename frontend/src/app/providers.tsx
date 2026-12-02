'use client';

import { QueryClientProvider } from '@tanstack/react-query';
import { NuqsAdapter } from 'nuqs/adapters/next/app';
import { useState } from 'react';

import { Toaster } from '@/components/ui/sonner';
import { TooltipProvider } from '@/components/ui/tooltip';
import { makeQueryClient } from '@/lib/react-query';

export function Providers({ children }: { children: React.ReactNode }) {
  // Um QueryClient por montagem no browser; criado no módulo, seria compartilhado entre requisições no servidor.
  const [queryClient] = useState(makeQueryClient);

  return (
    <QueryClientProvider client={queryClient}>
      <NuqsAdapter>
        <TooltipProvider>
          {children}

          <Toaster position="top-right" theme="light" richColors />
        </TooltipProvider>
      </NuqsAdapter>
    </QueryClientProvider>
  );
}

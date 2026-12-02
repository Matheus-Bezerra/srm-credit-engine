'use client';

import { usePathname } from 'next/navigation';

import { Separator } from '@/components/ui/separator';
import { SidebarTrigger } from '@/components/ui/sidebar';
import { NAV_ITEMS } from '@/constants/nav';

export function AppHeader() {
  const pathname = usePathname();
  const current = NAV_ITEMS.find((item) => item.href === pathname);

  return (
    <header className="flex h-12 shrink-0 items-center gap-2 border-b px-4">
      <SidebarTrigger className="-ml-1" />
      <Separator orientation="vertical" className="mr-1 data-[orientation=vertical]:h-4" />
      {current && (
        <div className="flex items-baseline gap-3">
          <h1 className="text-sm font-semibold">{current.title}</h1>
          <p className="hidden text-xs text-muted-foreground sm:block">{current.description}</p>
        </div>
      )}
    </header>
  );
}

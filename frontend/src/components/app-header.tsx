'use client';

import { HugeiconsIcon } from '@hugeicons/react';
import { usePathname } from 'next/navigation';

import { Separator } from '@/components/ui/separator';
import { SidebarTrigger } from '@/components/ui/sidebar';
import { NAV_ITEMS } from '@/constants/nav';

export function AppHeader() {
  const pathname = usePathname();
  const current = NAV_ITEMS.find((item) => item.href === pathname);

  return (
    <header className="flex h-14 shrink-0 items-center gap-3 border-b px-4">
      <SidebarTrigger className="-ml-1" />
      <Separator orientation="vertical" className="data-vertical:h-5 data-vertical:self-center" />
      {current && (
        <div className="flex items-center gap-2.5">
          <HugeiconsIcon icon={current.icon} strokeWidth={1.75} className="size-5 text-muted-foreground" />
          <h1 className="text-xl font-semibold tracking-tight">{current.title}</h1>
          <p className="hidden text-sm text-muted-foreground sm:block">{current.description}</p>
        </div>
      )}
    </header>
  );
}

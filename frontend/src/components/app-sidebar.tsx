'use client';

import { MoneyExchange01Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import Link from 'next/link';
import { usePathname } from 'next/navigation';

import {
  Sidebar,
  SidebarContent,
  SidebarGroup,
  SidebarGroupContent,
  SidebarHeader,
  SidebarMenu,
  SidebarMenuButton,
  SidebarMenuItem,
  useSidebar,
} from '@/components/ui/sidebar';
import { NAV_ITEMS } from '@/constants/nav';

export function AppSidebar() {
  const pathname = usePathname();
  const { isMobile, setOpenMobile } = useSidebar();

  return (
    <Sidebar collapsible="icon">
      <SidebarHeader className="h-14 flex-row items-center gap-2.5 border-b px-3 group-data-[collapsible=icon]:px-2">
        <span className="flex size-8 shrink-0 items-center justify-center rounded-lg bg-primary text-primary-foreground">
          <HugeiconsIcon icon={MoneyExchange01Icon} strokeWidth={1.75} className="size-[18px]" />
        </span>
        <div className="grid leading-tight group-data-[collapsible=icon]:hidden">
          <span className="truncate text-sm font-semibold tracking-tight">SRM Credit Engine</span>
          <span className="truncate text-xs text-muted-foreground">Mesa de recebíveis</span>
        </div>
      </SidebarHeader>
      <SidebarContent>
        <SidebarGroup>
          <SidebarGroupContent>
            <SidebarMenu>
              {NAV_ITEMS.map((item) => (
                <SidebarMenuItem key={item.href}>
                  <SidebarMenuButton
                    asChild
                    isActive={pathname === item.href}
                    tooltip={item.title}
                    className="h-9"
                  >
                    {/* No mobile o menu é uma gaveta modal: sem fechar, ela trava a rolagem da página. */}
                    <Link href={item.href} onClick={() => isMobile && setOpenMobile(false)}>
                      <HugeiconsIcon icon={item.icon} strokeWidth={1.75} />
                      <span>{item.title}</span>
                    </Link>
                  </SidebarMenuButton>
                </SidebarMenuItem>
              ))}
            </SidebarMenu>
          </SidebarGroupContent>
        </SidebarGroup>
      </SidebarContent>
    </Sidebar>
  );
}

import { Alert02Icon, CheckmarkCircle02Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon, type IconSvgElement } from '@hugeicons/react';

import { cn } from '@/lib/utils';

type NoticeTone = 'error' | 'success';

const TONES: Record<
  NoticeTone,
  { icon: IconSvgElement; box: string; iconColor: string; role: 'alert' | 'status' }
> = {
  error: {
    icon: Alert02Icon,
    box: 'border-destructive/25 bg-destructive/5',
    iconColor: 'text-destructive',
    role: 'alert',
  },
  success: {
    icon: CheckmarkCircle02Icon,
    box: 'border-primary/25 bg-primary/5',
    iconColor: 'text-primary',
    role: 'status',
  },
};

type NoticeProps = {
  tone: NoticeTone;
  title: string;
  children?: React.ReactNode;
  className?: string;
};

/** Aviso inline com ícone: erro da API ou retorno de sucesso. Usado no painel e no extrato. */
export function Notice({ tone, title, children, className }: NoticeProps) {
  const { icon, box, iconColor, role } = TONES[tone];

  return (
    <div role={role} className={cn('flex gap-3 rounded-lg border p-3.5 text-sm', box, className)}>
      <HugeiconsIcon icon={icon} strokeWidth={1.75} className={cn('mt-px size-5 shrink-0', iconColor)} />
      <div className="min-w-0 space-y-1">
        <p className="font-medium">{title}</p>
        {children && <div className="text-muted-foreground">{children}</div>}
      </div>
    </div>
  );
}

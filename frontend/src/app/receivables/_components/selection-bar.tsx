'use client';

import { ArrowRight01Icon, Cancel01Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import { useEffect } from 'react';

import { Button } from '@/components/ui/button';
import { useSidebar } from '@/components/ui/sidebar';
import { MAX_BATCH_ITEMS } from '@/constants/receivables';
import { cn } from '@/lib/utils';

type SelectionBarProps = {
  size: number;
  full: boolean;
  active: boolean;
  onClear: () => void;
  onSettle: () => void;
};

export function SelectionBar({ size, full, active, onClear, onSettle }: SelectionBarProps) {
  const { state, isMobile } = useSidebar();
  const visible = size > 0;

  useEffect(() => {
    if (!visible || !active) return;
    const onKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') onClear();
    };
    document.addEventListener('keydown', onKeyDown);
    return () => document.removeEventListener('keydown', onKeyDown);
  }, [visible, active, onClear]);

  if (!visible) return null;

  return (
    <div
      className={cn(
        'pointer-events-none fixed inset-x-0 bottom-6 z-40 flex justify-center px-4 transition-[padding] duration-200 ease-linear',
        !isMobile && (state === 'expanded' ? 'md:pl-(--sidebar-width)' : 'md:pl-(--sidebar-width-icon)'),
      )}
    >
      <div
        role="region"
        aria-label="Ações em lote"
        className="pointer-events-auto flex animate-in items-center gap-3 rounded-xl border bg-background py-2 pr-2 pl-4 shadow-lg duration-200 fade-in slide-in-from-bottom-4"
      >
        <p className="text-sm whitespace-nowrap tabular-nums" aria-live="polite">
          <span className="font-medium">{size}</span> {size === 1 ? 'selecionado' : 'selecionados'}
          {full && (
            <span className="hidden text-muted-foreground sm:inline">
              {' '}
              · limite de {MAX_BATCH_ITEMS} por lote
            </span>
          )}
        </p>
        <div className="flex gap-2">
          <Button variant="ghost" size="sm" aria-label="Limpar seleção" onClick={onClear}>
            <HugeiconsIcon icon={Cancel01Icon} strokeWidth={1.75} data-icon="inline-start" />
            <span className="hidden sm:inline">Limpar</span>
          </Button>
          <Button size="sm" onClick={onSettle}>
            Liquidar {size}
            <HugeiconsIcon icon={ArrowRight01Icon} strokeWidth={1.75} data-icon="inline-end" />
          </Button>
        </div>
      </div>
    </div>
  );
}

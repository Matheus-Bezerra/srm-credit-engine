import { Add01Icon, FileSearchIcon, Invoice01Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import Link from 'next/link';

import { Button } from '@/components/ui/button';

export function EmptyStatement({ filtered }: { filtered: boolean }) {
  return (
    <div className="flex flex-col items-center gap-3 px-4 py-14 text-center">
      <span className="flex size-10 items-center justify-center rounded-full bg-muted text-muted-foreground">
        <HugeiconsIcon
          icon={filtered ? FileSearchIcon : Invoice01Icon}
          strokeWidth={1.75}
          className="size-5"
        />
      </span>
      <div className="space-y-1">
        <p className="text-sm font-medium">
          {filtered ? 'Nenhuma liquidação com estes filtros' : 'Nenhuma liquidação ainda'}
        </p>
        <p className="max-w-72 text-sm text-pretty text-muted-foreground">
          {filtered
            ? 'Amplie o período ou limpe os filtros para ver mais resultados.'
            : 'As liquidações feitas no Painel aparecem aqui.'}
        </p>
      </div>
      {!filtered && (
        <Button variant="outline" size="sm" asChild className="mt-1">
          <Link href="/">
            <HugeiconsIcon icon={Add01Icon} strokeWidth={1.75} data-icon="inline-start" />
            Nova operação
          </Link>
        </Button>
      )}
    </div>
  );
}

import { ArrowLeft01Icon, ArrowRight01Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';

import { Button } from '@/components/ui/button';

type PaginationProps = {
  page: number;
  totalPages: number;
  totalElements: number;
  /** Singular e plural do que está sendo paginado, ex.: ['liquidação', 'liquidações']. */
  itemLabel: readonly [string, string];
  disabled: boolean;
  onPageChange: (page: number) => void;
};

export function Pagination({
  page,
  totalPages,
  totalElements,
  itemLabel,
  disabled,
  onPageChange,
}: PaginationProps) {
  return (
    <div className="flex items-center justify-between gap-4 border-t px-4 py-3 text-sm">
      <p className="text-muted-foreground tabular-nums">
        {totalElements} {totalElements === 1 ? itemLabel[0] : itemLabel[1]} · página {page} de {totalPages}
      </p>
      <div className="flex gap-2">
        <Button
          variant="outline"
          size="sm"
          disabled={disabled || page <= 1}
          onClick={() => onPageChange(page - 1)}
        >
          <HugeiconsIcon icon={ArrowLeft01Icon} strokeWidth={1.75} data-icon="inline-start" />
          Anterior
        </Button>
        <Button
          variant="outline"
          size="sm"
          disabled={disabled || page >= totalPages}
          onClick={() => onPageChange(page + 1)}
        >
          Próxima
          <HugeiconsIcon icon={ArrowRight01Icon} strokeWidth={1.75} data-icon="inline-end" />
        </Button>
      </div>
    </div>
  );
}

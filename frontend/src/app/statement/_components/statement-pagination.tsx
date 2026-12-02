import { Button } from '@/components/ui/button';

type StatementPaginationProps = {
  /** Começa em 1, como aparece na URL e na tela. */
  page: number;
  totalPages: number;
  totalElements: number;
  disabled: boolean;
  onPageChange: (page: number) => void;
};

export function StatementPagination({
  page,
  totalPages,
  totalElements,
  disabled,
  onPageChange,
}: StatementPaginationProps) {
  return (
    <div className="flex items-center justify-between gap-4 text-sm">
      <p className="text-muted-foreground tabular-nums">
        {totalElements} {totalElements === 1 ? 'liquidação' : 'liquidações'} · página {page} de {totalPages}
      </p>
      <div className="flex gap-2">
        <Button variant="outline" disabled={disabled || page <= 1} onClick={() => onPageChange(page - 1)}>
          Anterior
        </Button>
        <Button
          variant="outline"
          disabled={disabled || page >= totalPages}
          onClick={() => onPageChange(page + 1)}
        >
          Próxima
        </Button>
      </div>
    </div>
  );
}

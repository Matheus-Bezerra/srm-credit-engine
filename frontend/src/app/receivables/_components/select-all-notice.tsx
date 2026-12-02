import { Button } from '@/components/ui/button';
import { MAX_BATCH_ITEMS } from '@/constants/receivables';

type SelectAllNoticeProps = {
  pageSize: number;
  selectedCount: number;
  totalElements: number;
  loading: boolean;
  onSelectAll: () => void;
  onClear: () => void;
};

/**
 * Aparece quando a página inteira está marcada e há mais pendentes do que a página. Oferece ir além da página, até o
 * teto do lote: com mais de 100 pendentes, só os 100 mais recentes cabem num lote.
 */
export function SelectAllNotice({
  pageSize,
  selectedCount,
  totalElements,
  loading,
  onSelectAll,
  onClear,
}: SelectAllNoticeProps) {
  const reachable = Math.min(totalElements, MAX_BATCH_ITEMS);
  const reachedAll = selectedCount >= reachable;

  return (
    <div className="flex flex-wrap items-center justify-center gap-x-2 gap-y-1 border-b bg-muted/40 px-4 py-2.5 text-sm">
      {reachedAll ? (
        <>
          <span className="tabular-nums">
            {totalElements > MAX_BATCH_ITEMS
              ? `${selectedCount} selecionados: o limite de ${MAX_BATCH_ITEMS} por lote.`
              : `Todos os ${totalElements} pendentes estão selecionados.`}
          </span>
          <Button variant="link" size="sm" className="h-auto p-0" onClick={onClear}>
            Limpar seleção
          </Button>
        </>
      ) : (
        <>
          <span className="tabular-nums">Os {pageSize} desta página estão selecionados.</span>
          <Button variant="link" size="sm" className="h-auto p-0" disabled={loading} onClick={onSelectAll}>
            {loading
              ? 'Selecionando…'
              : totalElements > MAX_BATCH_ITEMS
                ? `Selecionar os ${MAX_BATCH_ITEMS} mais recentes (limite do lote)`
                : `Selecionar todos os ${totalElements} pendentes`}
          </Button>
        </>
      )}
    </div>
  );
}

import { useCallback, useState } from 'react';
import { toast } from 'sonner';

import { MAX_BATCH_ITEMS } from '@/constants/receivables';
import { useLoadReceivables } from '@/http/hooks/receivables/use-fetch-receivables';
import type { Receivable } from '@/http/types/receivables/register-receivable';
import { errorHandler } from '@/utils/error-handler';

/*
 * Seleção de pendentes para o lote. Guarda o recebível inteiro, e não só o id, porque a seleção sobrevive à troca
 * de página e a gaveta do lote precisa mostrar itens que já não estão na tela. Nunca passa de MAX_BATCH_ITEMS: a API
 * recusaria o lote inteiro com 400.
 */
export function usePendingSelection() {
  const [selected, setSelected] = useState<ReadonlyMap<string, Receivable>>(new Map());
  const [loadingAll, setLoadingAll] = useState(false);
  const loadReceivables = useLoadReceivables();
  const clear = useCallback(() => setSelected(new Map()), []);

  function add(receivables: Receivable[]) {
    setSelected((prev) => {
      const next = new Map(prev);
      for (const receivable of receivables) {
        if (next.size >= MAX_BATCH_ITEMS) break;
        next.set(receivable.id, receivable);
      }
      return next;
    });
  }

  function remove(receivables: Receivable[]) {
    setSelected((prev) => {
      const next = new Map(prev);
      for (const receivable of receivables) next.delete(receivable.id);
      return next;
    });
  }

  /** Os pendentes mais recentes até o teto do lote: é a primeira página da API com o tamanho máximo. */
  async function selectAllPending() {
    setLoadingAll(true);
    try {
      const page = await loadReceivables({ status: 'PENDING', page: 0, size: MAX_BATCH_ITEMS });
      add(page.content);
    } catch (error) {
      const info = errorHandler(error);
      toast.error(info.title, { description: info.description });
    } finally {
      setLoadingAll(false);
    }
  }

  return {
    items: [...selected.values()],
    size: selected.size,
    full: selected.size >= MAX_BATCH_ITEMS,
    isSelected: (id: string) => selected.has(id),
    add,
    remove,
    clear,
    selectAllPending,
    loadingAll,
  };
}

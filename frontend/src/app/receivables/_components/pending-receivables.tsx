'use client';

import { Add01Icon, CheckmarkCircle02Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import Link from 'next/link';
import { useState } from 'react';

import { Notice } from '@/components/notice';
import { Pagination } from '@/components/pagination';
import { Button } from '@/components/ui/button';
import { usePendingReceivables } from '@/hooks/use-pending-receivables';
import { usePendingSelection } from '@/hooks/use-pending-selection';
import { useFetchAssignors } from '@/http/hooks/assignors/use-fetch-assignors';
import type { Receivable } from '@/http/types/receivables/register-receivable';
import { cn } from '@/lib/utils';
import { errorHandler } from '@/utils/error-handler';

import { BatchSettleSheet } from './batch-settle-sheet';
import { PendingTable } from './pending-table';
import { SelectAllNotice } from './select-all-notice';
import { SelectionBar } from './selection-bar';
import { SettleSheet } from './settle-sheet';

/**
 * Recebíveis cadastrados e ainda não liquidados. Também é a saída para um pendente órfão: se a resposta do
 * cadastro se perdeu no painel, o título aparece aqui e é liquidado sem cadastrar outro.
 */
export function PendingReceivables() {
  const { query, page, setPage } = usePendingReceivables();
  const assignors = useFetchAssignors();
  const [selected, setSelected] = useState<Receivable | null>(null);
  const selection = usePendingSelection();
  const [batchOpen, setBatchOpen] = useState(false);

  const assignorNames = new Map(assignors.data?.map((assignor) => [assignor.id, assignor.name]));
  const data = query.data;
  const error = query.isError ? errorHandler(query.error) : null;
  const pageItems = data?.content ?? [];
  const pageAllSelected =
    pageItems.length > 0 && pageItems.every((receivable) => selection.isSelected(receivable.id));
  const showSelectAll = data !== undefined && pageAllSelected && data.totalElements > pageItems.length;

  return (
    <div className={cn('space-y-4', selection.size > 0 && 'pb-20')}>
      {error ? (
        <Notice tone="error" title={error.title}>
          {error.description}
        </Notice>
      ) : (
        <div className="overflow-hidden rounded-xl border bg-card">
          {data && data.totalElements === 0 ? (
            <EmptyPending />
          ) : (
            <>
              {showSelectAll && (
                <SelectAllNotice
                  pageSize={pageItems.length}
                  selectedCount={selection.size}
                  totalElements={data.totalElements}
                  loading={selection.loadingAll}
                  onSelectAll={selection.selectAllPending}
                  onClear={selection.clear}
                />
              )}
              <PendingTable
                receivables={pageItems}
                assignorNames={assignorNames}
                loading={query.isPending}
                stale={query.isPlaceholderData}
                onSettle={setSelected}
                isSelected={selection.isSelected}
                selectionFull={selection.full}
                onToggle={(receivable, checked) =>
                  checked ? selection.add([receivable]) : selection.remove([receivable])
                }
                onTogglePage={(checked) => (checked ? selection.add(pageItems) : selection.remove(pageItems))}
              />
              {data && (
                <Pagination
                  page={page}
                  totalPages={data.totalPages}
                  totalElements={data.totalElements}
                  itemLabel={['recebível pendente', 'recebíveis pendentes']}
                  disabled={query.isFetching}
                  onPageChange={setPage}
                />
              )}
            </>
          )}
        </div>
      )}

      <SettleSheet
        receivable={selected}
        assignorName={selected ? assignorNames.get(selected.assignorId) : undefined}
        onOpenChange={(open) => !open && setSelected(null)}
      />

      <BatchSettleSheet
        open={batchOpen}
        receivables={selection.items}
        assignorNames={assignorNames}
        onOpenChange={setBatchOpen}
        onFinished={selection.clear}
      />

      <SelectionBar
        size={selection.size}
        full={selection.full}
        active={!batchOpen && selected === null}
        onClear={selection.clear}
        onSettle={() => setBatchOpen(true)}
      />
    </div>
  );
}

function EmptyPending() {
  return (
    <div className="flex flex-col items-center gap-3 px-4 py-14 text-center">
      <span className="flex size-10 items-center justify-center rounded-full bg-muted text-muted-foreground">
        <HugeiconsIcon icon={CheckmarkCircle02Icon} strokeWidth={1.75} className="size-5" />
      </span>
      <div className="space-y-1">
        <p className="text-sm font-medium">Nenhum recebível pendente</p>
        <p className="max-w-72 text-sm text-pretty text-muted-foreground">
          Todo recebível cadastrado já foi liquidado.
        </p>
      </div>
      <Button variant="outline" size="sm" asChild className="mt-1">
        <Link href="/">
          <HugeiconsIcon icon={Add01Icon} strokeWidth={1.75} data-icon="inline-start" />
          Nova operação
        </Link>
      </Button>
    </div>
  );
}

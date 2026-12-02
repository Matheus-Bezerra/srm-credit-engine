'use client';

import { Add01Icon, CheckmarkCircle02Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import Link from 'next/link';
import { useState } from 'react';

import { Notice } from '@/components/notice';
import { Pagination } from '@/components/pagination';
import { Button } from '@/components/ui/button';
import { usePendingReceivables } from '@/hooks/use-pending-receivables';
import { useFetchAssignors } from '@/http/hooks/assignors/use-fetch-assignors';
import type { Receivable } from '@/http/types/receivables/register-receivable';
import { errorHandler } from '@/utils/error-handler';

import { PendingTable } from './pending-table';
import { SettleSheet } from './settle-sheet';

/**
 * Recebíveis cadastrados e ainda não liquidados. Também é a saída para um pendente órfão: se a resposta do
 * cadastro se perdeu no painel, o título aparece aqui e é liquidado sem cadastrar outro.
 */
export function PendingReceivables() {
  const { query, page, setPage } = usePendingReceivables();
  const assignors = useFetchAssignors();
  const [selected, setSelected] = useState<Receivable | null>(null);

  const assignorNames = new Map(assignors.data?.map((assignor) => [assignor.id, assignor.name]));
  const data = query.data;
  const error = query.isError ? errorHandler(query.error) : null;

  return (
    <div className="space-y-4">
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
              <PendingTable
                receivables={data?.content ?? []}
                assignorNames={assignorNames}
                loading={query.isPending}
                stale={query.isPlaceholderData}
                onSettle={setSelected}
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

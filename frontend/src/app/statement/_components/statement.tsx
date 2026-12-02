'use client';

import { Notice } from '@/components/notice';
import { Pagination } from '@/components/pagination';
import { useStatementFilters } from '@/hooks/use-statement-filters';
import { useFetchAssignors } from '@/http/hooks/assignors/use-fetch-assignors';
import { useFetchStatement } from '@/http/hooks/settlements/use-fetch-statement';
import { errorHandler } from '@/utils/error-handler';

import { EmptyStatement } from './empty-statement';
import { SettlementSheet } from './settlement-sheet';
import { StatementFilters } from './statement-filters';
import { StatementTable } from './statement-table';

export function Statement() {
  const { filters, params, applyFilters, setPage, clearFilters, hasFilters, selectSettlement } =
    useStatementFilters();
  const applied = {
    from: filters.from,
    to: filters.to,
    assignorId: filters.assignorId,
    currency: filters.currency,
  };
  const statement = useFetchStatement(params);
  const assignors = useFetchAssignors();

  const assignorNames = new Map(assignors.data?.map((assignor) => [assignor.id, assignor.name]));
  const page = statement.data;
  
  const selected = page?.content.find((settlement) => settlement.id === filters.settlement) ?? null;
  const error = statement.isError ? errorHandler(statement.error) : null;

  const errorMessage = error && (Object.values(error.fieldErrors).flat().join(' ') || error.description);

  return (
    <div className="space-y-4">
      <StatementFilters
        key={Object.values(applied).join('|')}
        applied={applied}
        assignors={assignors.data}
        onApply={applyFilters}
        onClear={clearFilters}
      />

      {error ? (
        <Notice tone="error" title={error.title}>
          {errorMessage}
        </Notice>
      ) : (
        <div className="overflow-hidden rounded-xl border bg-card">
          {page && page.totalElements === 0 ? (
            <EmptyStatement filtered={hasFilters} />
          ) : (
            <>
              <StatementTable
                settlements={page?.content ?? []}
                assignorNames={assignorNames}
                loading={statement.isPending}
                stale={statement.isPlaceholderData}
                onSelect={(settlement) => selectSettlement(settlement.id)}
              />
              {page && (
                <Pagination
                  page={params.page + 1}
                  totalPages={page.totalPages}
                  totalElements={page.totalElements}
                  itemLabel={['liquidação', 'liquidações']}
                  disabled={statement.isFetching}
                  onPageChange={setPage}
                />
              )}
            </>
          )}
        </div>
      )}
      <SettlementSheet
        settlement={selected}
        assignorName={selected ? assignorNames.get(selected.assignorId) : undefined}
        onClose={() => selectSettlement(null)}
      />
    </div>
  );
}

'use client';

import { useStatementFilters } from '@/hooks/use-statement-filters';
import { useFetchAssignors } from '@/http/hooks/assignors/use-fetch-assignors';
import { useFetchStatement } from '@/http/hooks/settlements/use-fetch-statement';
import { errorHandler } from '@/utils/error-handler';

import { StatementFilters } from './statement-filters';
import { StatementPagination } from './statement-pagination';
import { StatementTable } from './statement-table';

export function Statement() {
  const { filters, params, applyFilters, setPage, clearFilters, hasFilters } = useStatementFilters();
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
        <div role="alert" className="border-l-2 border-destructive py-1 pl-3 text-sm">
          <p className="font-medium text-destructive">{error.title}</p>
          <p className="text-muted-foreground">{errorMessage}</p>
        </div>
      ) : page && page.totalElements === 0 ? (
        <p className="py-10 text-center text-sm text-muted-foreground">
          {hasFilters
            ? 'Nenhuma liquidação encontrada com estes filtros.'
            : 'Nenhuma liquidação registrada ainda. Liquide um recebível no Painel.'}
        </p>
      ) : (
        <>
          <StatementTable
            settlements={page?.content ?? []}
            assignorNames={assignorNames}
            loading={statement.isPending}
            stale={statement.isPlaceholderData}
          />
          {page && (
            <StatementPagination
              page={params.page + 1}
              totalPages={page.totalPages}
              totalElements={page.totalElements}
              disabled={statement.isFetching}
              onPageChange={setPage}
            />
          )}
        </>
      )}
    </div>
  );
}

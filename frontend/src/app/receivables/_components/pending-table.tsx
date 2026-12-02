import { ArrowRight01Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';

import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
import { Checkbox } from '@/components/ui/checkbox';
import { Skeleton } from '@/components/ui/skeleton';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { RECEIVABLE_TYPE_LABELS } from '@/constants/receivables';
import type { Receivable } from '@/http/types/receivables/register-receivable';
import { cn } from '@/lib/utils';
import { formatDate, formatDateTime, formatMoney } from '@/utils/format';

type PendingTableProps = {
  receivables: Receivable[];
  assignorNames: Map<string, string>;
  loading: boolean;
  stale: boolean;
  onSettle: (receivable: Receivable) => void;
  isSelected: (id: string) => boolean;
  selectionFull: boolean;
  onToggle: (receivable: Receivable, checked: boolean) => void;
  onTogglePage: (checked: boolean) => void;
};

const COLUMNS = 7;
const SKELETON_ROWS = 6;
const EDGE_PADDING = '[&>*:first-child]:pl-4 [&>*:last-child]:pr-4';

export function PendingTable({
  receivables,
  assignorNames,
  loading,
  stale,
  onSettle,
  isSelected,
  selectionFull,
  onToggle,
  onTogglePage,
}: PendingTableProps) {
  const selectedOnPage = receivables.filter((receivable) => isSelected(receivable.id)).length;
  const pageChecked =
    selectedOnPage === 0 ? false : selectedOnPage === receivables.length ? true : 'indeterminate';
  // No teto, o clique no cabeçalho só desmarca: marcar não teria efeito.
  const pageAction = pageChecked === true || selectionFull ? false : true;

  return (
    <Table
      className={cn('transition-opacity duration-200', stale && 'opacity-60')}
      aria-busy={loading || stale}
    >
      <TableHeader className="bg-muted/50">
        <TableRow className={cn('hover:bg-transparent', EDGE_PADDING)}>
          <TableHead className="w-10">
            <Checkbox
              aria-label="Selecionar os recebíveis desta página"
              checked={pageChecked}
              disabled={loading || receivables.length === 0 || (selectionFull && selectedOnPage === 0)}
              onCheckedChange={() => onTogglePage(pageAction)}
            />
          </TableHead>
          <TableHead>Cadastrado em</TableHead>
          <TableHead>Cedente</TableHead>
          <TableHead>Tipo</TableHead>
          <TableHead className="text-right">Valor de face</TableHead>
          <TableHead>Vencimento</TableHead>
          <TableHead>
            <span className="sr-only">Ação</span>
          </TableHead>
        </TableRow>
      </TableHeader>
      <TableBody>
        {loading
          ? Array.from({ length: SKELETON_ROWS }, (_, row) => (
              <TableRow key={row} className={cn('h-12', EDGE_PADDING)}>
                {Array.from({ length: COLUMNS }, (_, cell) => (
                  <TableCell key={cell}>
                    <Skeleton className="h-4 w-full" />
                  </TableCell>
                ))}
              </TableRow>
            ))
          : receivables.map((receivable) => {
              const assignorName = assignorNames.get(receivable.assignorId) ?? receivable.assignorId;
              const faceLabel = formatMoney(receivable.faceValue, 'BRL');
              const selected = isSelected(receivable.id);
              return (
                <TableRow
                  key={receivable.id}
                  data-state={selected ? 'selected' : undefined}
                  className={cn('h-12', EDGE_PADDING)}
                >
                  <TableCell>
                    <Checkbox
                      aria-label={`Selecionar recebível de ${assignorName}, face ${faceLabel}`}
                      checked={selected}
                      disabled={selectionFull && !selected}
                      onCheckedChange={(checked) => onToggle(receivable, checked === true)}
                    />
                  </TableCell>
                  <TableCell className="tabular-nums">{formatDateTime(receivable.createdAt)}</TableCell>
                  <TableCell className="max-w-60 truncate font-medium">{assignorName}</TableCell>
                  <TableCell>
                    <Badge variant="outline">{RECEIVABLE_TYPE_LABELS[receivable.receivableType]}</Badge>
                  </TableCell>
                  <TableCell className="text-right tabular-nums">{faceLabel}</TableCell>
                  <TableCell className="tabular-nums">{formatDate(receivable.dueDate)}</TableCell>
                  <TableCell className="text-right">
                    <Button
                      variant="outline"
                      size="sm"
                      aria-label={`Liquidar recebível de ${assignorName}, face ${faceLabel}`}
                      onClick={() => onSettle(receivable)}
                    >
                      Liquidar
                      <HugeiconsIcon icon={ArrowRight01Icon} strokeWidth={1.75} data-icon="inline-end" />
                    </Button>
                  </TableCell>
                </TableRow>
              );
            })}
      </TableBody>
    </Table>
  );
}

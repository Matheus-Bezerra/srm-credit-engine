import { ArrowRight01Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';

import { Badge } from '@/components/ui/badge';
import { Button } from '@/components/ui/button';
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
};

const COLUMNS = 6;
const SKELETON_ROWS = 6;
const EDGE_PADDING = '[&>*:first-child]:pl-4 [&>*:last-child]:pr-4';

export function PendingTable({ receivables, assignorNames, loading, stale, onSettle }: PendingTableProps) {
  return (
    <Table
      className={cn('transition-opacity duration-200', stale && 'opacity-60')}
      aria-busy={loading || stale}
    >
      <TableHeader className="bg-muted/50">
        <TableRow className={cn('hover:bg-transparent', EDGE_PADDING)}>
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
          : receivables.map((receivable) => (
              <TableRow key={receivable.id} className={cn('h-12', EDGE_PADDING)}>
                <TableCell className="tabular-nums">{formatDateTime(receivable.createdAt)}</TableCell>
                <TableCell className="max-w-60 truncate font-medium">
                  {assignorNames.get(receivable.assignorId) ?? receivable.assignorId}
                </TableCell>
                <TableCell>
                  <Badge variant="outline">{RECEIVABLE_TYPE_LABELS[receivable.receivableType]}</Badge>
                </TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatMoney(receivable.faceValue, 'BRL')}
                </TableCell>
                <TableCell className="tabular-nums">{formatDate(receivable.dueDate)}</TableCell>
                <TableCell className="text-right">
                  <Button variant="outline" size="sm" onClick={() => onSettle(receivable)}>
                    Liquidar
                    <HugeiconsIcon icon={ArrowRight01Icon} strokeWidth={1.75} data-icon="inline-end" />
                  </Button>
                </TableCell>
              </TableRow>
            ))}
      </TableBody>
    </Table>
  );
}

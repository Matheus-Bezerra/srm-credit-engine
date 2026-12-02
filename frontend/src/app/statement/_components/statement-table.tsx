import { Badge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/skeleton';
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from '@/components/ui/table';
import { RECEIVABLE_TYPE_LABELS } from '@/constants/receivables';
import type { Settlement } from '@/http/types/settlements/settlement';
import { cn } from '@/lib/utils';
import { formatDateTime, formatFxRate, formatMoney } from '@/utils/format';

type StatementTableProps = {
  settlements: Settlement[];
  /** id → nome. O extrato só traz o assignorId; o nome vem de GET /assignors (ver DECISIONS). */
  assignorNames: Map<string, string>;
  loading: boolean;
  stale: boolean;
};

const COLUMNS = 8;
const SKELETON_ROWS = 8;
const EDGE_PADDING = '[&>*:first-child]:pl-4 [&>*:last-child]:pr-4';

/** Só apresentação: uma linha por liquidação, valores como a API devolveu, só formatados. */
export function StatementTable({ settlements, assignorNames, loading, stale }: StatementTableProps) {
  return (
    <Table
      className={cn('transition-opacity duration-200', stale && 'opacity-60')}
      aria-busy={loading || stale}
    >
      <TableHeader className="bg-muted/50">
        <TableRow className={cn('hover:bg-transparent', EDGE_PADDING)}>
          <TableHead>Liquidado em</TableHead>
          <TableHead>Cedente</TableHead>
          <TableHead>Tipo</TableHead>
          <TableHead className="text-right">Valor de face</TableHead>
          <TableHead className="text-right">Prazo</TableHead>
          <TableHead className="text-right">Deságio</TableHead>
          <TableHead className="text-right">Valor pago</TableHead>
          <TableHead className="text-right">Câmbio</TableHead>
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
          : settlements.map((settlement) => (
              <TableRow key={settlement.id} className={cn('h-12', EDGE_PADDING)}>
                <TableCell className="tabular-nums">{formatDateTime(settlement.settledAt)}</TableCell>
                <TableCell className="max-w-60 truncate font-medium">
                  {assignorNames.get(settlement.assignorId) ?? settlement.assignorId}
                </TableCell>
                <TableCell>
                  <Badge variant="outline">{RECEIVABLE_TYPE_LABELS[settlement.receivableType]}</Badge>
                </TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatMoney(settlement.faceValue, 'BRL')}
                </TableCell>
                <TableCell className="text-right tabular-nums">{settlement.termDays} d</TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatMoney(settlement.discountBrl, 'BRL')}
                </TableCell>
                <TableCell className="text-right font-semibold tabular-nums">
                  {formatMoney(settlement.paidAmount, settlement.paymentCurrency)}
                </TableCell>
                <TableCell className="text-right text-muted-foreground tabular-nums">
                  {settlement.fxRate ? formatFxRate(settlement.fxRate.rate) : '—'}
                </TableCell>
              </TableRow>
            ))}
      </TableBody>
    </Table>
  );
}

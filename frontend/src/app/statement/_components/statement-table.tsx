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

const SKELETON_ROWS = 8;

/** Só apresentação: uma linha por liquidação, valores como a API devolveu, só formatados. */
export function StatementTable({ settlements, assignorNames, loading, stale }: StatementTableProps) {
  return (
    <Table className={cn('transition-opacity', stale && 'opacity-60')} aria-busy={loading || stale}>
      <TableHeader>
        <TableRow>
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
              <TableRow key={row}>
                {Array.from({ length: 8 }, (_, cell) => (
                  <TableCell key={cell}>
                    <Skeleton className="h-4 w-full" />
                  </TableCell>
                ))}
              </TableRow>
            ))
          : settlements.map((settlement) => (
              <TableRow key={settlement.id}>
                <TableCell className="tabular-nums">{formatDateTime(settlement.settledAt)}</TableCell>
                <TableCell className="max-w-56 truncate">
                  {assignorNames.get(settlement.assignorId) ?? settlement.assignorId}
                </TableCell>
                <TableCell>{RECEIVABLE_TYPE_LABELS[settlement.receivableType]}</TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatMoney(settlement.faceValue, 'BRL')}
                </TableCell>
                <TableCell className="text-right tabular-nums">{settlement.termDays} d</TableCell>
                <TableCell className="text-right tabular-nums">
                  {formatMoney(settlement.discountBrl, 'BRL')}
                </TableCell>
                <TableCell className="text-right font-medium tabular-nums">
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

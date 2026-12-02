import Link from 'next/link';

import { Button } from '@/components/ui/button';
import type { SettleOutcome } from '@/hooks/use-settle-flow';
import { formatDateTime, formatMoney } from '@/utils/format';

type SettleActionProps = {
  outcome: SettleOutcome | null;
  pending: boolean;
  onNewOperation: () => void;
};

/** Só apresentação: o botão de liquidar e o retorno da última tentativa. */
export function SettleAction({ outcome, pending, onNewOperation }: SettleActionProps) {
  const settled = outcome?.status === 'success';
  const canRetry = outcome?.status === 'error' && outcome.retryable;

  return (
    <div className="mt-6 space-y-4">
      <Button type="submit" size="lg" className="w-full" disabled={pending || settled}>
        {buttonLabel({ pending, settled, canRetry })}
      </Button>

      {outcome?.status === 'error' && (
        <div role="alert" className="border-l-2 border-destructive py-1 pl-3 text-sm">
          <p className="font-medium text-destructive">{outcome.error.title}</p>
          <p className="text-muted-foreground">{outcome.error.description}</p>
          {outcome.retryable && (
            <p className="mt-1 text-muted-foreground">
              A nova tentativa reaproveita o mesmo recebível e a mesma chave: não há risco de liquidar duas
              vezes.
            </p>
          )}
        </div>
      )}

      {outcome?.status === 'success' && (
        <div role="status" className="border-l-2 border-primary py-1 pl-3 text-sm">
          <p className="font-medium">
            {outcome.result.replayed ? 'Esta liquidação já tinha sido feita' : 'Liquidação concluída'}
          </p>
          <p className="text-muted-foreground tabular-nums">
            {formatMoney(outcome.result.settlement.paidAmount, outcome.result.settlement.paymentCurrency)}{' '}
            pagos em {formatDateTime(outcome.result.settlement.settledAt)}
          </p>
          <div className="mt-2 flex gap-2">
            <Button variant="outline" size="sm" asChild>
              <Link href="/statement">Ver no extrato</Link>
            </Button>
            <Button variant="ghost" size="sm" type="button" onClick={onNewOperation}>
              Nova operação
            </Button>
          </div>
        </div>
      )}
    </div>
  );
}

function buttonLabel({
  pending,
  settled,
  canRetry,
}: {
  pending: boolean;
  settled: boolean;
  canRetry: boolean;
}) {
  if (pending) return 'Liquidando…';
  if (settled) return 'Liquidado';
  if (canRetry) return 'Tentar de novo';
  return 'Registrar e liquidar';
}

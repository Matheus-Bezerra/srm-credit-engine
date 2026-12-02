import {
  Add01Icon,
  ArrowRight01Icon,
  CheckmarkCircle02Icon,
  Loading03Icon,
  ReloadIcon,
} from '@hugeicons/core-free-icons';
import { HugeiconsIcon, type IconSvgElement } from '@hugeicons/react';
import Link from 'next/link';

import { Notice } from '@/components/notice';
import { Button } from '@/components/ui/button';
import type { SettleOutcome } from '@/hooks/use-settle-flow';
import { cn } from '@/lib/utils';
import { formatDateTime, formatMoney } from '@/utils/format';

type SettleActionProps = {
  outcome: SettleOutcome | null;
  pending: boolean;
  /** Há uma simulação atual para o que está digitado: sem ela, o operador não viu o valor que vai pagar. */
  ready: boolean;
  onNewOperation: () => void;
};

/** Só apresentação: o botão de liquidar e o retorno da última tentativa. */
export function SettleAction({ outcome, pending, ready, onNewOperation }: SettleActionProps) {
  const settled = outcome?.status === 'success';
  const canRetry = outcome?.status === 'error' && outcome.retryable;
  const { label, icon } = buttonContent({ pending, settled, canRetry });

  return (
    <div className="space-y-4">
      <Button type="submit" size="lg" className="w-full" disabled={pending || settled || !ready}>
        {label}
        <HugeiconsIcon
          icon={icon}
          strokeWidth={1.75}
          data-icon="inline-end"
          className={cn(pending && 'animate-spin')}
        />
      </Button>

      {outcome?.status === 'error' && (
        <Notice tone="error" title={outcome.error.title}>
          <p>{outcome.error.description}</p>
          {outcome.retryable && (
            <p className="mt-1">
              A nova tentativa reaproveita o mesmo recebível e a mesma chave: não há risco de liquidar duas
              vezes.
            </p>
          )}
        </Notice>
      )}

      {outcome?.status === 'success' && (
        <Notice
          tone="success"
          title={outcome.result.replayed ? 'Esta liquidação já tinha sido feita' : 'Liquidação concluída'}
        >
          <p className="tabular-nums">
            {formatMoney(outcome.result.settlement.paidAmount, outcome.result.settlement.paymentCurrency)}{' '}
            pagos em {formatDateTime(outcome.result.settlement.settledAt)}
          </p>
          <div className="mt-3 flex flex-wrap gap-2">
            <Button variant="outline" size="sm" asChild>
              <Link href="/statement">
                Ver no extrato
                <HugeiconsIcon icon={ArrowRight01Icon} strokeWidth={1.75} data-icon="inline-end" />
              </Link>
            </Button>
            <Button variant="ghost" size="sm" type="button" onClick={onNewOperation}>
              <HugeiconsIcon icon={Add01Icon} strokeWidth={1.75} data-icon="inline-start" />
              Nova operação
            </Button>
          </div>
        </Notice>
      )}
    </div>
  );
}

function buttonContent({
  pending,
  settled,
  canRetry,
}: {
  pending: boolean;
  settled: boolean;
  canRetry: boolean;
}): { label: string; icon: IconSvgElement } {
  if (pending) return { label: 'Liquidando…', icon: Loading03Icon };
  if (settled) return { label: 'Liquidado', icon: CheckmarkCircle02Icon };
  if (canRetry) return { label: 'Tentar de novo', icon: ReloadIcon };
  return { label: 'Registrar e liquidar', icon: ArrowRight01Icon };
}

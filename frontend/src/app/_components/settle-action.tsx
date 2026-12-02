import {
  Add01Icon,
  ArrowRight01Icon,
  CheckmarkCircle02Icon,
  Loading03Icon,
  ReloadIcon,
} from '@hugeicons/core-free-icons';
import { HugeiconsIcon, type IconSvgElement } from '@hugeicons/react';

import { Notice } from '@/components/notice';
import { SettlementReceipt } from '@/components/settlement-receipt';
import { Button } from '@/components/ui/button';
import type { SettleOutcome } from '@/hooks/use-settle-flow';
import { cn } from '@/lib/utils';

type SettleActionProps = {
  outcome: SettleOutcome | null;
  pending: boolean;
  /** Há uma simulação atual para o que está digitado: sem ela, o operador não viu o valor que vai pagar. */
  ready: boolean;
  /** Valor e cedente da simulação atual, para o botão dizer o que vai pagar. Sem isso, o texto é genérico. */
  payLabel?: string;
  assignorName?: string;
  onNewOperation: () => void;
};

/** Só apresentação: o botão de liquidar e o retorno da última tentativa. */
export function SettleAction({
  outcome,
  pending,
  ready,
  payLabel,
  assignorName,
  onNewOperation,
}: SettleActionProps) {
  const settled = outcome?.status === 'success';
  const canRetry = outcome?.status === 'error' && outcome.retryable;
  const { label, icon } = buttonContent({ pending, settled, canRetry, payLabel });

  return (
    <div className="space-y-4">
      <Button
        type="submit"
        size="lg"
        className="w-full disabled:pointer-events-auto disabled:cursor-not-allowed disabled:bg-muted disabled:text-foreground/70 disabled:opacity-100"
        disabled={pending || settled || !ready}
      >
        <span className="truncate">{label}</span>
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
        <SettlementReceipt
          settlement={outcome.result.settlement}
          replayed={outcome.result.replayed}
          assignorName={assignorName}
        >
          <Button variant="ghost" size="sm" type="button" onClick={onNewOperation}>
            <HugeiconsIcon icon={Add01Icon} strokeWidth={1.75} data-icon="inline-start" />
            Nova operação
          </Button>
        </SettlementReceipt>
      )}
    </div>
  );
}

function buttonContent({
  pending,
  settled,
  canRetry,
  payLabel,
}: {
  pending: boolean;
  settled: boolean;
  canRetry: boolean;
  payLabel?: string;
}): { label: string; icon: IconSvgElement } {
  if (pending) return { label: 'Liquidando…', icon: Loading03Icon };
  if (settled) return { label: 'Liquidado', icon: CheckmarkCircle02Icon };
  if (canRetry) return { label: 'Tentar de novo', icon: ReloadIcon };
  return { label: payLabel ?? 'Registrar e liquidar', icon: ArrowRight01Icon };
}

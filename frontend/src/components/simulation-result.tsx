import { Calculator01Icon, Loading03Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';

import { Notice } from '@/components/notice';
import { Skeleton } from '@/components/ui/skeleton';
import { FX_SOURCE_LABELS } from '@/constants/receivables';
import type { SimulatePricingResponse } from '@/http/types/pricing/simulate-pricing';
import { cn } from '@/lib/utils';
import type { ApiErrorInfo } from '@/utils/error-handler';
import { formatDate, formatDateTime, formatFxRate, formatMoney, formatRate } from '@/utils/format';

type SimulationResultProps = {
  result: SimulatePricingResponse | undefined;
  error: ApiErrorInfo | null;
  idle: boolean;
  loading: boolean;
  outdated: boolean;
};

/** Só apresentação: mostra o que a API calculou, formatado. Nenhum valor é derivado aqui. */
export function SimulationResult({ result, error, idle, loading, outdated }: SimulationResultProps) {
  if (idle) {
    return (
      <div className="flex flex-col items-center gap-3 py-10 text-center">
        <span className="flex size-10 items-center justify-center rounded-full bg-muted text-muted-foreground">
          <HugeiconsIcon icon={Calculator01Icon} strokeWidth={1.75} className="size-5" />
        </span>
        <p className="max-w-64 text-sm text-pretty text-muted-foreground">
          Informe o valor de face e o vencimento para ver quanto será pago.
        </p>
      </div>
    );
  }

  if (error && !outdated) {
    return (
      <Notice tone="error" title={error.title}>
        {error.description}
      </Notice>
    );
  }

  if (!result) {
    return loading || outdated ? <ResultSkeleton /> : null;
  }

  return (
    <div className={cn('transition-opacity duration-200', outdated && 'opacity-60')} aria-busy={outdated}>
      <div className="flex items-center justify-between gap-4">
        <p className="text-sm text-muted-foreground">Valor pago ao cedente</p>
        {outdated && (
          <span className="flex items-center gap-1.5 text-xs text-muted-foreground">
            <HugeiconsIcon icon={Loading03Icon} strokeWidth={1.75} className="size-3.5 animate-spin" />
            Atualizando
          </span>
        )}
      </div>
      <p className="mt-1 text-4xl font-semibold tracking-tight tabular-nums">
        {formatMoney(result.paidAmount, result.paymentCurrency)}
      </p>

      <dl className="mt-6 divide-y border-t text-sm">
        <Row label="Valor presente">{formatMoney(result.presentValueBrl, 'BRL')}</Row>
        <Row label="Deságio">{formatMoney(result.discountBrl, 'BRL')}</Row>
        <Row label="Prazo">
          {result.termDays} dias
          <span className="ml-2 text-muted-foreground">a partir de {formatDate(result.settlementDate)}</span>
        </Row>
        <Row label="Taxa base (a.m.)">{formatRate(result.baseRate)}</Row>
        <Row label="Spread (a.m.)">{formatRate(result.spread)}</Row>
        {result.fxRate && (
          <>
            <Row label="Câmbio (BRL por USD)">{formatFxRate(result.fxRate.rate)}</Row>
            <Row label="Origem da cotação">
              {FX_SOURCE_LABELS[result.fxRate.source]}
              <span className="ml-2 text-muted-foreground">
                desde {formatDateTime(result.fxRate.validFrom)}
              </span>
            </Row>
          </>
        )}
      </dl>
    </div>
  );
}

function Row({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="flex items-baseline justify-between gap-4 py-2.5">
      <dt className="text-muted-foreground">{label}</dt>
      <dd className="text-right tabular-nums">{children}</dd>
    </div>
  );
}

function ResultSkeleton() {
  return (
    <div className="space-y-3" aria-label="Calculando">
      <Skeleton className="h-4 w-36" />
      <Skeleton className="h-10 w-64" />
      <Skeleton className="mt-6 h-48 w-full" />
    </div>
  );
}

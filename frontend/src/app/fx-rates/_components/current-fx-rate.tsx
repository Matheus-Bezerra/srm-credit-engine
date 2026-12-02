import { Notice } from '@/components/notice';
import { Badge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/skeleton';
import { FX_SOURCE_LABELS } from '@/constants/receivables';
import type { FxRate } from '@/http/types/fx/fx-rate';
import type { ApiErrorInfo } from '@/utils/error-handler';
import { formatDateTime, formatFxRate } from '@/utils/format';

type CurrentFxRateProps = {
  rate: FxRate | undefined;
  error: ApiErrorInfo | null;
  loading: boolean;
};

/** Só apresentação: a cotação que a próxima liquidação em USD vai usar. */
export function CurrentFxRate({ rate, error, loading }: CurrentFxRateProps) {
  if (error) {
    return (
      <Notice tone="error" title={error.title}>
        {error.description}
      </Notice>
    );
  }

  if (loading || !rate) {
    return (
      <div className="space-y-3">
        <span className="sr-only">Carregando cotação…</span>
        <Skeleton className="h-4 w-36" />
        <Skeleton className="h-10 w-48" />
        <Skeleton className="mt-6 h-20 w-full" />
      </div>
    );
  }

  return (
    <div>
      <p className="text-sm text-muted-foreground">1 dólar (USD) em reais (BRL)</p>
      <p className="mt-1 text-4xl font-semibold tracking-tight tabular-nums">{formatFxRate(rate.rate)}</p>

      <dl className="mt-6 divide-y border-t text-sm">
        <div className="flex items-center justify-between gap-4 py-2.5">
          <dt className="text-muted-foreground">Origem</dt>
          <dd>
            <Badge variant={rate.source === 'MANUAL' ? 'secondary' : 'outline'}>
              {FX_SOURCE_LABELS[rate.source]}
            </Badge>
          </dd>
        </div>
        <div className="flex items-baseline justify-between gap-4 py-2.5">
          <dt className="text-muted-foreground">Vigente desde</dt>
          <dd className="tabular-nums">{formatDateTime(rate.validFrom)}</dd>
        </div>
      </dl>
      <p className="mt-4 text-sm text-pretty text-muted-foreground">
        Cotação com mais de 4 h é recusada: sem uma cotação vigente, a simulação e a liquidação em USD param.
        Se o provedor estiver fora, registre uma cotação manual.
      </p>
    </div>
  );
}

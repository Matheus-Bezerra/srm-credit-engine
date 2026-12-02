import { FX_SOURCE_LABELS } from '@/constants/receivables';
import type { SimulatePricingResponse } from '@/http/types/pricing/simulate-pricing';
import { formatDate, formatDateTime, formatFxRate, formatMoney, formatRate } from '@/utils/format';

/** Os campos de derivação que a simulação e a liquidação gravada têm em comum. */
export type PricingBreakdownData = Pick<
  SimulatePricingResponse,
  'presentValueBrl' | 'discountBrl' | 'termDays' | 'settlementDate' | 'baseRate' | 'spread' | 'fxRate'
>;

/** Só apresentação: de onde veio o valor pago. Serve à simulação (Painel, Pendentes) e ao Extrato. */
export function PricingBreakdown({ data }: { data: PricingBreakdownData }) {
  const { fxRate } = data;

  return (
    <dl className="divide-y border-t text-sm">
      <Row label="Valor presente">{formatMoney(data.presentValueBrl, 'BRL')}</Row>
      <Row label="Deságio">{formatMoney(data.discountBrl, 'BRL')}</Row>
      <Row label="Prazo">
        {data.termDays} dias
        <span className="ml-2 text-muted-foreground">a partir de {formatDate(data.settlementDate)}</span>
      </Row>
      <Row label="Taxa base (a.m.)">{formatRate(data.baseRate)}</Row>
      <Row label="Spread (a.m.)">{formatRate(data.spread)}</Row>
      {fxRate && (
        <>
          <Row label="Câmbio (BRL por USD)">{formatFxRate(fxRate.rate)}</Row>
          <Row label="Origem da cotação">
            {FX_SOURCE_LABELS[fxRate.source]}
            <span className="ml-2 text-muted-foreground">desde {formatDateTime(fxRate.validFrom)}</span>
          </Row>
        </>
      )}
    </dl>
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

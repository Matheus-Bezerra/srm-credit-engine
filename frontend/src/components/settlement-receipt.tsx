import { ArrowRight01Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import Link from 'next/link';

import { Notice } from '@/components/notice';
import { Button } from '@/components/ui/button';
import { FX_SOURCE_LABELS } from '@/constants/receivables';
import type { Settlement } from '@/http/types/settlements/settlement';
import { formatDateTime, formatFxRate, formatMoney } from '@/utils/format';

type SettlementReceiptProps = {
  settlement: Settlement;
  /** A API devolveu a liquidação original em vez de liquidar de novo (retry com a mesma chave). */
  replayed: boolean;
  assignorName?: string;
  /** Ações extras ao lado de "Ver no extrato". */
  children?: React.ReactNode;
};

/** Só apresentação: o recibo da liquidação, com o que permite conferir depois (valor, cotação e identificador). */
export function SettlementReceipt({ settlement, replayed, assignorName, children }: SettlementReceiptProps) {
  const { fxRate } = settlement;

  return (
    <Notice tone="success" title={replayed ? 'Esta liquidação já tinha sido feita' : 'Liquidação concluída'}>
      <dl className="mt-1 divide-y text-foreground">
        {assignorName && <ReceiptRow label="Cedente">{assignorName}</ReceiptRow>}
        <ReceiptRow label="Valor pago">
          <span className="font-medium">
            {formatMoney(settlement.paidAmount, settlement.paymentCurrency)}
          </span>
        </ReceiptRow>
        <ReceiptRow label="Liquidado em">{formatDateTime(settlement.settledAt)}</ReceiptRow>
        {fxRate && (
          <ReceiptRow label="Cotação">
            {formatFxRate(fxRate.rate)}
            <span className="ml-2 text-muted-foreground">
              {FX_SOURCE_LABELS[fxRate.source]}, desde {formatDateTime(fxRate.validFrom)}
            </span>
          </ReceiptRow>
        )}
        <ReceiptRow label="Identificador">
          <span className="font-mono text-xs break-all">{settlement.id}</span>
        </ReceiptRow>
      </dl>
      <div className="mt-3 flex flex-wrap gap-2">
        <Button variant="outline" size="sm" asChild>
          <Link href="/statement">
            Ver no extrato
            <HugeiconsIcon icon={ArrowRight01Icon} strokeWidth={1.75} data-icon="inline-end" />
          </Link>
        </Button>
        {children}
      </div>
    </Notice>
  );
}

function ReceiptRow({ label, children }: { label: string; children: React.ReactNode }) {
  return (
    <div className="flex items-baseline justify-between gap-4 py-1.5">
      <dt className="shrink-0 text-muted-foreground">{label}</dt>
      <dd className="min-w-0 text-right tabular-nums">{children}</dd>
    </div>
  );
}

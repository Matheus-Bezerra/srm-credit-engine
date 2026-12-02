'use client';

import { Copy01Icon, Tick02Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import { useState } from 'react';

import { PricingBreakdown } from '@/components/pricing-breakdown';
import { Button } from '@/components/ui/button';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { RECEIVABLE_TYPE_LABELS } from '@/constants/receivables';
import type { Settlement } from '@/http/types/settlements/settlement';
import { formatDateTime, formatMoney } from '@/utils/format';

type SettlementSheetProps = {
  settlement: Settlement | null;
  assignorName: string | undefined;
  onClose: () => void;
};

/** Detalhe somente leitura de uma liquidação: de onde veio o valor pago e como citá-la depois. */
export function SettlementSheet({ settlement, assignorName, onClose }: SettlementSheetProps) {
  return (
    <Sheet open={settlement !== null} onOpenChange={(open) => !open && onClose()}>
      <SheetContent className="gap-0 overflow-y-auto data-[side=right]:w-full data-[side=right]:sm:max-w-md">
        <SheetHeader className="border-b p-5">
          <SheetTitle className="text-base font-semibold">Liquidação</SheetTitle>
          <SheetDescription>
            {settlement
              ? `${assignorName ?? settlement.assignorId} · ${formatDateTime(settlement.settledAt)}`
              : undefined}
          </SheetDescription>
        </SheetHeader>
        {settlement && (
          <div className="flex flex-col gap-6 p-5">
            <div>
              <p className="text-sm text-muted-foreground">Valor pago ao cedente</p>
              <p className="mt-1 text-4xl font-semibold tracking-tight tabular-nums">
                {formatMoney(settlement.paidAmount, settlement.paymentCurrency)}
              </p>
              <p className="mt-2 text-sm text-muted-foreground">
                {RECEIVABLE_TYPE_LABELS[settlement.receivableType]} de{' '}
                <span className="tabular-nums">{formatMoney(settlement.faceValue, 'BRL')}</span>
              </p>
            </div>

            <PricingBreakdown data={settlement} />

            <dl className="space-y-3 text-sm">
              <Identifier label="Liquidação" value={settlement.id} />
              <Identifier label="Recebível" value={settlement.receivableId} />
            </dl>
          </div>
        )}
      </SheetContent>
    </Sheet>
  );
}

function Identifier({ label, value }: { label: string; value: string }) {
  const [copied, setCopied] = useState(false);

  async function copy() {
    await navigator.clipboard.writeText(value);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  }

  return (
    <div>
      <dt className="text-muted-foreground">ID da {label.toLowerCase()}</dt>
      <dd className="mt-1 flex items-center justify-between gap-2">
        <span className="min-w-0 font-mono text-xs break-all">{value}</span>
        <Button
          variant="outline"
          size="sm"
          className="shrink-0"
          aria-label={`Copiar ID da ${label.toLowerCase()}`}
          onClick={copy}
        >
          <HugeiconsIcon
            icon={copied ? Tick02Icon : Copy01Icon}
            strokeWidth={1.75}
            data-icon="inline-start"
          />
          {copied ? 'Copiado' : 'Copiar'}
        </Button>
      </dd>
      <span role="status" className="sr-only">
        {copied ? `ID da ${label.toLowerCase()} copiado` : ''}
      </span>
    </div>
  );
}

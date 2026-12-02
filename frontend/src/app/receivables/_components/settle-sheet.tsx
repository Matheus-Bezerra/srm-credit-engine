'use client';

import {
  ArrowRight01Icon,
  CheckmarkCircle02Icon,
  Loading03Icon,
  ReloadIcon,
} from '@hugeicons/core-free-icons';
import { HugeiconsIcon, type IconSvgElement } from '@hugeicons/react';
import Link from 'next/link';
import { useState } from 'react';
import { toast } from 'sonner';

import { Notice } from '@/components/notice';
import { SimulationResult } from '@/components/simulation-result';
import { Button } from '@/components/ui/button';
import { Field, FieldLabel } from '@/components/ui/field';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { Sheet, SheetContent, SheetDescription, SheetHeader, SheetTitle } from '@/components/ui/sheet';
import { CURRENCY_LABELS, RECEIVABLE_TYPE_LABELS } from '@/constants/receivables';
import { useSettlePending } from '@/hooks/use-settle-pending';
import { useSimulatePricing } from '@/http/hooks/pricing/use-simulate-pricing';
import type { Currency } from '@/http/types/common';
import type { Receivable } from '@/http/types/receivables/register-receivable';
import { cn } from '@/lib/utils';
import { errorHandler } from '@/utils/error-handler';
import { formatDate, formatDateTime, formatMoney } from '@/utils/format';

type SettleSheetProps = {
  receivable: Receivable | null;
  assignorName: string | undefined;
  onOpenChange: (open: boolean) => void;
};

const SETTLE_TOAST_ID = 'settle';

/** Gaveta de liquidação de um pendente: o operador vê a simulação na moeda escolhida antes de pagar. */
export function SettleSheet({ receivable, assignorName, onOpenChange }: SettleSheetProps) {
  return (
    <Sheet open={receivable !== null} onOpenChange={onOpenChange}>
      <SheetContent className="w-full gap-0 overflow-y-auto sm:max-w-md">
        <SheetHeader className="border-b p-5">
          <SheetTitle className="text-base font-semibold">Liquidar recebível</SheetTitle>
          <SheetDescription>Confira o valor na moeda de pagamento antes de liquidar.</SheetDescription>
        </SheetHeader>
        {receivable && (
          // A key reinicia moeda e resultado ao trocar de recebível.
          <SettleSheetBody key={receivable.id} receivable={receivable} assignorName={assignorName} />
        )}
      </SheetContent>
    </Sheet>
  );
}

function SettleSheetBody({ receivable, assignorName }: { receivable: Receivable; assignorName?: string }) {
  const [paymentCurrency, setPaymentCurrency] = useState<Currency>('BRL');
  const simulation = useSimulatePricing({
    receivableType: receivable.receivableType,
    faceValue: receivable.faceValue,
    dueDate: receivable.dueDate,
    paymentCurrency,
  });
  const settleFlow = useSettlePending();

  const outcome = settleFlow.outcome?.request.paymentCurrency === paymentCurrency ? settleFlow.outcome : null;
  const settled = outcome?.status === 'success';
  // Só paga o que viu: com a simulação carregando, falha ou ausente, o valor na tela não é o desta moeda.
  const ready = !simulation.isFetching && !simulation.isError && simulation.data !== undefined;
  const canRetry = outcome?.status === 'error' && outcome.retryable;
  const { label, icon } = buttonContent({ pending: settleFlow.pending, settled, canRetry });

  async function handleSettle() {
    if (!ready) return;
    const result = await settleFlow.submit({ receivableId: receivable.id, paymentCurrency });
    if (result.status === 'success') {
      const { settlement, replayed } = result.result;
      const paid = formatMoney(settlement.paidAmount, settlement.paymentCurrency);
      toast.success(replayed ? 'Liquidação já registrada' : 'Liquidação concluída', {
        id: SETTLE_TOAST_ID,
        description: replayed
          ? `A API devolveu a liquidação original de ${paid}.`
          : `${paid} pagos ao cedente.`,
      });
    } else {
      toast.error(result.error.title, { id: SETTLE_TOAST_ID, description: result.error.description });
    }
  }

  return (
    <div className="flex flex-col gap-6 p-5">
      <dl className="grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
        <div className="col-span-2">
          <dt className="text-muted-foreground">Cedente</dt>
          <dd className="font-medium">{assignorName ?? receivable.assignorId}</dd>
        </div>
        <div>
          <dt className="text-muted-foreground">Tipo</dt>
          <dd>{RECEIVABLE_TYPE_LABELS[receivable.receivableType]}</dd>
        </div>
        <div>
          <dt className="text-muted-foreground">Valor de face</dt>
          <dd className="tabular-nums">{formatMoney(receivable.faceValue, 'BRL')}</dd>
        </div>
        <div>
          <dt className="text-muted-foreground">Vencimento</dt>
          <dd className="tabular-nums">{formatDate(receivable.dueDate)}</dd>
        </div>
        <div>
          <dt className="text-muted-foreground">Cadastrado em</dt>
          <dd className="tabular-nums">{formatDateTime(receivable.createdAt)}</dd>
        </div>
      </dl>

      <Field>
        <FieldLabel htmlFor="pendingCurrency">Moeda de pagamento</FieldLabel>
        <Select
          value={paymentCurrency}
          onValueChange={(value) => setPaymentCurrency(value as Currency)}
          disabled={settleFlow.pending || settled}
        >
          <SelectTrigger id="pendingCurrency" className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            {Object.entries(CURRENCY_LABELS).map(([value, currencyLabel]) => (
              <SelectItem key={value} value={value}>
                {currencyLabel}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </Field>

      <div aria-live="polite" className="border-t pt-5">
        <SimulationResult
          result={simulation.data}
          error={simulation.isError ? errorHandler(simulation.error) : null}
          idle={false}
          loading={simulation.isFetching}
          outdated={simulation.isFetching}
        />
      </div>

      <div className="space-y-4">
        <Button
          size="lg"
          className="w-full"
          disabled={settleFlow.pending || settled || !ready}
          onClick={handleSettle}
        >
          {label}
          <HugeiconsIcon
            icon={icon}
            strokeWidth={1.75}
            data-icon="inline-end"
            className={cn(settleFlow.pending && 'animate-spin')}
          />
        </Button>

        {outcome?.status === 'error' && (
          <Notice tone="error" title={outcome.error.title}>
            <p>{outcome.error.description}</p>
            {outcome.retryable && (
              <p className="mt-1">
                A nova tentativa reaproveita a mesma chave: não há risco de liquidar duas vezes.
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
            <Button variant="outline" size="sm" asChild className="mt-3">
              <Link href="/statement">
                Ver no extrato
                <HugeiconsIcon icon={ArrowRight01Icon} strokeWidth={1.75} data-icon="inline-end" />
              </Link>
            </Button>
          </Notice>
        )}
      </div>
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
  return { label: 'Liquidar', icon: ArrowRight01Icon };
}

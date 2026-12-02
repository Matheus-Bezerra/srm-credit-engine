'use client';

import {
  ArrowRight01Icon,
  CheckmarkCircle02Icon,
  Loading03Icon,
  ReloadIcon,
} from '@hugeicons/core-free-icons';
import { HugeiconsIcon, type IconSvgElement } from '@hugeicons/react';
import { useCallback, useState } from 'react';

import { Notice } from '@/components/notice';
import { SettlementReceipt } from '@/components/settlement-receipt';
import { SimulationAnnouncer } from '@/components/simulation-announcer';
import { SimulationResult } from '@/components/simulation-result';
import { Button } from '@/components/ui/button';
import { Field, FieldLabel } from '@/components/ui/field';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import {
  Sheet,
  SheetContent,
  SheetDescription,
  SheetFooter,
  SheetHeader,
  SheetTitle,
} from '@/components/ui/sheet';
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

/** Gaveta de liquidação de um pendente: o operador vê a simulação na moeda escolhida antes de pagar. */
export function SettleSheet({ receivable, assignorName, onOpenChange }: SettleSheetProps) {
  return (
    <Sheet open={receivable !== null} onOpenChange={onOpenChange}>
      <SheetContent className="gap-0 data-[side=right]:w-full data-[side=right]:sm:max-w-md">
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
  // O botão fica fixo no rodapé; o recibo está na área rolável e pode nascer fora da vista.
  // Callback ref: roda quando o nó entra no DOM, sem efeito nem dependências.
  const revealReceipt = useCallback((node: HTMLDivElement | null) => {
    node?.scrollIntoView({ block: 'nearest' });
  }, []);
  const canRetry = outcome?.status === 'error' && outcome.retryable;
  const payLabel =
    ready && simulation.data && assignorName
      ? `Pagar ${formatMoney(simulation.data.paidAmount, simulation.data.paymentCurrency)} a ${assignorName}`
      : undefined;
  const { label, icon } = buttonContent({ pending: settleFlow.pending, settled, canRetry, payLabel });

  async function handleSettle() {
    if (!ready) return;
    await settleFlow.submit({ receivableId: receivable.id, paymentCurrency });
  }

  return (
    <>
      <div className="flex flex-1 flex-col gap-6 overflow-y-auto p-5">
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

        <SimulationAnnouncer result={simulation.data} ready={ready} />
        <div className="border-t pt-5">
          <SimulationResult
            result={simulation.data}
            error={simulation.isError ? errorHandler(simulation.error) : null}
            idle={false}
            loading={simulation.isFetching}
            outdated={simulation.isFetching}
          />
        </div>

        {outcome?.status === 'success' && (
          <div ref={revealReceipt}>
            <SettlementReceipt
              settlement={outcome.result.settlement}
              replayed={outcome.result.replayed}
              assignorName={assignorName}
            />
          </div>
        )}
      </div>

      <SheetFooter className="gap-3 border-t p-5">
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

        <Button
          size="lg"
          className="w-full disabled:pointer-events-auto disabled:cursor-not-allowed disabled:bg-muted disabled:text-foreground/70 disabled:opacity-100"
          disabled={settleFlow.pending || settled || !ready}
          onClick={handleSettle}
        >
          <span className="truncate">{label}</span>
          <HugeiconsIcon
            icon={icon}
            strokeWidth={1.75}
            data-icon="inline-end"
            className={cn(settleFlow.pending && 'animate-spin')}
          />
        </Button>
      </SheetFooter>
    </>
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
  return { label: payLabel ?? 'Liquidar', icon: ArrowRight01Icon };
}

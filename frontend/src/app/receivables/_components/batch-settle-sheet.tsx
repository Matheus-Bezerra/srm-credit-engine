'use client';

import { ArrowRight01Icon, Loading03Icon, ReloadIcon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon, type IconSvgElement } from '@hugeicons/react';
import Link from 'next/link';
import { useState } from 'react';

import { Notice } from '@/components/notice';
import { Badge } from '@/components/ui/badge';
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
import { useSettleBatchFlow } from '@/hooks/use-settle-batch-flow';
import type { Currency } from '@/http/types/common';
import type { Receivable } from '@/http/types/receivables/register-receivable';
import type { BatchSettlementItem } from '@/http/types/settlements/settle-batch';
import { cn } from '@/lib/utils';
import { isItemSettled, retryableItems } from '@/utils/batch-settlement';
import { formatDate, formatMoney } from '@/utils/format';

type BatchSettleSheetProps = {
  open: boolean;
  receivables: Receivable[];
  assignorNames: Map<string, string>;
  onOpenChange: (open: boolean) => void;
  /** Chamado ao fechar depois de um resultado: a seleção já foi processada. */
  onFinished: () => void;
};

/**
 * Confirma o lote numa moeda e, depois, mostra o resultado de cada item. Não há total na confirmação: o front não
 * soma dinheiro, e o valor pago de cada item só existe depois que a API liquida.
 */
export function BatchSettleSheet({
  open,
  receivables,
  assignorNames,
  onOpenChange,
  onFinished,
}: BatchSettleSheetProps) {
  const [currency, setCurrency] = useState<Currency>('BRL');
  const flow = useSettleBatchFlow();
  const outcome = flow.outcome?.currency === currency ? flow.outcome : null;
  const items = outcome?.status === 'done' ? outcome.items : null;
  const byId = new Map(receivables.map((receivable) => [receivable.id, receivable]));
  const nameOf = (assignorId: string) => assignorNames.get(assignorId) ?? assignorId;

  function handleOpenChange(next: boolean) {
    // Fechar no meio do envio esconderia o resultado; a requisição seguiria sem ninguém ver.
    if (!next && flow.pending) return;
    if (!next) {
      if (flow.outcome?.status === 'done') onFinished();
      flow.reset();
      setCurrency('BRL');
    }
    onOpenChange(next);
  }

  function submit() {
    return flow.submit(
      receivables.map((receivable) => receivable.id),
      currency,
    );
  }

  const retryable = items ? retryableItems(items).length : 0;

  return (
    <Sheet open={open} onOpenChange={handleOpenChange}>
      {/* Variantes data-[side] para vencer o w-3/4 e o max-w-sm padrão do Sheet: no celular, a gaveta ocupa a tela. */}
      <SheetContent className="gap-0 data-[side=right]:w-full data-[side=right]:sm:max-w-lg">
        <SheetHeader className="border-b p-5">
          <SheetTitle className="text-base font-semibold">
            {items ? 'Resultado do lote' : `Liquidar ${receivables.length} recebíveis`}
          </SheetTitle>
          <SheetDescription>
            {items
              ? 'Cada recebível foi liquidado à parte: um recusado não afeta os outros.'
              : 'Cada recebível é liquidado à parte: um recusado não impede os outros.'}
          </SheetDescription>
        </SheetHeader>

        <div className="flex flex-1 flex-col gap-5 overflow-y-auto p-5">
          {items ? (
            <BatchSummary items={items} />
          ) : (
            <Field>
              <FieldLabel htmlFor="batchCurrency">Moeda de pagamento</FieldLabel>
              <Select
                value={currency}
                onValueChange={(value) => setCurrency(value as Currency)}
                disabled={flow.pending}
              >
                <SelectTrigger id="batchCurrency" className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {Object.entries(CURRENCY_LABELS).map(([value, label]) => (
                    <SelectItem key={value} value={value}>
                      {label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
          )}

          <ul className="divide-y rounded-lg border text-sm">
            {items
              ? items.map((item) => {
                  const receivable = byId.get(item.receivableId);
                  return (
                    <ResultRow
                      key={item.receivableId}
                      item={item}
                      assignorName={receivable ? nameOf(receivable.assignorId) : item.receivableId}
                      receivable={receivable}
                    />
                  );
                })
              : receivables.map((receivable) => (
                  <BatchRow
                    key={receivable.id}
                    assignorName={nameOf(receivable.assignorId)}
                    receivable={receivable}
                    value={formatMoney(receivable.faceValue, 'BRL')}
                  />
                ))}
          </ul>
        </div>

        <SheetFooter className="gap-3 border-t p-5">
          {outcome?.status === 'error' && (
            <Notice tone="error" title={outcome.error.title}>
              <p>{outcome.error.description}</p>
              {outcome.retryable && (
                <p className="mt-1">
                  A nova tentativa reaproveita a mesma chave: o que já foi liquidado não é pago de novo.
                </p>
              )}
            </Notice>
          )}

          {items ? (
            retryable > 0 ? (
              <ActionButton
                pending={flow.pending}
                label={`Tentar de novo os recusados (${retryable})`}
                icon={ReloadIcon}
                onClick={flow.retryFailed}
              />
            ) : (
              <div className="flex gap-2">
                <Button variant="outline" size="lg" className="flex-1" asChild>
                  <Link href="/statement">Ver no extrato</Link>
                </Button>
                <Button size="lg" className="flex-1" onClick={() => handleOpenChange(false)}>
                  Concluir
                </Button>
              </div>
            )
          ) : (
            <ActionButton
              pending={flow.pending}
              label={
                outcome?.status === 'error' && outcome.retryable
                  ? 'Tentar de novo'
                  : `Liquidar ${receivables.length} recebíveis em ${currency}`
              }
              icon={outcome?.status === 'error' && outcome.retryable ? ReloadIcon : ArrowRight01Icon}
              onClick={submit}
            />
          )}
        </SheetFooter>
      </SheetContent>
    </Sheet>
  );
}

function BatchSummary({ items }: { items: BatchSettlementItem[] }) {
  const settled = items.filter(isItemSettled).length;
  const refused = items.length - settled;

  return refused === 0 ? (
    <Notice
      tone="success"
      title={`${settled} ${settled === 1 ? 'recebível liquidado' : 'recebíveis liquidados'}`}
    />
  ) : (
    <Notice
      tone="error"
      title={`${settled} ${settled === 1 ? 'liquidado' : 'liquidados'}, ${refused} ${refused === 1 ? 'recusado' : 'recusados'}`}
    >
      Os liquidados já saíram dos pendentes. Veja o motivo de cada recusa abaixo.
    </Notice>
  );
}

function ResultRow({
  item,
  assignorName,
  receivable,
}: {
  item: BatchSettlementItem;
  assignorName: string;
  receivable?: Receivable;
}) {
  const settlement = isItemSettled(item) ? item.settlement : undefined;

  return (
    <BatchRow
      assignorName={assignorName}
      receivable={receivable}
      showFace
      value={
        settlement ? (
          <span className="font-medium">
            {formatMoney(settlement.paidAmount, settlement.paymentCurrency)}
          </span>
        ) : (
          <Badge variant="destructive">Recusado</Badge>
        )
      }
    >
      {settlement && item.status === 200 && <Badge variant="outline">Já estava liquidado</Badge>}
      {!settlement && item.problem && (
        <p className="text-destructive">
          <span className="font-medium">{item.problem.title}.</span> {item.problem.detail}
        </p>
      )}
    </BatchRow>
  );
}

/** Nome e valor na primeira linha, para o nome usar toda a largura que sobra; o resto quebra embaixo. */
function BatchRow({
  assignorName,
  receivable,
  value,
  showFace = false,
  children,
}: {
  assignorName: string;
  receivable?: Receivable;
  value: React.ReactNode;
  showFace?: boolean;
  children?: React.ReactNode;
}) {
  return (
    <li className="space-y-1 px-3.5 py-2.5">
      <div className="flex items-center justify-between gap-3">
        <p className="min-w-0 flex-1 truncate font-medium">{assignorName}</p>
        <div className="shrink-0 tabular-nums">{value}</div>
      </div>
      {receivable && (
        <p className="text-muted-foreground tabular-nums">
          {RECEIVABLE_TYPE_LABELS[receivable.receivableType]}
          {showFace && ` · face ${formatMoney(receivable.faceValue, 'BRL')}`} · vence{' '}
          {formatDate(receivable.dueDate)}
        </p>
      )}
      {children}
    </li>
  );
}

function ActionButton({
  pending,
  label,
  icon,
  onClick,
}: {
  pending: boolean;
  label: string;
  icon: IconSvgElement;
  onClick: () => void;
}) {
  return (
    <Button size="lg" className="w-full" disabled={pending} onClick={onClick}>
      <span className="truncate">{pending ? 'Liquidando…' : label}</span>
      <HugeiconsIcon
        icon={pending ? Loading03Icon : icon}
        strokeWidth={1.75}
        data-icon="inline-end"
        className={cn(pending && 'animate-spin')}
      />
    </Button>
  );
}

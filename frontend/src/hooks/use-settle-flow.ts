import { useRef, useState } from 'react';

import { useRegisterReceivable } from '@/http/hooks/receivables/use-register-receivable';
import { useSettleReceivable } from '@/http/hooks/settlements/use-settle-receivable';
import type { SettleReceivableResult } from '@/http/types/settlements/settle-receivable';
import type { ReceivableFormOutput } from '@/schemas/receivable-form-schema';
import { type ApiErrorInfo, errorHandler } from '@/utils/error-handler';

/*
 * Registrar e liquidar são duas chamadas: POST /receivables e POST /settlements. Se a segunda falha por motivo
 * transitório (câmbio fora, rede), o operador tenta de novo, e o retry não pode duplicar nada:
 *
 *   - o recebível já registrado é reaproveitado (não nasce outro recebível igual);
 *   - a Idempotency-Key é a mesma (se a primeira tentativa chegou a gravar e só a resposta se perdeu, a API devolve
 *     a liquidação original em vez de liquidar de novo).
 *
 * As duas coisas ficam presas aos dados que as geraram. Mudar cedente, tipo, valor ou vencimento é outro recebível:
 * recomeça do zero. Mudar só a moeda é outra liquidação do mesmo recebível: mantém o recebível e gera chave nova
 * (a mesma chave com moeda diferente a API recusa com 422). Assim, depois de um 503 em USD, o operador pode trocar
 * para BRL sem deixar um recebível pendente órfão.
 *
 * Limite conhecido: o POST /receivables não tem chave de idempotência. Se a rede cair depois de o servidor gravar o
 * recebível e antes da resposta, o retry registra outro recebível pendente igual. Dinheiro não sai em dobro (a
 * liquidação tem chave); sobra um pendente que ninguém liquida.
 */

type PendingSettlement = {
  /** Os valores do formulário que originaram esta liquidação pendente. */
  request: ReceivableFormOutput;
  receivableId: string | null;
  idempotencyKey: string;
};

export type SettleOutcome =
  | { status: 'success'; request: ReceivableFormOutput; result: SettleReceivableResult }
  | { status: 'error'; request: ReceivableFormOutput; error: ApiErrorInfo; retryable: boolean };

type ReceivableData = Pick<ReceivableFormOutput, 'assignorId' | 'receivableType' | 'faceValue' | 'dueDate'>;

/** Mesmo recebível: o que o POST /receivables recebe. A moeda de pagamento não conta. */
export const isSameReceivable = (a: ReceivableData, b: ReceivableData) =>
  a.assignorId === b.assignorId &&
  a.receivableType === b.receivableType &&
  a.faceValue === b.faceValue &&
  a.dueDate === b.dueDate;

/** Mesma liquidação: o mesmo recebível pago na mesma moeda. */
export const isSameSettlement = (a: ReceivableFormOutput, b: ReceivableFormOutput) =>
  isSameReceivable(a, b) && a.paymentCurrency === b.paymentCurrency;

export const isRetryable = (status: number | null) => status === null || status >= 500;

export function useSettleFlow() {
  const register = useRegisterReceivable();
  const settle = useSettleReceivable();

  const pendingSettlement = useRef<PendingSettlement | null>(null);
  const [outcome, setOutcome] = useState<SettleOutcome | null>(null);

  function getPendingSettlement(values: ReceivableFormOutput): PendingSettlement {
    const lastPending = pendingSettlement.current;

    if (lastPending && isSameSettlement(lastPending.request, values)) return lastPending;

    return {
      request: values,
      receivableId:
        lastPending && isSameReceivable(lastPending.request, values) ? lastPending.receivableId : null,
      idempotencyKey: crypto.randomUUID(),
    };
  }

  async function submit(values: ReceivableFormOutput): Promise<SettleOutcome> {
    const pending = getPendingSettlement(values);
    pendingSettlement.current = pending;

    try {
      if (pending.receivableId === null) {
        const receivable = await register.mutateAsync({
          assignorId: values.assignorId,
          receivableType: values.receivableType,
          faceValue: values.faceValue,
          dueDate: values.dueDate,
        });
        pending.receivableId = receivable.id;
      }

      const result = await settle.mutateAsync({
        body: { receivableId: pending.receivableId, paymentCurrency: values.paymentCurrency },
        idempotencyKey: pending.idempotencyKey,
      });

      pendingSettlement.current = null;
      const success: SettleOutcome = {
        status: 'success',
        request: values,
        result,
      };
      setOutcome(success);
      return success;
    } catch (error) {
      const info = errorHandler(error);
      const retryable = isRetryable(info.status);

      // Recusa definitiva (409 já liquidado, 422 vencido…): a próxima tentativa é outra operação, com chave nova.
      if (!retryable) pendingSettlement.current = null;

      const failure: SettleOutcome = {
        status: 'error',
        request: values,
        error: info,
        retryable,
      };
      setOutcome(failure);
      return failure;
    }
  }

  return {
    submit,
    pending: register.isPending || settle.isPending,
    outcome,
  };
}

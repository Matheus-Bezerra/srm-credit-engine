'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { useForm, useWatch } from 'react-hook-form';
import { toast } from 'sonner';

import { Notice } from '@/components/notice';
import { useLiveSimulation } from '@/hooks/use-live-simulation';
import { isSameSettlement, useSettleFlow } from '@/hooks/use-settle-flow';
import { useFetchAssignors } from '@/http/hooks/assignors/use-fetch-assignors';
import {
  type ReceivableFormInput,
  type ReceivableFormOutput,
  receivableFormDefaults,
  receivableFormSchema,
} from '@/schemas/receivable-form-schema';
import { errorHandler } from '@/utils/error-handler';
import { formatMoney } from '@/utils/format';

import { ReceivableForm } from './receivable-form';
import { SettleAction } from './settle-action';
import { SimulationResult } from '@/components/simulation-result';

const SETTLE_TOAST_ID = 'settle';

export function Panel() {
  const form = useForm<ReceivableFormInput, unknown, ReceivableFormOutput>({
    resolver: zodResolver(receivableFormSchema),
    defaultValues: receivableFormDefaults,
    mode: 'onTouched',
  });
  const values = useWatch({ control: form.control });
  const assignors = useFetchAssignors();
  const current = { ...receivableFormDefaults, ...values };
  const simulation = useLiveSimulation(current);
  const settleFlow = useSettleFlow();

  const formValidation = receivableFormSchema.safeParse(current);
  const visibleOutcome =
    formValidation.success &&
    settleFlow.outcome &&
    isSameSettlement(settleFlow.outcome.request, formValidation.data)
      ? settleFlow.outcome
      : null;

  async function handleSettle(values: ReceivableFormOutput) {
    // Defesa para o Enter no formulário: o botão já fica desabilitado sem simulação atual.
    if (!simulation.ready) return;

    const result = await settleFlow.submit(values);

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
    <form
      onSubmit={form.handleSubmit(handleSettle)}
      noValidate
      className="grid max-w-6xl items-start gap-6 lg:grid-cols-2"
    >
      <section aria-labelledby="receivable-heading" className="rounded-xl border bg-card p-5 sm:p-6">
        <h2 id="receivable-heading" className="mb-5 text-base font-semibold">
          Recebível
        </h2>
        <ReceivableForm form={form} assignors={assignors.data} assignorsLoading={assignors.isPending} />
        {assignors.isError && (
          <Notice tone="error" title="Não foi possível carregar os cedentes" className="mt-4">
            {errorHandler(assignors.error).description}
          </Notice>
        )}
      </section>

      <section
        aria-labelledby="simulation-heading"
        className="rounded-xl border bg-card p-5 sm:p-6 lg:sticky lg:top-6"
      >
        <h2 id="simulation-heading" className="mb-5 text-base font-semibold">
          Simulação
        </h2>
        <div aria-live="polite">
          <SimulationResult
            result={simulation.data}
            error={simulation.isError ? errorHandler(simulation.error) : null}
            idle={simulation.idle}
            loading={simulation.isFetching}
            outdated={simulation.outdated}
          />
        </div>
        <div className="mt-6">
          <SettleAction
            outcome={visibleOutcome}
            pending={settleFlow.pending}
            ready={simulation.ready}
            onNewOperation={() => form.reset(receivableFormDefaults)}
          />
        </div>
      </section>
    </form>
  );
}

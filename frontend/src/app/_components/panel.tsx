'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { useForm, useWatch } from 'react-hook-form';
import { toast } from 'sonner';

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
import { SimulationResult } from './simulation-result';

const SETTLE_TOAST_ID = 'settle';

/** Compõe o painel: formulário e liquidação à esquerda, simulação ao vivo à direita. */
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
    <div className="grid max-w-5xl gap-8 lg:grid-cols-[minmax(0,26rem)_minmax(0,1fr)]">
      <section aria-labelledby="receivable-heading">
        <h2 id="receivable-heading" className="mb-4 text-sm font-medium">
          Recebível
        </h2>
        <form onSubmit={form.handleSubmit(handleSettle)} noValidate>
          <ReceivableForm form={form} assignors={assignors.data} assignorsLoading={assignors.isPending} />
          {assignors.isError && (
            <p role="alert" className="mt-3 text-sm text-destructive">
              {errorHandler(assignors.error).description}
            </p>
          )}
          <SettleAction
            outcome={visibleOutcome}
            pending={settleFlow.pending}
            onNewOperation={() => form.reset(receivableFormDefaults)}
          />
        </form>
      </section>

      <section aria-labelledby="simulation-heading" aria-live="polite">
        <h2 id="simulation-heading" className="mb-4 text-sm font-medium">
          Simulação
        </h2>
        <SimulationResult
          result={simulation.data}
          error={simulation.isError ? errorHandler(simulation.error) : null}
          idle={simulation.idle}
          loading={simulation.isFetching}
          outdated={simulation.outdated}
        />
      </section>
    </div>
  );
}

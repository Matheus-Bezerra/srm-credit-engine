'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { useForm, useWatch } from 'react-hook-form';

import { useLiveSimulation } from '@/hooks/use-live-simulation';
import { useFetchAssignors } from '@/http/hooks/assignors/use-fetch-assignors';
import {
  type ReceivableFormInput,
  type ReceivableFormOutput,
  receivableFormDefaults,
  receivableFormSchema,
} from '@/schemas/receivable-form-schema';
import { errorHandler } from '@/utils/error-handler';

import { ReceivableForm } from './receivable-form';
import { SimulationResult } from './simulation-result';

/** Compõe o painel: formulário à esquerda, simulação ao vivo à direita. */
export function Panel() {
  const form = useForm<ReceivableFormInput, unknown, ReceivableFormOutput>({
    resolver: zodResolver(receivableFormSchema),
    defaultValues: receivableFormDefaults,
    mode: 'onTouched',
  });
  const values = useWatch({ control: form.control });
  const assignors = useFetchAssignors();
  const simulation = useLiveSimulation({ ...receivableFormDefaults, ...values });

  return (
    <div className="grid max-w-5xl gap-8 lg:grid-cols-[minmax(0,26rem)_minmax(0,1fr)]">
      <section aria-labelledby="receivable-heading">
        <h2 id="receivable-heading" className="mb-4 text-sm font-medium">
          Recebível
        </h2>
        <ReceivableForm form={form} assignors={assignors.data} assignorsLoading={assignors.isPending} />
        {assignors.isError && (
          <p role="alert" className="mt-3 text-sm text-destructive">
            {errorHandler(assignors.error).description}
          </p>
        )}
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

'use client';

import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';

import { Notice } from '@/components/notice';
import { useFetchCurrentFxRate } from '@/http/hooks/fx/use-fetch-current-fx-rate';
import { useRegisterManualFxRate } from '@/http/hooks/fx/use-register-manual-fx-rate';
import {
  type ManualFxRateFormInput,
  type ManualFxRateFormOutput,
  manualFxRateFormDefaults,
  manualFxRateFormSchema,
} from '@/schemas/manual-fx-rate-schema';
import { errorHandler } from '@/utils/error-handler';
import { formatDateTime, formatFxRate } from '@/utils/format';

import { CurrentFxRate } from './current-fx-rate';
import { ManualFxRateForm } from './manual-fx-rate-form';

const FX_RATE_TOAST_ID = 'fx-rate';

/**
 * Compõe o câmbio: a cotação vigente e o registro de uma cotação manual. A manual é a saída da mesa quando o provedor
 * cai (a simulação em USD responde 503): registrada, ela vira a vigente e as liquidações em USD voltam a andar.
 */
export function FxRates() {
  const current = useFetchCurrentFxRate();
  const registerRate = useRegisterManualFxRate();
  const form = useForm<ManualFxRateFormInput, unknown, ManualFxRateFormOutput>({
    resolver: zodResolver(manualFxRateFormSchema),
    defaultValues: manualFxRateFormDefaults,
    mode: 'onTouched',
  });

  const registerError = registerRate.isError ? errorHandler(registerRate.error) : null;

  // Toast para o retorno imediato; o erro também fica ao lado do formulário (registerError) até a próxima tentativa.
  function handleRegister(values: ManualFxRateFormOutput) {
    registerRate.mutate(
      {
        baseCurrency: 'USD',
        quoteCurrency: 'BRL',
        rate: values.rate,
        ...(values.validFrom && { validFrom: values.validFrom }),
      },
      {
        onSuccess: (saved) => {
          form.reset(manualFxRateFormDefaults);
          toast.success('Cotação registrada', {
            id: FX_RATE_TOAST_ID,
            description: `${formatFxRate(saved.rate)} vigente desde ${formatDateTime(saved.validFrom)}.`,
          });
        },
        onError: (error) => {
          const info = errorHandler(error);
          toast.error(info.title, {
            id: FX_RATE_TOAST_ID,
            description: Object.values(info.fieldErrors).flat().join(' ') || info.description,
          });
        },
      },
    );
  }

  return (
    <div className="grid max-w-6xl items-start gap-6 lg:grid-cols-2">
      <section aria-labelledby="current-heading" className="rounded-xl border bg-card p-5 sm:p-6">
        <h2 id="current-heading" className="mb-5 text-base font-semibold">
          Cotação vigente
        </h2>
        <div aria-live="polite">
          <CurrentFxRate
            rate={current.data}
            error={current.isError ? errorHandler(current.error) : null}
            loading={current.isPending}
          />
        </div>
      </section>

      <section aria-labelledby="manual-heading" className="rounded-xl border bg-card p-5 sm:p-6">
        <h2 id="manual-heading" className="text-base font-semibold">
          Cotação manual
        </h2>
        <p className="mt-1 mb-5 text-sm text-pretty text-muted-foreground">
          Para quando o provedor estiver fora ou a mesa precisar corrigir a cotação. Uma cotação registrada
          não é alterada: para corrigir, registre outra com vigência posterior.
        </p>
        <form onSubmit={form.handleSubmit(handleRegister)} noValidate>
          <ManualFxRateForm form={form} pending={registerRate.isPending} />
        </form>
        {registerError && (
          <Notice tone="error" title={registerError.title} className="mt-4">
            {Object.values(registerError.fieldErrors).flat().join(' ') || registerError.description}
          </Notice>
        )}
      </section>
    </div>
  );
}

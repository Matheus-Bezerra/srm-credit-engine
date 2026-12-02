import { z } from '@/lib/zod';
import { rateInputToDecimal } from '@/utils/rate-input';

export const manualFxRateFormSchema = z.object({
  rate: z
    .string()
    .regex(/^\d{1,10}(,\d{1,8})?$/, 'Informe a cotação com até 8 casas, ex.: 5,4321')
    .transform(rateInputToDecimal)
    .refine((value) => /[1-9]/.test(value), 'A cotação precisa ser maior que zero'),
  validFrom: z
    .string()
    .transform((value) => (value ? `${value}:00` : null))
    .refine(
      (value) => value === null || /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:00$/.test(value),
      'Data e hora inválidas',
    ),
});

export type ManualFxRateFormInput = z.input<typeof manualFxRateFormSchema>;
export type ManualFxRateFormOutput = z.output<typeof manualFxRateFormSchema>;

export const manualFxRateFormDefaults: ManualFxRateFormInput = { rate: '', validFrom: '' };

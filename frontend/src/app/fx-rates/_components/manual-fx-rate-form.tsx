'use client';

import { Add01Icon, Loading03Icon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import { Controller, type UseFormReturn } from 'react-hook-form';

import { Button } from '@/components/ui/button';
import { Field, FieldDescription, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field';
import { Input } from '@/components/ui/input';
import type { ManualFxRateFormInput, ManualFxRateFormOutput } from '@/schemas/manual-fx-rate-schema';
import { sanitizeRateInput } from '@/utils/rate-input';

type ManualFxRateFormProps = {
  form: UseFormReturn<ManualFxRateFormInput, unknown, ManualFxRateFormOutput>;
  pending: boolean;
};

/** Só apresentação: os campos da cotação manual. O envio fica com quem compõe a tela. */
export function ManualFxRateForm({ form, pending }: ManualFxRateFormProps) {
  const { control, register, formState } = form;
  const { errors } = formState;

  return (
    <FieldGroup className="gap-5">
      <Controller
        control={control}
        name="rate"
        render={({ field }) => (
          <Field data-invalid={!!errors.rate}>
            <FieldLabel htmlFor="rate">Cotação (BRL por 1 USD)</FieldLabel>
            <Input
              id="rate"
              inputMode="decimal"
              autoComplete="off"
              placeholder="5,4321"
              className="tabular-nums"
              aria-invalid={!!errors.rate}
              name={field.name}
              ref={field.ref}
              value={field.value}
              onBlur={field.onBlur}
              onChange={(event) => field.onChange(sanitizeRateInput(event.target.value))}
            />
            <FieldError errors={[errors.rate]} />
          </Field>
        )}
      />

      <Field data-invalid={!!errors.validFrom}>
        <FieldLabel htmlFor="validFrom">Vigente a partir de</FieldLabel>
        <Input
          id="validFrom"
          type="datetime-local"
          className="tabular-nums"
          aria-invalid={!!errors.validFrom}
          {...register('validFrom')}
        />
        <FieldDescription>Horário de Brasília. Em branco, vale a partir de agora.</FieldDescription>
        <FieldError errors={[errors.validFrom]} />
      </Field>

      <Button type="submit" size="lg" className="w-full" disabled={pending}>
        <HugeiconsIcon
          icon={pending ? Loading03Icon : Add01Icon}
          strokeWidth={1.75}
          data-icon="inline-start"
          className={pending ? 'animate-spin' : undefined}
        />
        {pending ? 'Registrando…' : 'Registrar cotação'}
      </Button>
    </FieldGroup>
  );
}

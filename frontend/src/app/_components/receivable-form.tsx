'use client';

import { Controller, type UseFormReturn } from 'react-hook-form';

import { Field, FieldError, FieldGroup, FieldLabel } from '@/components/ui/field';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { CURRENCY_LABELS, RECEIVABLE_TYPE_LABELS } from '@/constants/receivables';
import type { Assignor } from '@/http/types/assignors/fetch-assignors';
import type { ReceivableFormInput, ReceivableFormOutput } from '@/schemas/receivable-form-schema';
import { formatCnpj } from '@/utils/format';
import { maskBrlInput } from '@/utils/money-input';

type ReceivableFormProps = {
  form: UseFormReturn<ReceivableFormInput, unknown, ReceivableFormOutput>;
  assignors: Assignor[] | undefined;
  assignorsLoading: boolean;
};

export function ReceivableForm({ form, assignors, assignorsLoading }: ReceivableFormProps) {
  const { control, register, formState } = form;
  const { errors } = formState;

  return (
    <FieldGroup className="gap-5">
      <Controller
        control={control}
        name="assignorId"
        render={({ field }) => (
          <Field data-invalid={!!errors.assignorId}>
            <FieldLabel htmlFor="assignorId">Cedente</FieldLabel>
            <Select value={field.value} onValueChange={field.onChange} disabled={assignorsLoading}>
              <SelectTrigger id="assignorId" className="w-full" aria-invalid={!!errors.assignorId}>
                <SelectValue placeholder={assignorsLoading ? 'Carregando…' : 'Selecione o cedente'} />
              </SelectTrigger>
              <SelectContent>
                {assignors?.map((assignor) => (
                  <SelectItem key={assignor.id} value={assignor.id}>
                    {assignor.name}
                    <span className="text-muted-foreground tabular-nums">{formatCnpj(assignor.cnpj)}</span>
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
            <FieldError errors={[errors.assignorId]} />
          </Field>
        )}
      />

      <div className="grid gap-4 sm:grid-cols-2">
        <Controller
          control={control}
          name="receivableType"
          render={({ field }) => (
            <Field>
              <FieldLabel htmlFor="receivableType">Tipo</FieldLabel>
              <Select value={field.value} onValueChange={field.onChange}>
                <SelectTrigger id="receivableType" className="w-full">
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  {Object.entries(RECEIVABLE_TYPE_LABELS).map(([value, label]) => (
                    <SelectItem key={value} value={value}>
                      {label}
                    </SelectItem>
                  ))}
                </SelectContent>
              </Select>
            </Field>
          )}
        />

        <Controller
          control={control}
          name="paymentCurrency"
          render={({ field }) => (
            <Field>
              <FieldLabel htmlFor="paymentCurrency">Moeda de pagamento</FieldLabel>
              <Select value={field.value} onValueChange={field.onChange}>
                <SelectTrigger id="paymentCurrency" className="w-full">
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
        />
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <Controller
          control={control}
          name="faceValue"
          render={({ field }) => (
            <Field data-invalid={!!errors.faceValue}>
              <FieldLabel htmlFor="faceValue">Valor de face</FieldLabel>
              <Input
                id="faceValue"
                inputMode="numeric"
                autoComplete="off"
                placeholder="R$ 0,00"
                className="tabular-nums"
                aria-invalid={!!errors.faceValue}
                name={field.name}
                ref={field.ref}
                value={field.value}
                onBlur={field.onBlur}
                onChange={(event) => field.onChange(maskBrlInput(event.target.value))}
              />
              <FieldError errors={[errors.faceValue]} />
            </Field>
          )}
        />

        <Field data-invalid={!!errors.dueDate}>
          <FieldLabel htmlFor="dueDate">Vencimento</FieldLabel>
          <Input
            id="dueDate"
            type="date"
            className="tabular-nums"
            aria-invalid={!!errors.dueDate}
            {...register('dueDate')}
          />
          <FieldError errors={[errors.dueDate]} />
        </Field>
      </div>
    </FieldGroup>
  );
}

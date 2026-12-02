'use client';

import { Cancel01Icon, FilterHorizontalIcon } from '@hugeicons/core-free-icons';
import { HugeiconsIcon } from '@hugeicons/react';
import { useState } from 'react';

import { Button } from '@/components/ui/button';
import { Field, FieldError, FieldLabel } from '@/components/ui/field';
import { Input } from '@/components/ui/input';
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select';
import { CURRENCY_LABELS } from '@/constants/receivables';
import type { StatementFilterValues } from '@/hooks/use-statement-filters';
import type { Assignor } from '@/http/types/assignors/fetch-assignors';
import type { Currency } from '@/http/types/common';
import { hasFullYear } from '@/utils/date-input';

const ALL = 'all';

const EMPTY_FILTERS: StatementFilterValues = { from: null, to: null, assignorId: null, currency: null };

type StatementFiltersProps = {
  applied: StatementFilterValues;
  assignors: Assignor[] | undefined;
  onApply: (filters: StatementFilterValues) => void;
  onClear: () => void;
};

const isSameFilters = (a: StatementFilterValues, b: StatementFilterValues) =>
  a.from === b.from && a.to === b.to && a.assignorId === b.assignorId && a.currency === b.currency;

const hasAnyFilter = (filters: StatementFilterValues) =>
  Boolean(filters.from || filters.to || filters.assignorId || filters.currency);

export function StatementFilters({ applied, assignors, onApply, onClear }: StatementFiltersProps) {
  const [draft, setDraft] = useState(applied);
  // Data pela metade (ano ainda sendo digitado) não vale: nem compara, nem filtra.
  const fromPending = Boolean(draft.from && !hasFullYear(draft.from));
  const toPending = Boolean(draft.to && !hasFullYear(draft.to));
  const rangeInverted = Boolean(
    draft.from && draft.to && !fromPending && !toPending && draft.from > draft.to,
  );
  const change = (patch: Partial<StatementFilterValues>) => setDraft((current) => ({ ...current, ...patch }));

  return (
    <form
      className="grid grid-cols-2 items-end gap-3 rounded-xl border bg-muted/40 p-4 md:flex md:flex-wrap"
      onSubmit={(event) => {
        event.preventDefault();
        onApply(draft);
      }}
    >
      <Field className="md:w-44">
        <FieldLabel htmlFor="from">De</FieldLabel>
        <Input
          id="from"
          type="date"
          className="tabular-nums"
          value={draft.from ?? ''}
          onChange={(event) => change({ from: event.target.value || null })}
        />
      </Field>

      <Field className="md:w-44" data-invalid={rangeInverted}>
        <FieldLabel htmlFor="to">Até</FieldLabel>
        <Input
          id="to"
          type="date"
          className="tabular-nums"
          aria-invalid={rangeInverted}
          aria-describedby={rangeInverted ? 'to-error' : undefined}
          value={draft.to ?? ''}
          onChange={(event) => change({ to: event.target.value || null })}
        />
      </Field>

      <Field className="col-span-2 md:w-72">
        <FieldLabel htmlFor="assignorFilter">Cedente</FieldLabel>
        <Select
          value={draft.assignorId ?? ALL}
          onValueChange={(value) => change({ assignorId: value === ALL ? null : value })}
        >
          <SelectTrigger id="assignorFilter" className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value={ALL}>Todos os cedentes</SelectItem>
            {assignors?.map((assignor) => (
              <SelectItem key={assignor.id} value={assignor.id}>
                {assignor.name}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </Field>

      <Field className="col-span-2 md:w-44">
        <FieldLabel htmlFor="currencyFilter">Moeda</FieldLabel>
        <Select
          value={draft.currency ?? ALL}
          onValueChange={(value) => change({ currency: value === ALL ? null : (value as Currency) })}
        >
          <SelectTrigger id="currencyFilter" className="w-full">
            <SelectValue />
          </SelectTrigger>
          <SelectContent>
            <SelectItem value={ALL}>Todas</SelectItem>
            {Object.entries(CURRENCY_LABELS).map(([value, label]) => (
              <SelectItem key={value} value={value}>
                {label}
              </SelectItem>
            ))}
          </SelectContent>
        </Select>
      </Field>

      <div className="col-span-2 flex gap-2 md:ml-auto">
        <Button
          type="submit"
          className="flex-1 md:flex-none"
          disabled={fromPending || toPending || rangeInverted || isSameFilters(draft, applied)}
        >
          <HugeiconsIcon icon={FilterHorizontalIcon} strokeWidth={1.75} data-icon="inline-start" />
          Filtrar
        </Button>

        {(hasAnyFilter(applied) || hasAnyFilter(draft)) && (
          <Button
            type="button"
            variant="ghost"
            onClick={() => {
              setDraft(EMPTY_FILTERS);
              onClear();
            }}
          >
            <HugeiconsIcon icon={Cancel01Icon} strokeWidth={1.75} data-icon="inline-start" />
            Limpar
          </Button>
        )}
      </div>

      {rangeInverted && (
        <FieldError id="to-error" className="col-span-2 md:basis-full">
          A data final não pode ser anterior à inicial.
        </FieldError>
      )}
    </form>
  );
}

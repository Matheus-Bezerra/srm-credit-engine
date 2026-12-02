import type { DecimalString, IsoDate, IsoLocalDateTime } from '@/http/types/common';

/*
 * Os valores chegam como string decimal e são passados ao Intl.NumberFormat como string. Com string, o Intl formata o
 * decimal exato; com `number`, o valor passaria pelo float do JavaScript e perderia precisão:
 *   format("12345678901234567.89") → R$ 12.345.678.901.234.567,89
 *   format(12345678901234567.89)   → R$ 12.345.678.901.234.568,00
 * Por isso nenhuma função aqui aceita `number`, e nenhuma faz conta.
 */

const moneyFormatters: Record<'BRL' | 'USD', Intl.NumberFormat> = {
  BRL: new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' }),
  USD: new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'USD' }),
};

// Taxa mensal da API em fração ("0.015") exibida em % ("1,50%"). O ×100 é do próprio Intl, sobre o decimal exato.
const rateFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'percent',
  minimumFractionDigits: 2,
  maximumFractionDigits: 4,
});

// Câmbio com até 8 casas, como a API aceita; no mínimo 4, o padrão de cotação.
const fxRateFormatter = new Intl.NumberFormat('pt-BR', {
  minimumFractionDigits: 4,
  maximumFractionDigits: 8,
});

// A API só manda decimais válidos; o cast diz ao TS que a string é numérica (ECMA-402, NumberFormat v3).
const decimal = (value: DecimalString) => value as Intl.StringNumericLiteral;

export function formatMoney(value: DecimalString, currency: 'BRL' | 'USD'): string {
  return moneyFormatters[currency].format(decimal(value));
}

export function formatRate(value: DecimalString): string {
  return rateFormatter.format(decimal(value));
}

export function formatFxRate(value: DecimalString): string {
  return fxRateFormatter.format(decimal(value));
}

/** "2026-12-30" → "30/12/2026". Recorte de texto, sem `new Date()`, que interpretaria a data em UTC e voltaria um dia. */
export function formatDate(value: IsoDate): string {
  const [year, month, day] = value.split('-');
  return `${day}/${month}/${year}`;
}

/** "2026-11-30T22:23:07" (Brasília, sem offset) → "30/11/2026 22:23". */
export function formatDateTime(value: IsoLocalDateTime): string {
  const [date, time = ''] = value.split('T');
  return `${formatDate(date)} ${time.slice(0, 5)}`;
}

/** "11222333000181" → "11.222.333/0001-81". */
export function formatCnpj(value: string): string {
  return value.replace(/^(\d{2})(\d{3})(\d{3})(\d{4})(\d{2})$/, '$1.$2.$3/$4-$5');
}

import type { DecimalString } from '@/http/types/common';

/*
 * Máscara de valor em reais "pelos centavos", como em app de banco: o operador digita só dígitos e os dois últimos
 * são sempre os centavos (1 → R$ 0,01; 150 → R$ 1,50). Tudo é manipulação de texto; o valor nunca vira `number`.
 */

/** Teto do backend: 17 dígitos inteiros + 2 de centavos. */
const MAX_DIGITS = 19;

function centsDigits(text: string): string {
  return text.replace(/\D/g, '').replace(/^0+/, '').slice(0, MAX_DIGITS);
}

function splitCents(digits: string): [integer: string, cents: string] {
  const padded = digits.padStart(3, '0');
  return [padded.slice(0, -2), padded.slice(-2)];
}

/** Texto digitado → "R$ 1.234,56". Vazio continua vazio, para o placeholder aparecer. */
export function maskBrlInput(text: string): string {
  const digits = centsDigits(text);
  if (!digits) return '';
  const [integer, cents] = splitCents(digits);
  return `R$ ${integer.replace(/\B(?=(\d{3})+(?!\d))/g, '.')},${cents}`;
}

/** "R$ 1.234,56" → "1234.56", o formato que a API espera. */
export function brlInputToDecimal(masked: string): DecimalString {
  const [integer, cents] = splitCents(centsDigits(masked));
  return `${integer}.${cents}`;
}

import type { DecimalString } from '@/http/types/common';

/*
 * Cotação digitada no padrão brasileiro ("5,4321"). Diferente do valor em reais, a cotação tem casas variáveis (até 8),
 * então não há máscara pelos centavos: o campo só limpa o que não é dígito e mantém uma vírgula. Tudo é texto.
 */

/** Teto do backend: 10 dígitos inteiros e 8 casas. */
const MAX_INTEGER = 10;
const MAX_DECIMALS = 8;

/** Texto digitado → só dígitos e uma vírgula, nos limites da API. Ponto vira vírgula. */
export function sanitizeRateInput(text: string): string {
  const [integer = '', ...rest] = text
    .replace(/\./g, ',')
    .replace(/[^\d,]/g, '')
    .split(',');
  const intPart = integer.slice(0, MAX_INTEGER);
  if (rest.length === 0) return intPart;
  return `${intPart},${rest.join('').slice(0, MAX_DECIMALS)}`;
}

/** "5,4321" → "5.4321", o formato que a API espera. */
export function rateInputToDecimal(text: string): DecimalString {
  return text.replace(',', '.');
}

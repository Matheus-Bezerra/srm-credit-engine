import { describe, expect, it } from 'vitest';

import { rateInputToDecimal, sanitizeRateInput } from './rate-input';

describe('rate-input', () => {
  it('aceita vírgula ou ponto e respeita o teto da API (10 inteiros, 8 casas)', () => {
    expect(sanitizeRateInput('5,4321')).toBe('5,4321');
    expect(sanitizeRateInput('5.4321')).toBe('5,4321');
    expect(sanitizeRateInput('R$ 5,43a21')).toBe('5,4321');
    expect(sanitizeRateInput('5,123456789')).toBe('5,12345678');
    expect(sanitizeRateInput('12345678901')).toBe('1234567890');
  });

  // A cotação não pode perder casas no caminho até o body: nada de Number.
  it('converte para o decimal da API sem passar por float', () => {
    expect(rateInputToDecimal('5,12345678')).toBe('5.12345678');
    expect(rateInputToDecimal('1234567890,00000001')).toBe('1234567890.00000001');
  });
});

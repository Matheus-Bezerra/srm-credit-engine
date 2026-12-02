import { describe, expect, it } from 'vitest';

import { brlInputToDecimal, maskBrlInput } from './money-input';

describe('money-input', () => {
  it('preenche pelos centavos conforme o operador digita', () => {
    expect(maskBrlInput('1')).toBe('R$ 0,01');
    expect(maskBrlInput('R$ 0,015')).toBe('R$ 0,15');
    expect(maskBrlInput('R$ 1.234,567')).toBe('R$ 12.345,67');
    expect(maskBrlInput('')).toBe('');
  });

  // O maior valor que a API aceita não pode perder centavos no caminho até o body.
  it('converte para o decimal da API sem passar por float', () => {
    expect(brlInputToDecimal('R$ 12.345.678.901.234.567,89')).toBe('12345678901234567.89');
    expect(brlInputToDecimal('R$ 0,05')).toBe('0.05');
    expect(maskBrlInput('9'.repeat(25))).toBe('R$ 99.999.999.999.999.999,99');
  });
});

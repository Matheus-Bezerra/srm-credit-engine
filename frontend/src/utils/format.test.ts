import { describe, expect, it } from 'vitest';

import { formatDate, formatDateTime, formatMoney, formatRate } from './format';

// O Intl separa símbolo e número com espaço inquebrável (U+00A0); normalizamos para comparar com texto legível.
const plain = (text: string) => text.replace(/ /g, ' ');

describe('format', () => {
  // Regra eliminatória do enunciado: dinheiro não passa por float. Este valor perde os centavos se virar `number`.
  it('formata dinheiro a partir da string, sem perder centavos em valores grandes', () => {
    expect(plain(formatMoney('12345678901234567.89', 'BRL'))).toBe('R$ 12.345.678.901.234.567,89');
    expect(plain(formatMoney('17128.58', 'USD'))).toBe('US$ 17.128,58');
  });

  it('mostra a taxa mensal em % sem arredondar casas que a API manda', () => {
    expect(formatRate('0.015')).toBe('1,50%');
    expect(formatRate('0.01234')).toBe('1,234%');
  });

  // new Date('2026-12-30') seria meia-noite UTC: em Brasília, 29/12 às 21h. O recorte de texto não sofre isso.
  it('formata datas da API sem deslocar o fuso', () => {
    expect(formatDate('2026-12-30')).toBe('30/12/2026');
    expect(formatDateTime('2026-11-30T22:23:07')).toBe('30/11/2026 22:23');
  });
});

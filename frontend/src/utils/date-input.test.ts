import { describe, expect, it } from 'vitest';

import { hasFullYear } from './date-input';

describe('hasFullYear', () => {
  it('recusa o ano pela metade que o campo de data emite enquanto se digita', () => {
    expect(hasFullYear('0002-03-02')).toBe(false);
    expect(hasFullYear('0020-03-02')).toBe(false);
    expect(hasFullYear('0202-03-02')).toBe(false);
  });

  it('aceita o ano com quatro dígitos', () => {
    expect(hasFullYear('2027-03-02')).toBe(true);
  });
});

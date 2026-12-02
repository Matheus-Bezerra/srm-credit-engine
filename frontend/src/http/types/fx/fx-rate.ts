import type { Currency, DecimalString, IsoLocalDateTime } from '../common';

/** Cotação usada no cálculo: quantas unidades de `quoteCurrency` valem 1 `baseCurrency`. */
export type FxRate = {
  id: string;
  baseCurrency: Currency;
  quoteCurrency: Currency;
  rate: DecimalString;
  validFrom: IsoLocalDateTime;
  source: 'MOCK' | 'MANUAL';
};

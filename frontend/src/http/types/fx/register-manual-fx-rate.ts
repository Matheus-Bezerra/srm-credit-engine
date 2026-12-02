import type { Currency, DecimalString, IsoLocalDateTime } from '../common';

export type RegisterManualFxRateBody = {
  baseCurrency: Currency;
  quoteCurrency: Currency;
  rate: DecimalString;
  /** Horário de Brasília, sem offset. Omitido = agora. */
  validFrom?: IsoLocalDateTime;
};

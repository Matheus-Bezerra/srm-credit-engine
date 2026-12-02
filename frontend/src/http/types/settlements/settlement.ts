import type { Currency, DecimalString, IsoDate, IsoLocalDateTime, ReceivableType } from '../common';
import type { FxRate } from '../fx/fx-rate';

export type Settlement = {
  id: string;
  receivableId: string;
  assignorId: string;
  receivableType: ReceivableType;
  faceValue: DecimalString;
  paymentCurrency: Currency;
  settlementDate: IsoDate;
  termDays: number;
  baseRate: DecimalString;
  spread: DecimalString;
  presentValueBrl: DecimalString;
  discountBrl: DecimalString;
  paidAmount: DecimalString;
  fxRate: FxRate | null;
  settledAt: IsoLocalDateTime;
};

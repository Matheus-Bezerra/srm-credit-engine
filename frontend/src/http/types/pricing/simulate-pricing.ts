import type { Currency, DecimalString, IsoDate, ReceivableType } from '../common';
import type { FxRate } from '../fx/fx-rate';

export type SimulatePricingBody = {
  receivableType: ReceivableType;
  /** Valor de face em BRL, até 2 casas (ex.: "100000.00"). */
  faceValue: DecimalString;
  dueDate: IsoDate;
  paymentCurrency: Currency;
};

export type SimulatePricingResponse = {
  /** Hoje em Brasília: a data que a API usou para o prazo. */
  settlementDate: IsoDate;
  termDays: number;
  baseRate: DecimalString;
  spread: DecimalString;
  presentValueBrl: DecimalString;
  discountBrl: DecimalString;
  /** Valor pago ao cedente, na moeda de pagamento. */
  paidAmount: DecimalString;
  paymentCurrency: Currency;
  /** Só em pagamento em USD. */
  fxRate: FxRate | null;
};

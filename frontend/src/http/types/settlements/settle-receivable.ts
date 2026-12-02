import type { Currency } from '../common';
import type { Settlement } from './settlement';

export type SettleReceivableBody = {
  receivableId: string;
  paymentCurrency: Currency;
};

export type SettleReceivableVariables = {
  body: SettleReceivableBody;
  /** UUID gerado pelo painel; o mesmo valor em todo retry da mesma liquidação. */
  idempotencyKey: string;
};

export type SettleReceivableResult = {
  settlement: Settlement;
  /** true quando a API devolveu a liquidação já feita com esta chave (200 + Idempotent-Replayed). */
  replayed: boolean;
};

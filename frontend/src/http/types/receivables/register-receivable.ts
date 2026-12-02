import type { DecimalString, IsoDate, IsoLocalDateTime, ReceivableType } from '../common';

export type RegisterReceivableBody = {
  assignorId: string;
  receivableType: ReceivableType;
  faceValue: DecimalString;
  dueDate: IsoDate;
};

export type Receivable = {
  id: string;
  assignorId: string;
  receivableType: ReceivableType;
  faceValue: DecimalString;
  dueDate: IsoDate;
  status: 'PENDING' | 'SETTLED';
  createdAt: IsoLocalDateTime;
};

import type { PageResponse } from '../common';
import type { Receivable } from './register-receivable';

export type FetchReceivablesParams = {
  status?: Receivable['status'];
  page: number;
  size: number;
};

export type FetchReceivablesResponse = PageResponse<Receivable>;

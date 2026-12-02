import { Suspense } from 'react';

import { PendingReceivables } from './_components/pending-receivables';

export default function ReceivablesPage() {
  return (
    <Suspense>
      <PendingReceivables />
    </Suspense>
  );
}

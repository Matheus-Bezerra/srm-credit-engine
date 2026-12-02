import { Suspense } from 'react';

import { Statement } from './_components/statement';

export default function StatementPage() {
  // Os filtros vêm da query string (nuqs → useSearchParams); o Next exige Suspense em volta para pré-renderizar.
  return (
    <Suspense>
      <Statement />
    </Suspense>
  );
}

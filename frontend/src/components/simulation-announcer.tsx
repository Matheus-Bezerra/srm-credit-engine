import type { SimulatePricingResponse } from '@/http/types/pricing/simulate-pricing';
import { formatMoney } from '@/utils/format';

type SimulationAnnouncerProps = {
  result: SimulatePricingResponse | undefined;
  /** Só anuncia quando a simulação é a atual: valores intermediários não interessam a quem ouve. */
  ready: boolean;
};

/** Região viva só para o valor final. Ouvir a simulação inteira a cada dígito digitado seria ruído. */
export function SimulationAnnouncer({ result, ready }: SimulationAnnouncerProps) {
  return (
    <p role="status" className="sr-only">
      {ready && result ? `Valor a pagar: ${formatMoney(result.paidAmount, result.paymentCurrency)}` : ''}
    </p>
  );
}

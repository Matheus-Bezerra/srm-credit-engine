import type { SimulatePricingBody } from '@/http/types/pricing/simulate-pricing';
import { z } from '@/lib/zod';
import { brlInputToDecimal } from '@/utils/money-input';

// O campo guarda o texto mascarado ("R$ 1.234,56"); o schema entrega à API o decimal ("1234.56"), sem passar por float.
const faceValue = z
  .string()
  .refine((value) => /\d/.test(value), 'Informe o valor')
  .transform(brlInputToDecimal)
  // Sem conta: basta haver um dígito diferente de zero para o valor ser positivo.
  .refine((value) => /[1-9]/.test(value), 'O valor precisa ser maior que zero');

export const receivableFormSchema = z.object({
  assignorId: z.string().min(1, 'Escolha o cedente'),
  receivableType: z.enum(['DUPLICATA_MERCANTIL', 'CHEQUE_PRE_DATADO']),
  faceValue,
  // O input date já entrega yyyy-MM-dd. "Vencimento no futuro" é regra do backend (hoje em Brasília): a mensagem
  // dele aparece na tela, em vez de o navegador calcular "hoje" no fuso da máquina.
  dueDate: z.iso.date('Informe o vencimento'),
  paymentCurrency: z.enum(['BRL', 'USD']),
});

export type ReceivableFormInput = z.input<typeof receivableFormSchema>;
export type ReceivableFormOutput = z.output<typeof receivableFormSchema>;

export const receivableFormDefaults: ReceivableFormInput = {
  assignorId: '',
  receivableType: 'DUPLICATA_MERCANTIL',
  faceValue: '',
  dueDate: '',
  paymentCurrency: 'BRL',
};

const simulationSchema = receivableFormSchema.omit({ assignorId: true });

/**
 * A simulação não depende do cedente: só valor, vencimento, tipo e moeda. Devolve null enquanto esses campos não
 * forem válidos, o que mantém a simulação desligada.
 */
export function toSimulationBody(values: ReceivableFormInput): SimulatePricingBody | null {
  const parsed = simulationSchema.safeParse(values);
  return parsed.success ? parsed.data : null;
}

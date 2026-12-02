import { Calculator01Icon, Invoice01Icon } from '@hugeicons/core-free-icons';

export const NAV_ITEMS = [
  {
    title: 'Painel',
    description: 'Simulação e liquidação de recebíveis',
    href: '/',
    icon: Calculator01Icon,
  },
  {
    title: 'Extrato',
    description: 'Liquidações realizadas',
    href: '/statement',
    icon: Invoice01Icon,
  },
] as const;

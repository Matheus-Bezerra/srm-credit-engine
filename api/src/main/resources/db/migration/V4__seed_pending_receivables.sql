-- 30 recebíveis pendentes de demonstração, sorteados na hora em que a migration roda.
-- O vencimento é relativo a CURRENT_DATE (entre 5 e 360 dias à frente): uma data fixa envelheceria e o
-- cadastro recusa vencimento hoje ou no passado (SPEC P9). Face entre 1.000,00 e 250.000,00, sempre > 0.
-- Os valores mudam a cada banco novo; quem precisar de dados repetíveis deve cadastrar via POST /receivables.
INSERT INTO receivables (id, assignor_id, type, face_value, due_date, status)
SELECT gen_random_uuid(),
       (ARRAY ['a5519000-0000-4000-8000-000000000001',
               'a5519000-0000-4000-8000-000000000002',
               'a5519000-0000-4000-8000-000000000003'])[1 + floor(random() * 3)::int]::uuid,
       (ARRAY ['DUPLICATA_MERCANTIL', 'CHEQUE_PRE_DATADO'])[1 + floor(random() * 2)::int]::receivable_type,
       round((1000 + random() * 249000)::numeric, 2),
       CURRENT_DATE + (5 + floor(random() * 356))::int,
       'PENDING'
FROM generate_series(1, 30);

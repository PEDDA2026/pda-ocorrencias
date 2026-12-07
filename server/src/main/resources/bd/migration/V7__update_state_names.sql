-- Atualiza os nomes dos estados existentes na tabela state (mantendo IDs, FKs e cores da V5/V6).
UPDATE state
   SET state = 'TÉCNICO ATRIBUÍDO'
 WHERE state = 'TECNICO_ATRIBUIDO'
   AND NOT EXISTS (SELECT 1 FROM state WHERE state = 'TÉCNICO ATRIBUÍDO');

UPDATE state
   SET state = 'EM ANÁLISE'
 WHERE state = 'EM_ANALISE'
   AND NOT EXISTS (SELECT 1 FROM state WHERE state = 'EM ANÁLISE');
-- Define as cores iniciais dos estados na tabela state (alinhadas com o Design System).
UPDATE state SET text_color = '#E08A00', bg_color = '#FEF3C7' WHERE state = 'REPORTADA'         AND text_color IS NULL;
UPDATE state SET text_color = '#6B3FD4', bg_color = '#EDE9FE' WHERE state = 'TECNICO_ATRIBUIDO' AND text_color IS NULL;
UPDATE state SET text_color = '#1976C9', bg_color = '#DBEAFE' WHERE state = 'EM_ANALISE'        AND text_color IS NULL;
UPDATE state SET text_color = '#6B6B6B', bg_color = '#E5E7EB' WHERE state = 'FECHADA'           AND text_color IS NULL;

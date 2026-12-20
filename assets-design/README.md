# Assets de Design — Célula Secreta

Arquivos-fonte e referências visuais mantidos no repositório **fora do pacote JavaFX/Maven**. Os PNGs efetivamente carregados em runtime ficam em `src/CelulaSecretaV2/src/main/resources/images/` (`63` arquivos, `3.64 MiB`).

## Estrutura (`65` arquivos de arte)

- **`psd/` (`20` arquivos, `51.62 MiB`):** fontes editáveis em camadas das 20 cartas (nomes padronizados: `Enterocito.psd`, `Celula_calciforme.psd`, `Celula_b_pancreatica.psd`).
- **`svg/` (`20` arquivos, `19.41 MiB`):** exportações vetoriais/híbridas base das 20 cartas (`10` raster embutido `1024×1536` + `10` vetorizados via `VTracer 0.6.4`; nenhum com `height="px"`).
- **`jpg/` (`20` arquivos, `14.66 MiB`):** exportações raster históricas/rascunhos de referência (nomes padronizados: `Enterocito.jpg`, `Celula_calciforme.png`, `Celula_b_pancreatica.jpg`).
  - **Atenção:** 3 arquivos nesta pasta possuem extensão **`.png`** preservada: `Celula_calciforme.png`, `Celula_Guarda.png` e `Celula_Leydig.png`.
- **`icons/` (`5` arquivos, `0.67 MiB`):** `icon.ico` (útil para instaladores Windows/MSIX) e variantes `icon_filled.{ico,png}` / `icon_partial_filled.{ico,png}`.

> **⚠️ Aviso importante:** o ativo `src/CelulaSecretaV2/src/main/resources/images/verso.png` (verso das cartas) **não possui arquivo fonte PSD ou SVG** nesta pasta — mantenha sempre uma cópia segura antes de substituí-lo ou removê-lo.

> **Padronização de nomes:** mantenha sempre a capitalização exata dos `nomeImagem` definidos em `CartaService.java` (compatibilidade *case-sensitive* com Linux e JAR).

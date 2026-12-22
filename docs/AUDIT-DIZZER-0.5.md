# Auditoria técnica do Dizzer — preparação 0.5

**Data:** 22/12/2026  
**Repositório:** https://github.com/sharkzzkk/Dizzer  
**Base examinada:** branch `main`, commit `6b889796738752614a7eabf266d1338aba6f853d`  
**Objetivo:** diagnóstico de estabilidade, identidade das letras, provedores, tipografia e publicação Android.

## 1. Escopo e limites

A árvore GitHub contém 888 entradas (728 arquivos), incluindo 452 arquivos Kotlin e 20 arquivos de testes JVM. A revisão priorizou o caminho de maior risco para o problema relatado: identidade da faixa → busca concorrente de provedores → normalização/cache → atualização assíncrona → renderização e sincronização no player. Também foram verificados os arquivos de build e o workflow de release.

Isto é uma auditoria estática focada, não uma certificação de que cada linha dos 452 arquivos Kotlin foi executada ou revisada manualmente. A confirmação final depende de testes automatizados e do build real do APK.

## 2. Resumo executivo

| Prioridade | Achado | Estado nesta branch |
|---|---|---|
| P0 | Release workflow falhava na compilação Kotlin | Corrigido no código; aguardando CI |
| P1 | Comparação parcial de artista aceitava substrings e podia selecionar outro artista | Corrigido para identidade normalizada exata |
| P1 | Normalização descartava linhas vazias com timestamp, apagando pausas instrumentais | Corrigido; teste de regressão adicionado |
| P1 | Chamadas LRCLIB podiam ocorrer em paralelo entre mudanças rápidas de faixa, sem intervalo global nem espera por Retry-After | Corrigido com mutex, intervalo de 250 ms e respeito ao Retry-After numérico |
| P2 | Genius e Letras.mus.br dependem de scraping HTML, que pode quebrar quando o site muda | Limitação documentada; manter como fallback |
| P2 | Musixmatch é uma opção de maior legitimidade/licenciamento, mas requer chave de API e revisão dos termos | Recomendado; não ativado sem credencial do proprietário |
| P2 | Roboto Flex já existe como asset, mas a família tipográfica declarada em Fonts.kt usa Inter e Instrument Serif | Recomendação de expor Roboto Flex como opção |
| P2 | Não há testes instrumentados Android na suíte identificada | Recomendado para validar troca rápida de faixas, lifecycle e player real |

## 3. Falha de release reproduzida a partir do CI

A execução 52 do workflow Release terminou com falha em `:app:compileReleaseKotlin`:

https://github.com/sharkzzkk/Dizzer/actions/runs/51087430937

Erros reportados:
- `Genius.kt`: `RegexOption.IGNORE_CASE or RegexOption.DOT_MATCHES_ALL` não é uma operação válida; o construtor recebe um conjunto de opções.
- `LetrasMusBr.kt`: o mesmo erro de tipos de Regex.
- `LyricsOptions.kt`: referência a `ArrowClockwise` sem import.
- `LyricsOptions.kt`: parêntese extra após a linha do botão de atualização.

Correções aplicadas nesta branch:
- Opções de Regex substituídas por `setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)`.
- Import de `ArrowClockwise` adicionado e parêntese excedente removido.
- O resultado precisa ser confirmado pelo próximo build do GitHub Actions.

## 4. Diagnóstico do sistema de letras

### 4.1 Identidade da faixa

O sistema já usa `LyricsQuery`, `LyricsIdentity`, geração da busca e uma verificação de faixa ativa antes de aplicar respostas atrasadas. Isso é uma boa base para evitar que uma consulta antiga substitua a letra da faixa atual.

O problema encontrado estava no comparador de artista: ele aceitava igualdade ou uma string contida na outra (`a in b` / `b in a`). Isso permite falsos positivos, por exemplo, um artista curto que seja apenas parte do nome de outro. Uma busca de letra errada pode então parecer válida.

**Correção aplicada:** título e artista continuam normalizados (caixa, acentos, pontuação e ruído de edição), mas o artista primário agora precisa ser igual após normalização. Colaborações com `feat.` continuam aceitas porque `primaryArtist()` remove o crédito secundário.

**Regressão adicionada:** nomes parciais como “The Weeknd” e “Week” não podem ser considerados o mesmo artista; “Adele” e “Adele feat. Sam Smith” continuam correspondendo.

### 4.2 Linhas instrumentais e sincronização

O parser LRC preserva linhas com timestamp e texto vazio para representar pausas instrumentais. A limpeza central, porém, descartava todas as linhas cujo texto estivesse vazio. Isso contradizia o próprio contrato do parser e fazia o player perder o ponto em que a linha anterior deveria deixar de ficar ativa.

**Correção aplicada:** a limpeza mantém linhas vazias que tenham timestamp ou palavras temporizadas e continua descartando linhas realmente vazias sem informação temporal.

**Regressão adicionada:** confirma a preservação dos timestamps e que linhas vazias sem timestamp continuam removidas.

### 4.3 Concorrência e provedores

A biblioteca consulta várias fontes em paralelo e mantém um survey por faixa. A seleção dá preferência a letras temporizadas por palavra, depois por linha e, por fim, texto sem sincronização. Atualizações posteriores usam a identidade da faixa antes de substituir o conteúdo exibido.

A consulta simultânea entre provedores é útil para reduzir a espera total, mas cada provedor precisa respeitar seu próprio limite. O LRCLIB documenta intervalo recomendado entre requisições e uso de `Retry-After` quando responde 429.

**Correção aplicada:** apenas as requisições LRCLIB são serializadas globalmente, com intervalo mínimo de 250 ms e bloqueio até o instante indicado por `Retry-After` numérico. Isso preserva a concorrência das outras fontes sem bombardear o LRCLIB em trocas rápidas.

### 4.4 Cobertura atual

O código declara 13 fontes de letras:
1. Arquivo local
2. YouTube Music
3. AMLL
4. Spicy Lyrics
5. Apple/Lossless
6. Better Lyrics
7. Spotify
8. LRCLIB
9. NetEase
10. KuGou
11. Lyrics.ovh
12. Letras.mus.br
13. Genius

Genius e Letras.mus.br foram adicionados recentemente como fallbacks não sincronizados. São scraping de páginas HTML, não APIs estáveis; a extração pode falhar se os sites mudarem sua estrutura ou bloquearem clientes automatizados. Devem ficar depois das fontes mais confiáveis, como estão, e nunca vencer uma resposta sincronizada apenas por chegar primeiro.

### 4.5 Próxima fonte recomendada: Musixmatch

Musixmatch oferece API para pesquisa e letras licenciadas, mas exige registro e chave de API. A chave é credencial privada e não deve ser embutida no APK. A integração deve ficar opcional, com chave configurada pelo usuário ou por backend seguro, após revisão dos termos e limites. Não foi criada uma chave nem habilitada uma chamada sem autorização.

## 5. Comparação de fontes

| Fonte | Identificação | Sincronização | Confiabilidade esperada |
|---|---|---|---|
| Arquivo local/LRC | Arquivo da própria faixa | Linha | Alta quando o arquivo pertence à faixa |
| AMLL | ID Spotify e alternativas | Palavra/TTML | Alta identidade quando há correspondência |
| Apple/Lossless | Título, artista e duração | Palavra/TTML | Boa, sujeito à disponibilidade |
| Better Lyrics | Título, artista e duração | Palavra/TTML | Boa cobertura potencial; endpoint externo |
| LRCLIB | Título, artista e duração | Linha ou texto | Boa fonte aberta; respeitar limites |
| YouTube Music | ID de vídeo/faixa | Texto | Fonte oficial do próprio catálogo, sem timing |
| KuGou/NetEase | Busca por metadados | Variável | Complementar |
| Lyrics.ovh | Busca por metadados | Texto | Complementar |
| Letras.mus.br | Página HTML | Texto | Fallback regional, scraping frágil |
| Genius | Página HTML | Texto | Fallback, scraping frágil |
| Musixmatch | API com chave | Conforme plano/endpoint | Candidato licenciado, sujeito a contrato |

A ordem definitiva deve ser medida por taxa de correspondência correta, cobertura, sincronização, latência e disponibilidade — não apenas por quantidade de provedores.

## 6. Tipografia

Assets identificados em `src/app/src/main/res/font`:
- Inter
- Roboto Flex
- Instrument Serif

`Fonts.kt` declara Inter como família de interface e Instrument Serif para títulos de destaque. O tema também oferece a fonte padrão do sistema. Roboto Flex já está empacotada e é uma candidata forte para uma opção adicional, por ser variável e oferecer controle de peso/largura. Instrument Serif deve continuar restrita a títulos, não ao corpo das letras.

Implementação nesta branch:
- Inter: permanece como padrão da interface.
- Roboto Flex: família variável adicionada a Fonts.kt e aplicada aos leitores animado e clássico de letras.
- Fonte do sistema: continua disponível na preferência existente.
- Instrument Serif: permanece restrita a títulos e elementos editoriais.

A validação visual final ainda deve comparar quebra de linha, alturas e acentos em aparelhos reais.

Antes de adicionar outra família, comparar legibilidade em 14–30sp, acentos/diacríticos, cirílico, japonês e árabe, quebra de linha, altura de linha e tamanho total do APK. Manter licenças OFL junto aos assets.

## 7. Testes e validação recomendados

### Testes unitários
- Identidade com mesma faixa e metadados atualizados.
- Artistas com nomes parecidos, colaborações e acentos.
- Durações diferentes para versões ao vivo/remaster/remix.
- Linhas instrumentais vazias com timestamp.
- Letras com timestamps duplicados, fora de ordem e linhas repetidas.
- Respostas atrasadas após skip rápido.
- Resposta melhor chegando depois da primeira letra.
- Troca manual de fonte sem reverter para a fonte automática.
- 429 com Retry-After e chamadas sequenciais.

### Testes Android reais
- Pular 5–10 faixas rapidamente.
- Alternar Spotify/YouTube Music e retomar do background.
- Abrir/fechar painel de fontes durante carregamento.
- Trocar orientação, bloquear tela e retornar.
- Verificar sincronização com Bluetooth e atraso de saída.
- Testar texto RTL, japonês, cirílico, emoji e acentos.

A suíte atual é JVM; não foram identificados testes instrumentados Android na árvore analisada.

## 8. Distribuição Android

O projeto usa:
- `applicationId`: `dev.shark.dizzer`
- `minSdk`: 26
- `targetSdk`: 35
- Build release minificado com R8
- APK universal com ABIs arm64-v8a e armeabi-v7a no workflow
- Assinatura obrigatória via quatro secrets do GitHub Actions

O workflow atual já validou a etapa de assinatura na execução 52; a falha ocorreu depois, durante compilação Kotlin. A chave existente precisa ser preservada para permitir atualização sobre instalações anteriores. Não publicar APK assinado com chave debug.

## 9. Plano de execução para 0.5

1. Corrigir a compilação Kotlin e o comparador de artista.
2. Preservar pausas instrumentais e limitar chamadas LRCLIB.
3. Executar a suíte JVM e compilar release minificado.
4. Verificar assinatura, ABIs e instalação/upgrade.
5. Atualizar versionName/versionCode para 0.5/5.
6. Publicar `dizzer-universal.apk` apenas após CI verde.

## 10. Referências técnicas

- LRCLIB API e rate limiting: https://lrclib.net/docs
- Compose e fontes variáveis: https://developer.android.com/develop/ui/compose/text/fonts
- Roboto Flex e licença OFL: https://github.com/googlefonts/roboto-flex
- Inter e licença OFL: https://github.com/rsms/inter
- Musixmatch API e credenciais: https://developer.musixmatch.com/
- Genius API: https://lyricsgenius.readthedocs.io/

---

**Status desta auditoria:** correções de código aplicadas em branch separada; relatório estático pronto; build/testes e publicação ainda pendentes. Nenhuma release nova foi publicada nesta etapa.

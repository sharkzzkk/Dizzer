# Auditoria da versão 0.1

A auditoria desta rodada cobre os fluxos de instalação, inicialização, fontes de música, busca, biblioteca, reprodução, letras, efeitos, downloads, autenticação, widgets, Android Auto, atualizador e documentação.

## Verificações executadas

- Revisão estática do manifesto, configuração Gradle, serviços, atividades, workflows e caminhos de assets.
- Verificação automática dos links relativos nos READMEs e em `docs/`.
- Execução dos testes unitários pelo workflow `Build` do GitHub Actions.
- Build universal assinado pelo workflow `Release`, com validação usando `apksigner`.

## Estado do release

A versão permanece em `versionName = "0.1"` e `versionCode = 1`. O canal de distribuição é a release [`v0.1`](https://github.com/sharkzzkk/Dizzer/releases/tag/v0.1), que publica o arquivo `dizzer-universal.apk`.

A assinatura de release é persistente. Instalações anteriores ao reset de 0.1 precisam ser removidas uma vez; atualizações posteriores usam a mesma chave.

## Limites conhecidos

A remoção vocal reduz o componente central comum aos dois canais estéreo. Ela não separa stems por inteligência artificial e o resultado depende da mixagem.

A reprodução do YouTube Music depende de endpoints que podem mudar. A reprodução alternativa do Spotify depende do suporte DRM do WebView e da conta Premium.

A preparação para F-Droid ainda não é uma inclusão aprovada nem uma verificação reprodutível. O documento [`FDROID.md`](FDROID.md) mantém essas pendências explícitas.

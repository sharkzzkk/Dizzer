# Privacidade, permissões e segurança

## Visão geral

O Dizzer é um cliente que se conecta a serviços externos para autenticar contas, pesquisar catálogo, carregar capas/letras e reproduzir conteúdo. Para esses recursos funcionarem, dados de requisição e identificadores de sessão podem ser enviados ao provedor correspondente. O Dizzer não é o operador dos serviços Spotify ou Google e não controla as políticas desses provedores.

Esta página descreve o desenho técnico visível no código 0.1; não é uma auditoria independente nem substitui os avisos de privacidade dos provedores.

## Conexões de rede

Dependendo da fonte e do recurso utilizado, o aplicativo pode comunicar-se com:
- Spotify e serviços relacionados, para autenticação, catálogo, reprodução e Connect.
- YouTube Music/Google, para catálogo, sessão e reprodução.
- Serviços de letras sincronizadas, quando uma consulta de letra é feita.
- GitHub Releases, para consultar atualizações e obter o instalador.
- Serviços auxiliares exigidos por dependências ou recursos opcionais.

O conteúdo efetivo das requisições varia com a ação do usuário e com o backend ativo.

## Permissões Android

A lista exata deve ser consultada em `src/app/src/main/AndroidManifest.xml`.

| Permissão | Finalidade técnica |
| --- | --- |
| INTERNET | Acesso aos serviços de música, imagens, letras e atualização |
| ACCESS_NETWORK_STATE | Verificar conectividade |
| WAKE_LOCK | Manter o dispositivo ativo durante tarefas de mídia permitidas |
| MODIFY_AUDIO_SETTINGS | Integração com a sessão e efeitos de áudio |
| FOREGROUND_SERVICE / MEDIA_PLAYBACK | Reprodução contínua em segundo plano |
| FOREGROUND_SERVICE_DATA_SYNC | Tarefas de sincronização/download/atualização |
| POST_NOTIFICATIONS | Notificação de mídia em versões Android que exigem permissão |
| REQUEST_INSTALL_PACKAGES | Encaminhar instalação de atualização; o Android exige confirmação do usuário |
| READ_MEDIA_AUDIO | Ler áudio local em versões Android recentes |
| READ_EXTERNAL_STORAGE (até API 32) | Compatibilidade para leitura de áudio em versões antigas |

Permissões podem ser condicionais à versão do Android e ao fluxo iniciado. O aplicativo não solicita permissão de câmera para leitura de QR via scanner do Google Play Services.

## Autenticação e credenciais

- A autenticação Spotify e Google é feita nos fluxos específicos do provedor.
- O Client ID Spotify é uma identificação pública de aplicativo; não confunda com Client Secret.
- Nunca envie senha, token, cookie, código OAuth ou arquivo de keystore ao suporte.
- A renovação de tokens deve ser tratada sem expor credenciais em logs.
- Revogue sessões nos painéis oficiais do provedor se suspeitar de acesso indevido.

## Relatórios e logs

Relatórios de falha ajudam a diagnosticar problemas, mas podem conter informações técnicas de execução. Antes de compartilhar, confira o conteúdo e remova identificadores, URLs privadas, cabeçalhos, tokens ou qualquer dado que não queira divulgar.

## Atualizador

O atualizador baixa uma release e solicita ao Android que abra o instalador. A instalação é confirmada pelo usuário no diálogo do sistema; o Dizzer não possui autorização para ignorar essa confirmação.

## Armazenamento e arquivos locais

O acesso a áudio local usa as permissões de mídia do Android. O projeto declara backup Android desativado no manifesto. Isso não substitui o controle do usuário sobre arquivos armazenados por outros aplicativos.

## Segurança responsável

Se encontrar uma vulnerabilidade:
1. Não publique tokens, dados pessoais ou detalhes exploráveis em issue pública.
2. Prepare uma descrição mínima, versão afetada e passos de reprodução não destrutivos.
3. Contate o mantenedor por canal privado disponível no perfil/repositório.
4. Aguarde oportunidade razoável para correção antes de divulgação pública.

## Limites desta documentação

Não afirmamos que o Dizzer é certificado por Spotify, Google, Android ou qualquer provedor. A comunicação com serviços de terceiros está sujeita às políticas, disponibilidade e alterações desses serviços. O uso do aplicativo é por conta e risco do usuário; consulte também os termos e avisos dos respectivos provedores.

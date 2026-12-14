# Manual completo do Dizzer

> Documentação da versão **0.1**. O Dizzer é um cliente Android independente para serviços de música e arquivos locais. A interface e os recursos disponíveis podem variar conforme a fonte, a conta, o aparelho e a versão do serviço remoto.

## Sumário
- [O que é o Dizzer](#o-que-é-o-dizzer)
- [Requisitos e instalação](#requisitos-e-instalação)
- [Primeira configuração](#primeira-configuração)
- [Fontes de música](#fontes-de-música)
- [Navegação e biblioteca](#navegação-e-biblioteca)
- [Player e fila](#player-e-fila)
- [Efeitos e qualidade de áudio](#efeitos-e-qualidade-de-áudio)
- [Letras](#letras)
- [Downloads e modo offline](#downloads-e-modo-offline)
- [Spotify Connect e recursos sociais](#spotify-connect-e-recursos-sociais)
- [Android Auto, widgets e integração Android](#android-auto-widgets-e-integração-android)
- [Aparência e acessibilidade](#aparência-e-acessibilidade)
- [Atualizações](#atualizações)
- [Diagnóstico](#diagnóstico)

## O que é o Dizzer

O Dizzer reúne em um único aplicativo Android a reprodução por Spotify, YouTube Music e arquivos de áudio já presentes no dispositivo. O projeto tem interface nativa em Jetpack Compose, serviço de reprodução em segundo plano, integração com os controles de mídia do Android e um visual baseado em superfícies Liquid Glass.

O Dizzer não é um serviço de streaming, não hospeda o catálogo musical e não fornece contas. A disponibilidade de faixas, vídeos, letras, biblioteca, recomendações e funções de conta depende dos provedores e das permissões da conta conectada.

### O que está incluído na versão 0.1
- Fontes Spotify e YouTube Music, selecionáveis nas configurações.
- Reprodução de arquivos locais compatíveis.
- Busca, início, biblioteca, artistas, álbuns, playlists e rádio, conforme a fonte.
- Fila, controles de reprodução, reprodução em segundo plano e integração MediaSession.
- Letras sincronizadas quando há uma correspondência disponível.
- Velocidade, tom, reverberação e presets de áudio.
- Downloads e cache/offline conforme suporte da fonte e do fluxo de download.
- Temporizador de sono, crossfade e opção de pular silêncio, conforme o caminho de reprodução.
- Android Auto, widgets, picture-in-picture para conteúdo compatível e links de música.
- Interface multilíngue e configurações visuais.

**Não fazem parte da versão 0.1:** remoção de voz, separação vocal, modo karaokê ou controles relacionados. Esses componentes foram removidos do código e da interface.

## Requisitos e instalação

- Android 8.0 (API 26) ou superior.
- Conexão com a internet para catálogo remoto, autenticação, busca, streaming e atualização.
- Espaço livre para o APK, cache e downloads.
- Conta Spotify Premium para reprodução Spotify através do cliente.
- YouTube Music pode ser utilizado sem login para recursos públicos; entrar com Google habilita a biblioteca pessoal suportada.

### Instalar
1. Abra a página [Releases](https://github.com/sharkzzkk/Dizzer/releases).
2. Baixe `dizzer-universal.apk`.
3. Abra o APK no Android.
4. Se solicitado, autorize temporariamente a instalação para a origem usada pelo navegador/gerenciador de arquivos.
5. Confirme a instalação no diálogo do Android e abra o Dizzer.

O APK universal é preparado para as arquiteturas ARM de 32 e 64 bits. Não instale APKs de fontes desconhecidas que não sejam os canais oficiais do projeto.

### Migração da versão anterior à 0.1
A identidade de assinatura foi redefinida na linha 0.1. Uma instalação assinada com a chave anterior não pode ser atualizada por cima. Desinstale a instalação pré-0.1 e instale a 0.1. Faça backup de arquivos pessoais antes de desinstalar. A partir da 0.1, mantenha a mesma assinatura nas versões futuras para permitir atualizações no lugar.

## Primeira configuração

Na primeira abertura, escolha a fonte de música. Essa seleção pode ser alterada nas configurações; ao trocar de fonte, catálogo, biblioteca e autenticação passam a pertencer ao provedor escolhido.

### YouTube Music
- A navegação pública, pesquisa e reprodução compatível podem funcionar sem login.
- O login Google é opcional e serve para acessar dados pessoais disponibilizados pelo serviço, como playlists e biblioteca.
- Se o login expirar, refaça a autenticação nas configurações.
- O serviço pode alterar endpoints, formatos e mecanismos de entrega sem aviso; uma atualização do Dizzer pode ser necessária.

### Spotify
- É necessária uma conta Premium para a reprodução suportada pelo cliente.
- A configuração guiada pede autenticação e, para funções da Web API, o Client ID de um aplicativo criado pelo próprio usuário no [Spotify Developer Dashboard](https://developer.spotify.com/dashboard).
- Crie um aplicativo no painel, configure os dados solicitados pelo assistente do Dizzer e informe o Client ID. Nunca compartilhe Client Secret, senha ou token.
- A disponibilidade da Web API pode depender de limites e políticas aplicados pelo Spotify ao aplicativo cadastrado.
- A sessão pode exigir novo login quando o Spotify revogar ou expirar credenciais.

## Fontes de música

### Spotify
O catálogo e a reprodução usam os componentes de cliente incluídos no projeto. Algumas operações de catálogo/conta usam a Web API configurada pelo usuário. A lista de dispositivos Connect e determinadas operações dependem da conta e do serviço.

### YouTube Music
O aplicativo separa recursos públicos (por exemplo, pesquisa e resolução de streams) dos recursos de biblioteca que exigem sessão Google. A disponibilidade depende da implementação remota e pode mudar.

### Arquivos locais
O Dizzer pode exibir e reproduzir arquivos de áudio disponíveis no armazenamento de mídia Android. A permissão de leitura de áudio é solicitada quando necessária. Arquivos protegidos por DRM, formatos não suportados ou arquivos sem metadados podem não funcionar ou aparecer sem capa/informações.

## Navegação e biblioteca

A navegação apresenta áreas como início, busca, biblioteca e descoberta, conforme o backend selecionado.

- **Início:** prateleiras e recomendações fornecidas pela fonte.
- **Busca:** procure músicas, artistas, álbuns, playlists e outros tipos suportados.
- **Biblioteca:** itens salvos na conta ou no dispositivo.
- **Playlists:** abra, reproduza e, quando permitido pelo provedor, crie, edite ou remova playlists.
- **Artistas e álbuns:** veja catálogo, lançamentos e faixas associadas.
- **Rádio:** inicie uma estação a partir de uma faixa ou contexto quando disponível.
- **Histórico:** itens recentes podem aparecer conforme suporte do backend.

Ações como curtir, seguir, salvar ou editar podem estar indisponíveis em uma fonte ou quando o provedor limita a operação.

## Player e fila

O player exibe a faixa atual, capa ou mídia visual compatível, progresso, controles e acesso à fila. A reprodução é gerenciada por um serviço Android separado da tela; assim, pode continuar quando o usuário troca de aplicativo ou bloqueia a tela.

- **Play/Pause:** inicia ou pausa a faixa atual.
- **Anterior/Próxima:** navega pela fila; o comportamento de anterior pode reiniciar a faixa conforme a posição atual.
- **Seek:** move a posição quando o stream permite busca.
- **Fila:** mostra a sequência de reprodução e permite controlar itens conforme as ações disponíveis.
- **Rádio/Autoplay:** pode sugerir ou iniciar faixas relacionadas ao fim de uma fila.
- **Canvas/vídeo:** quando fornecido pela fonte, conteúdo visual pode acompanhar a música.
- **Picture-in-picture:** disponível para fluxos de vídeo compatíveis.
- **Temporizador:** encerra a reprodução após um intervalo ou no fim da faixa, quando a opção estiver disponível.

### Crossfade e silêncio
O crossfade mistura o final de uma faixa com o começo da seguinte. O resultado depende do formato, do player e da disponibilidade de duração/seek. A opção de pular silêncio reduz trechos silenciosos no final quando o caminho de áudio permite detectar e aplicar a operação.

## Efeitos e qualidade de áudio

O painel de efeitos da versão 0.1 inclui:
- **Velocidade:** altera a velocidade de reprodução.
- **Tom (pitch):** altera a altura tonal, independentemente da velocidade quando o motor de áudio suporta processamento independente.
- **Reverb:** adiciona reverberação ao áudio.
- **Presets:** combina parâmetros, incluindo o preset Slowed + Reverb.
- **Qualidade:** permite escolher qualidade de streaming quando a fonte oferece opções.
- **Normalização:** ajusta diferenças de volume quando suportado.

A disponibilidade e a qualidade do processamento variam entre streaming, player Spotify alternativo, YouTube Music e arquivos locais. Alguns efeitos podem ser ignorados ou limitados em um caminho específico. O Dizzer 0.1 não possui removedor de voz nem separação de stems.

## Letras

O Dizzer procura letras sincronizadas por faixa e fonte. Quando há dados por palavra, o destaque pode acompanhar cada palavra; quando só há timestamps por linha, o destaque acompanha a linha.

- Traduções podem aparecer abaixo do texto original quando o provedor de letras oferece esse conteúdo.
- Pronúncia/romanização pode ser exibida para idiomas e fontes compatíveis.
- Arquivos locais podem usar letras embutidas nas tags ou um arquivo `.lrc` associado.
- O atraso das letras pode ser ajustado para compensar latência de saída, por exemplo em fones Bluetooth.
- Letras podem não existir, estar incorretas ou corresponder a outra gravação. A busca depende de metadados e serviços externos.

Letras são conteúdo fornecido por terceiros ou pelo usuário; a presença de uma letra não significa que o Dizzer detenha seus direitos.

## Downloads e modo offline

Os downloads são organizados pelo aplicativo e dependem do fluxo permitido pela fonte e da disponibilidade de um destino/serviço de download compatível.

- Baixar playlists, álbuns ou faixas quando a ação for oferecida.
- Configurar downloads para Wi-Fi quando essa opção estiver disponível.
- Download automático de itens curtidos quando habilitado.
- Cache de reprodução recente pode permitir acesso temporário offline em determinados caminhos.
- Modo offline restringe a navegação/reprodução ao conteúdo já disponível localmente.

**Importante:** cache não equivale a download permanente. Conteúdo protegido, expirado ou removido pelo provedor pode deixar de tocar. O Dizzer não promete disponibilidade offline de todo conteúdo remoto.

## Spotify Connect e recursos sociais

Em contas e fluxos compatíveis, o Dizzer pode anunciar um dispositivo Connect e permitir transferir ou controlar a reprodução. A disponibilidade depende da sessão, da rede local, da conta e do estado dos dispositivos.

Outras integrações podem incluir Jams, convites por QR, atividade de amigos, créditos, playlists semelhantes e links Spotify. Esses recursos são dependentes do Spotify e podem desaparecer ou mudar sem atualização do Dizzer.

## Android Auto, widgets e integração Android

### Android Auto
O serviço de reprodução expõe uma biblioteca de mídia para sistemas que implementam Android Auto. O que aparece no carro depende da versão do Android Auto, das políticas do aparelho e da instalação. Algumas versões ocultam aplicativos instalados fora da Play Store.

### Widgets e controles do sistema
Widgets oferecem atalhos/controles de reprodução. A notificação de mídia, tela bloqueada, botões de fone e comandos de mídia do sistema são atendidos pela sessão Media3/MediaSession.

### Links
O manifesto declara suporte a links Spotify e compartilhamento de texto para fluxos reconhecidos. O Android pode mostrar um seletor de aplicativo ou exigir que o usuário configure “Abrir por padrão”.

## Aparência e acessibilidade

O visual utiliza componentes Compose e superfícies de vidro com ajustes de desfoque, refração, tonalidade e fosco. Há opções de apresentação mais leve para reduzir o custo visual em aparelhos modestos e superfícies escuras adequadas a telas OLED.

O idioma do aplicativo pode ser selecionado independentemente do idioma geral do Android. A versão 0.1 inclui português, inglês, italiano, espanhol, francês, alemão, russo, turco, hindi, coreano, japonês, vietnamita e chinês simplificado.

## Atualizações

O Dizzer verifica versões publicadas no canal de releases e pode encaminhar o usuário ao instalador do Android. O Android sempre exige confirmação da instalação; o aplicativo não deve instalar silenciosamente.

- Baixe apenas do repositório oficial.
- Não interrompa o instalador enquanto verifica o pacote.
- Se a atualização falhar por incompatibilidade de assinatura, confirme se a instalação é anterior à 0.1.
- Se o APK mais recente não estiver publicado, aguarde a conclusão do workflow de release.

## Diagnóstico

1. Confirme conexão e data/hora automáticas do Android.
2. Atualize o Dizzer pela página Releases.
3. Feche e reabra o aplicativo.
4. Verifique se a sessão da fonte ainda está autenticada.
5. Teste outra faixa para separar problema de catálogo de problema de reprodução.
6. Para arquivos locais, confirme permissão de áudio, formato e presença do arquivo.
7. Se o problema persistir, gere um relatório em **Ajustes → Sobre → Salvar um relatório** e compartilhe-o pelo canal de suporte. Revise o conteúdo antes de enviar; relatórios podem conter dados técnicos da sessão.

Não publique tokens, cookies, senhas, Client Secret, códigos de autenticação ou arquivos privados em issues públicas.

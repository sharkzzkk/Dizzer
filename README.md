<p align="center">
  <img src="docs/dizzer.svg" width="120" alt="Dizzer">
</p>

<h1 align="center">Dizzer</h1>

<p align="center">
  Cliente de música não oficial para Android: <b>Spotify Premium</b> e <b>YouTube Music</b>,
  num visual de vidro líquido (Liquid Glass).
</p>

<p align="center">
  <a href="https://github.com/sharkzzkk/Dizzer/releases/latest/download/dizzer-universal.apk"><b>⬇️ Baixar o APK (universal)</b></a>
  ·
  <a href="https://github.com/sharkzzkk/Dizzer/releases/latest/download/dizzer-arm64-v8a.apk">arm64-v8a</a>
  ·
  <a href="https://github.com/sharkzzkk/Dizzer/releases/latest/download/dizzer-armeabi-v7a.apk">armeabi-v7a</a>
</p>

<p align="center">
  <a href="#instalação"><b>Instalação</b></a> ·
  <a href="#recursos"><b>Recursos</b></a> ·
  <a href="#primeiro-uso"><b>Primeiro uso</b></a> ·
  <a href="#perguntas-frequentes"><b>FAQ</b></a> ·
  <a href="docs/DEVELOPMENT.md"><b>Desenvolvimento</b></a> ·
  <a href="README.en.md"><b>English</b></a>
</p>

| Player | Letras | Efeitos |
| :---: | :---: | :---: |
| ![O player](docs/screenshots/player-2.png) | ![Letras sincronizadas](docs/screenshots/lyrics-2.png) | ![Painel de efeitos](docs/screenshots/effects-2.png) |
| **Artista** | **Álbum** | **Ajustes do vidro** |
| ![Página de artista](docs/screenshots/artist-2.png) | ![Um álbum](docs/screenshots/album-2.png) | ![Ajustes do vidro](docs/screenshots/glass-3.png) |

> Feito a partir do código-fonte de [Lelonio/Square](https://github.com/Lelonio/Square) — todo o crédito aos criadores desse repositório.

---

## Instalação

1. Toque em **[⬇️ Baixar o APK (universal)](https://github.com/sharkzzkk/Dizzer/releases/latest/download/dizzer-universal.apk)**.
2. Abra o arquivo baixado e permita a instalação de fontes desconhecidas, se o Android pedir.
3. Abra o Dizzer e escolha de onde vem a música.

Requer **Android 8.0 ou superior**.

Prefere uma loja? O Dizzer também está na Orion Store:

[![Baixar na Orion Store](https://raw.githubusercontent.com/RookieEnough/Orion-Store/refs/heads/main/assets/orion-badge.png)](https://rookieenough.github.io/Orion-Data/redirect.html?id=sonar)

A ficha da Orion Store ainda usa o identificador externo legado `sonar`. Isso não altera o nome Dizzer exibido no aplicativo.

| Arquivo | Para quem |
| --- | --- |
| [`dizzer-universal.apk`](https://github.com/sharkzzkk/Dizzer/releases/latest/download/dizzer-universal.apk) | Na dúvida, use este. Funciona em todos os celulares, mas é maior. |
| [`dizzer-arm64-v8a.apk`](https://github.com/sharkzzkk/Dizzer/releases/latest/download/dizzer-arm64-v8a.apk) | Quase todo celular dos últimos anos (64 bits). Inclui o Soloist. |
| [`dizzer-armeabi-v7a.apk`](https://github.com/sharkzzkk/Dizzer/releases/latest/download/dizzer-armeabi-v7a.apk) | Celulares antigos de 32 bits. Sem Soloist. |

Todas as versões e as notas de cada uma estão em [Releases](https://github.com/sharkzzkk/Dizzer/releases).

O Dizzer se atualiza sozinho: ele procura versões novas e instala pelo menu de
ajustes. Ele não está na Play Store e não pode estar; veja o [aviso legal](#aviso-legal).

<details>
<summary><b>Os primeiros minutos depois de instalar são mais lentos</b></summary>

O Android demora um pouco para otimizar um app recém-instalado, e até lá a
interface fica visivelmente mais lenta. Para acelerar, abra o app uma vez, deixe
alguns segundos e rode isto com o celular conectado:

```bash
adb shell cmd package compile -m speed-profile -f dev.shark.sonar
```

Rodado antes de abrir o app, o comando não encontra nada para compilar.

</details>

## Recursos

### Duas fontes, um app

- **Spotify ou YouTube Music**, escolhido no primeiro uso e trocável nos
  ajustes. Início, busca, biblioteca e player funcionam igual nos dois.
- **Spotify**: sua própria conta, com playlists, biblioteca e dispositivos
  Connect. Exige Premium.
- **YouTube Music**: o catálogo inteiro e os clipes, sem precisar de conta.
  Entre com o Google para trazer suas playlists, álbuns e artistas seguidos.

### Dois players para o Spotify

- **librespot**, o player aberto, em qualquer celular.
- **Soloist**, o player oficial do Spotify (experimental, celulares de 64 bits):
  FLAC sem perdas, playlists mixadas com transições automix, o DJ do Spotify
  com voz, Jams com amigos, shuffle inteligente e normalização de volume.
  Ative em Ajustes → Reprodução → Áudio → Player; um guia curto faz a
  configuração.
- Músicas baixadas e arquivos locais sempre tocam no librespot, e o Dizzer passa
  de um player para o outro com crossfade. Se o Soloist parar de funcionar, o
  Dizzer volta sozinho para o librespot.

### Player

- A capa ou o vídeo em loop (Canvas) da música atrás dos controles.
- Clipes: troque da música para o vídeo no mesmo lugar, sem perder a fila nem a
  posição, e continue assistindo em picture-in-picture.
- Rádio a partir de qualquer música e reprodução automática de similares
  quando a fila acaba.
- Crossfade entre músicas, com opção de pular o silêncio no final.
- Selo de qualidade (FLAC, OGG, AAC...) com menu para escolher a qualidade.
  Em músicas baixadas mostra o formato e o bitrate reais do arquivo.
- Timer para dormir: de 5 a 60 minutos ou no fim da música, com fade antes de
  parar.

### Efeitos de áudio

- Velocidade e tom, cada um separado, mais reverb.
- Presets: "slowed + reverb" em um toque, em qualquer música.
- Karaokê: abaixe a voz.
- Qualidade de streaming que acompanha a conexão, ou fixa.
- Normalização de volume, de baixo a mais alto.

### Letras

- Letras sincronizadas, palavra por palavra quando existem e linha por linha
  nos outros casos.
- Tradução para o seu idioma embaixo da linha original, e pronúncia em letras
  latinas para músicas em outros alfabetos (pinyin, coreano romanizado, kana).
- Letras para a sua própria música: um arquivo `.lrc` ao lado da faixa (palavra
  por palavra com LRC estendido) ou letra gravada nas tags.
- Atraso da letra, guardado para cada saída de áudio, para fones Bluetooth.

### Biblioteca e descoberta

- Playlists, álbuns, artistas e músicas curtidas. Crie, renomeie e apague
  playlists, adicione e remova músicas, fixe favoritas, siga artistas.
- Um início com prateleiras feitas para você, uma aba **Novidades** com
  lançamentos e paradas, e uma aba **Rádio** com estações, humores e gêneros.
- Busca, com as pesquisas recentes guardadas (deslize uma para remover).
- A música que já está no celular, numa prateleira de Arquivos locais.
- Data de lançamento nos álbuns e no menu da música.

### Offline

- Baixe playlists, álbuns e músicas, das duas fontes. Uma música que está em
  duas playlists é baixada uma vez só.
- Downloads só no Wi-Fi e download automático das músicas curtidas.
- Músicas ouvidas recentemente tocam offline também, pelo cache (Spotify).
- Modo offline: toca só o que está no celular.

### Extras do Spotify

- Um dispositivo **Connect** com o nome do seu celular e "(Dizzer)": mande a
  reprodução para o Dizzer de qualquer outro aparelho e controle seus outros
  dispositivos (fila, pular, teclas de volume) por ele. Passar a reprodução
  entre dois celulares com Dizzer leva a música, a fila e a posição junto.
- Quando a Web API recusa pedidos, curtidas, seguidas, biblioteca, início e
  edição de playlists passam pelos serviços do próprio player do Spotify.
- O que seus amigos estão ouvindo.
- Playlists parecidas no fim de cada playlist.
- Créditos da música: intérpretes, compositores e produtores.
- O que você ouve vai para o seu histórico, como em qualquer outro lugar onde
  você escuta.
- Links do Spotify podem abrir direto no Dizzer.

### Android Auto

- Navegue por playlists e tocadas recentemente, busque por voz, curta uma
  música ou comece uma rádio de dentro do carro.

### Visual e idiomas

- Todos os controles, a barra de abas, o player, as folhas e os menus são
  feitos de um vidro que refrata, com o material do iOS 27 no Android 13 ou
  superior. Desfoque, refração, tom e fosco são ajustáveis, com um modo mais
  leve para celulares mais lentos.
- Páginas em preto puro para telas OLED.
- Treze idiomas: inglês, italiano, espanhol, francês, alemão, português, russo,
  turco, hindi, coreano, japonês, vietnamita e chinês simplificado, escolhidos
  independentemente do idioma do celular.

## Primeiro uso

O Dizzer começa perguntando de onde a música deve vir. Dá para mudar depois nos
ajustes.

- **YouTube Music** toca na hora. Entrar com o Google, nos ajustes, é opcional.
- **Spotify** precisa de uma conta Premium e de alguns minutos de configuração
  guiada: você entra, registra um app gratuito seu no painel de desenvolvedor
  do Spotify e cola o client ID. A busca e outros recursos passam pela Web API
  do Spotify, que limita pedidos por app; com o seu próprio app, o limite é só
  seu. O passo a passo está dentro do app.

## Perguntas frequentes

**O Dizzer não aparece no Android Auto.**
O Android Auto só lista apps instalados pela Play Store. Ative "Fontes
desconhecidas" nas opções de desenvolvedor do Android Auto e o Dizzer aparece.

**Posso usar uma conta gratuita do Spotify?**
Não. Uma conta gratuita consegue entrar, mas o Spotify só transmite para um
cliente como este com Premium. O YouTube Music funciona sem conta nenhuma.

**O Soloist não aparece nos ajustes.**
O Soloist só roda em celulares de 64 bits. Instale o APK `arm64-v8a` ou o
universal; o `armeabi-v7a` não tem Soloist.

**A busca do YouTube Music funciona, mas as músicas não tocam.**
O YouTube muda de tempos em tempos a forma como serve os streams. Atualize
para a última versão, que normalmente é onde está a correção.

**O link de download deu erro 404.**
Esse link só funciona depois que o repositório estiver público e houver uma
release publicada com o APK. Confira [Releases](https://github.com/sharkzzkk/Dizzer/releases)
e [Actions](https://github.com/sharkzzkk/Dizzer/actions): publique/torne público
o repositório e execute **Release → Run workflow** se ainda não houver uma
release com `dizzer-universal.apk`. Um build terminado sem uma release publicada
não cria um link de download público.

## Aviso legal

O Dizzer não é afiliado, apoiado nem conectado ao Spotify ou ao Google. As duas
fontes são usadas de formas que elas não oferecem: o Dizzer reimplementa o
protocolo do Spotify, o que os Termos de Serviço do Spotify proíbem, e lê o
YouTube Music pelos endpoints privados que o próprio cliente web usa. Ele não
pode ser publicado na Play Store e você o usa por sua conta e risco. Não há
garantia de nenhum tipo; veja a licença.

## Créditos e contato

Para fazer este app foi utilizado o código-fonte do projeto
**[Lelonio/Square](https://github.com/Lelonio/Square)**. Todo o crédito aos
criadores desse repositório.

O Dizzer é mantido por **Shark**.

- **WhatsApp**: [+55 98 98156-4948](https://wa.me/5598981564948) para dúvidas, sugestões e relatos de problemas. Se o app fechou ou travou, anexe um relatório em Ajustes → Sobre → Salvar um relatório.

## Projetos de terceiros

| Projeto | Licença | Como é usado |
| --- | --- | --- |
| [librespot](https://github.com/librespot-org/librespot) | MIT | O motor do Spotify. `librespot-core`, `librespot-playback` e `librespot-connect` estão embutidos com patches locais. |
| [Spotify Web Playback SDK](https://developer.spotify.com/documentation/web-playback-sdk) | Termos de Desenvolvedor do Spotify | Reprodução para contas às quais o Spotify recusa as chaves de áudio, pelo app de desenvolvedor do próprio ouvinte. |
| [Metrolist](https://github.com/mostafaalagamy/Metrolist) | GPL-3.0 | O cliente InnerTube, embutido em [`src/innertube/`](src/innertube/) porque não é publicado em nenhum outro lugar. Alimenta a biblioteca do YouTube Music com login. |
| [NewPipeExtractor](https://github.com/TeamNewPipe/NewPipeExtractor) | GPL-3.0 | Busca anônima no YouTube Music e URLs de stream. |
| [lossless.wtf](https://lossless.wtf) | n/d | Letras sincronizadas palavra por palavra, consultado primeiro nas duas fontes. |
| [LrcLib](https://lrclib.net) | n/d | Letras sincronizadas para a fonte YouTube Music, pela API aberta. |
| [Spicy Lyrics](https://github.com/Spikerko/spicy-lyrics) | AGPL-3.0 | A animação das letras, portada para Compose. |
| [Bungee](https://github.com/kupix/bungee) | MPL-2.0 | Esticamento de tempo, baixado na hora do build. |
| [liquid_glass_widgets](https://github.com/sdegenaar/liquid_glass_widgets) | MIT | O material de vidro do iOS 27, com shaders traduzidos do Flutter, sobre o liquid_glass_renderer de Tim Lehmann. |
| [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) | Apache-2.0 | O material de vidro; os componentes do catálogo foram copiados junto com o aviso de licença. |
| [Phosphor Icons](https://phosphoricons.com) | MIT | Todos os ícones do app. |
| [Rive Android](https://github.com/rive-app/rive-android) | MIT | Toca os fundos animados das histórias do Wrapped, buscados no Spotify. |
| [Roboto Flex](https://github.com/googlefonts/roboto-flex) | OFL-1.1 | A fonte das histórias do Wrapped, nos pesos e larguras que elas pedem. |
| [ebur128](https://github.com/sdroege/ebur128) | MIT | Loudness de arquivos locais, para tocarem no mesmo nível das faixas em streaming. |
| librespot-java | Apache-2.0 | O formato dos eventos de escuta, reimplementado a partir do `EventService` em vez de copiado. |
| [go-librespot](https://github.com/devgianlu/go-librespot) e [go-librespot-termux](https://github.com/SEKY443/go-librespot-termux) | GPL-3.0 | Os campos de comando e estado do timer remoto, a checagem de chaves de áudio truncadas e como o DJ do Spotify é resolvido e narrado (serviço de sessão, `client-tts`, metadados da narração), reimplementados a partir das descobertas deles, sem cópia. |

## Compilar do código-fonte

Requisitos, passos de build, assinatura, arquitetura e notas sobre o código
estão em [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md). O projeto Android/Rust/C++
fica em [`src/`](src/).

## Licença

GPL-3.0-or-later. Veja [LICENSE](LICENSE).

A tela de letras,
[`LyricsView.kt`](src/app/src/main/java/dev/shark/sonar/ui/player/LyricsView.kt),
é portada do Spicy Lyrics e continua sob AGPL-3.0, combinada com o resto como
a seção 13 das duas licenças permite.

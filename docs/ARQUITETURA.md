# Arquitetura e código-fonte

Este documento descreve a organização técnica do Dizzer 0.1. Os caminhos são relativos à raiz do repositório.

## Visão em camadas

```text
Jetpack Compose UI
       │
       ▼
MediaController / MediaSession
       │
       ▼
PlaybackService (foreground)
       │
       ▼
MusicBackend (contrato comum)
       ├── SpotifyBackend
       │      └── LibrespotPlayer / Web API / Connect
       ├── YouTubeBackend
       │      └── ExoPlayer / NewPipeExtractor / InnerTube
       └── Local media
```

A interface consulta uma abstração de backend em vez de acoplar cada tela a um provedor. Isso permite compartilhar navegação, estado de reprodução e componentes visuais sem assumir que todos os provedores oferecem os mesmos recursos.

## Tecnologias principais

- **Kotlin:** linguagem predominante da aplicação Android.
- **Jetpack Compose:** interface declarativa.
- **AndroidX Media3:** player, sessão, controles e integração de mídia.
- **Kotlin Coroutines / Flow:** operações assíncronas e observação de estado.
- **Rust + JNI:** núcleo de áudio/librespot integrado ao processo Android.
- **ExoPlayer:** reprodução dos fluxos YouTube Music e formatos compatíveis.
- **NewPipeExtractor:** pesquisa/resolução de conteúdo YouTube público.
- **InnerTube:** operações autenticadas da biblioteca YouTube Music.
- **OkHttp / Retrofit / kotlinx.serialization:** comunicação HTTP e serialização.
- **CMake / Bungee:** integração nativa de processamento temporal.
- **Coil:** carregamento de imagens.
- **Rive:** animações de conteúdo visual quando utilizadas.

As versões efetivas das bibliotecas devem ser conferidas nos arquivos Gradle e locks do repositório; esta página não substitui os manifests de dependências.

## Módulos e diretórios

| Caminho | Responsabilidade |
| --- | --- |
| `src/app/` | Aplicativo Android, interface, serviços, autenticação e reprodução |
| `src/app/src/main/java/dev/shark/dizzer/` | Código Kotlin principal |
| `src/app/src/main/res/` | Strings, temas, ícones e recursos Android |
| `src/app/src/main/AndroidManifest.xml` | Componentes declarados, permissões e intent filters |
| `src/app/src/main/cpp/` | Integração C/C++ e CMake |
| `src/app/src/main/jniLibs/` | Bibliotecas nativas empacotadas |
| `src/app/src/soloist/` | Componentes do caminho experimental Soloist |
| `src/innertube/` | Módulo cliente InnerTube |
| `src/native/` | Código Rust, configuração Cargo e cópias patchadas de crates |
| `src/native/vendor/` | Dependências Rust mantidas localmente com patches |
| `src/native-dsp/` | Fontes de DSP obtidas durante o build |
| `src/tools/` | Ferramentas auxiliares de geração/manutenção |
| `docs/` | Documentação, capturas de tela e material do Pages |
| `.github/workflows/` | Automação de CI, builds e publicação |

## Ciclo de reprodução

1. A interface solicita uma ação ao controlador de mídia.
2. O controlador comunica-se com a sessão de mídia vinculada ao serviço.
3. O serviço delega a operação ao backend ativo.
4. O backend executa a ação no player apropriado.
5. O estado confirmado pelo motor retorna para a sessão e para a interface.

O serviço em primeiro plano mantém a reprodução ativa fora da Activity. A sessão permite integração com notificação, tela bloqueada, fones, Android Auto e controladores externos.

## Backend e contratos

`MusicBackend` funciona como fronteira entre UI e provedores. Operações não suportadas por um backend devem retornar ausência/resultado vazio de forma previsível, em vez de obrigar a interface a conhecer detalhes internos do provedor.

### Spotify
O núcleo de reprodução utiliza librespot com JNI e código Rust. O catálogo/controle de conta usa serviços do cliente e, para operações específicas, Spotify Web API configurada pelo usuário. O player Soloist é um caminho experimental opcional e depende de compatibilidade do aparelho e do ambiente de execução.

### YouTube Music
Recursos públicos e resolução de streams usam NewPipeExtractor. A biblioteca autenticada usa o módulo InnerTube e os dados de sessão. A reprodução é entregue ao ExoPlayer.

### Mídia local
O Android MediaStore fornece os itens disponíveis. O manifesto declara permissões de leitura de áudio, limitadas por versão do Android. Arquivos locais seguem o pipeline de reprodução compatível com o formato.

## Estado e concorrência

- O estado de player deve refletir eventos confirmados pelo motor, não apenas comandos enviados.
- Tokens de acesso/refresh exigem serialização para evitar refresh concorrente.
- Atualizações da fila devem invalidar caches de metadados de forma controlada.
- Operações de rede e leitura de catálogo devem ocorrer fora da thread principal.
- Serviços de reprodução e downloads são separados para não acoplar transferência de arquivos ao ciclo de vida do player.

## Efeitos de áudio

A cadeia de áudio contém efeitos como velocidade, pitch e reverberação conforme o backend. Bungee é obtido de uma tag fixada durante o build e compilado para as ABIs incluídas. O painel de efeitos não contém processamento de remoção vocal, máscara central ou separação de stems na versão 0.1.

## Manifesto e permissões

O manifesto atual declara, entre outras, permissões para:
- Internet e estado da rede.
- Wake lock e configurações de áudio.
- Serviços em primeiro plano para mídia e sincronização.
- Notificações de reprodução no Android recente.
- Instalação de pacotes para o atualizador, sempre sujeita à confirmação do Android.
- Leitura de áudio local.

A lista autoritativa é `src/app/src/main/AndroidManifest.xml`. A presença de uma permissão no manifesto não significa que o aplicativo a utilize para coletar dados para publicidade.

## Build e ABIs

A configuração Gradle fixa compile SDK 37, minSdk 26, targetSdk 35, NDK 28.2.13676358 e versão 0.1 (versionCode 1). O build local padrão compila arm64; o build universal de release inclui arm64 e armeabi-v7a. Builds nativos usam Rust/cargo-ndk e CMake.

Consulte [Desenvolvimento](DEVELOPMENT.md) para instalar toolchains, compilar, testar e assinar.

## Testes e qualidade

Execute os testes unitários com:

```bash
cd src
./gradlew :app:testDebugUnitTest
```

Compile uma variante debug com:

```bash
./gradlew :app:assembleDebug
```

O CI é a referência para os builds automatizados. Um build local bem-sucedido não prova, sozinho, que todos os serviços externos estão operacionais.

## Segurança para contribuidores

- Nunca comite keystore, senha, token OAuth, cookie ou segredo de API.
- Não registre cabeçalhos Authorization nem dados de sessão em logs.
- Não desative validação TLS para contornar erros.
- Trate respostas dos serviços como dados não confiáveis.
- Preserve a chave de assinatura de release; regenerá-la impede atualização de instalações existentes.
- Documente limitações e mudanças de API externa.
- Não declare testes executados se eles não foram executados.

## Componentes de terceiros

O projeto integra software livre e serviços proprietários. A tabela de créditos e licenças do [README](https://github.com/sharkzzkk/Dizzer/blob/main/README.md#projetos-de-terceiros) é o índice inicial; consulte os avisos de cada dependência e os diretórios vendor para os termos aplicáveis.

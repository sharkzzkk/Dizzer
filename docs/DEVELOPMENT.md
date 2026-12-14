# Developing Dizzer

Este documento cobre o ambiente de desenvolvimento, arquitetura, compilação, testes, assinatura e publicação. Para o manual do usuário, consulte [GUIA.md](GUIA.md); para o mapa técnico do código, [ARQUITETURA.md](ARQUITETURA.md).

O projeto vive em `src/`: execute os comandos Gradle a partir desse diretório.

> **Migração 0.1:** a numeração reiniciou em 0.1 e a chave de assinatura foi regenerada. O application ID e namespace continuam `dev.shark.dizzer`. Instalações anteriores a 0.1 precisam ser desinstaladas uma vez. A chave de release da linha 0.1 deve ser preservada em todas as versões seguintes.

## Arquitetura

```text
Compose UI → MediaController → MediaSession
                         ↓
                 PlaybackService
                         ↓
                    MusicBackend
                 /               \
        SpotifyBackend       YouTubeBackend
        librespot / Rust     ExoPlayer
        Web API / Connect    NewPipe / InnerTube
```

O contrato `MusicBackend` separa a interface dos provedores. Recursos ausentes em um backend devem ser representados de forma previsível, sem obrigar telas compartilhadas a conhecerem particularidades do serviço.

Spotify usa o núcleo librespot integrado via JNI e Rust; determinadas operações de conta usam a Web API configurada pelo usuário. YouTube Music usa NewPipeExtractor para operações públicas/resolução e o módulo `src/innertube/` para biblioteca autenticada. A reprodução é entregue ao ExoPlayer.

## Requisitos

- JDK 21 (código Java alvo 17).
- Android SDK platform 37 e build-tools 36.0.0.
- NDK 28.2.13676358 e CMake 3.22.1.
- Rust stable com targets Android.
- cargo-ndk 4.1.2.

```bash
rustup target add aarch64-linux-android armv7-linux-androideabi
cargo install cargo-ndk --version 4.1.2 --locked
sdkmanager --install "ndk;28.2.13676358"
```

## Compilar e testar

```bash
cd src
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

O build local padrão compila arm64. Para incluir todas as ABIs configuradas no projeto durante teste local:

```bash
./gradlew :app:assembleDebug -Pdizzer.allAbis=true
```

O task `cargoBuild` compila o núcleo Rust e copia bibliotecas para `app/src/main/jniLibs`. O fluxo de release compila arm64 e armeabi-v7a e publica um único APK universal.

## Assinatura de release

O build de release usa `keystore.properties` quando presente. O arquivo e o keystore são ignorados pelo Git e nunca devem ser commitados.

```bash
keytool -genkey -v -keystore dizzer-release.jks -keyalg RSA \
        -keysize 2048 -validity 10000 -alias dizzer
base64 -w0 dizzer-release.jks
```

Configure os secrets do GitHub Actions: `SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` e `SIGNING_KEY_PASSWORD`. Guarde backup seguro do keystore. Trocar/perder a chave impede que instalações existentes recebam atualização no lugar.

## Releases

O release atual é `v0.1`, `versionName = "0.1"`, `versionCode = 1`. O artefato distribuído é `dizzer-universal.apk`. Uma execução de workflow só significa publicação concluída quando o job termina com sucesso e o arquivo aparece na página Releases.

## Dependências nativas e fontes

Bungee é obtido em tag fixada durante o build; o núcleo librespot contém patches locais em `native/vendor/`. Não substitua dependências por cópias não auditadas. Atualizações de NewPipeExtractor podem ser necessárias quando mudanças do YouTube afetam extração de streams.

## Notas de engenharia

- Estado de reprodução deve refletir eventos confirmados pelo motor.
- Evite reconstruir a fila em callbacks de posição frequentes.
- Serializar refresh de token evita concorrência com refresh tokens rotativos.
- MediaSession precisa resolver MediaItems enviados por controllers externos.
- Faça rede e I/O fora da thread principal.
- Preserve as ABIs publicadas e o minSdk.
- Nunca exponha Authorization, cookies ou tokens nos logs.
- Não documente funções que não existem no código atual.

## Funcionalidades removidas

Remoção vocal, máscara central, `CentreExtractor`, `VocalAudioProcessor`, controles e UI de karaokê foram removidos na linha 0.1. Não reintroduza referências antigas em documentação, strings ou testes. Letras sincronizadas permanecem como recurso normal de letras; não são o sistema de karaokê removido.

## Documentos relacionados

- [Manual do usuário](GUIA.md)
- [Arquitetura](ARQUITETURA.md)
- [FAQ](FAQ.md)
- [Privacidade e permissões](PRIVACIDADE.md)
- [Contribuir](CONTRIBUIR.md)
- [Auditoria 0.1](AUDIT-0.1.md)
- [Preparação F-Droid](FDROID.md)

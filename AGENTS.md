# AGENTS.md — Dizzer

Instruções para agentes de código trabalhando neste repositório. Leia isto antes de editar qualquer arquivo.

## 1. Regras de ouro

1. **Não compile, não rode testes, não rode lint e não rode Gradle sem autorização explícita do usuário.** Análise estática, leitura, edição e `git diff --check` são permitidos. Uma tentativa interrompida de `:app:testDebugUnitTest` já gerou `src/.gradle/` uma vez; se isso acontecer, remova o cache gerado.
2. **Não faça `git commit`, `git add`, `git push`, tag nem release sem autorização explícita.** Deixe as mudanças no working tree e mostre `git status` ao terminar.
3. **Responda em português (pt-BR)**, de forma direta. Comentários dentro do código seguem o inglês já usado no repositório; documentação em `docs/` e READMEs são em português.
4. **Não documente funções que não existem no código atual.** Se um recurso foi removido, não reintroduza referências em texto, strings, testes ou comentários.
5. **Nunca exponha Authorization, cookies, tokens de refresh, client secret nem tokens de Jam em logs.** Tokens ficam em `EncryptedSharedPreferences` (`auth/TokenStore.kt`).
6. **Mude só o que a tarefa pede.** Não reformate, não renomeie e não "limpe" código ao redor. Preserve ABIs publicadas, `minSdk` e o contrato `MusicBackend`.
7. **Estado de reprodução deve vir de eventos confirmados pelo motor**, não apenas do comando enviado. Não reconstrua a fila em callbacks de posição frequentes. Rede e I/O fora da thread principal.

## 2. Onde trabalhar

A raiz do projeto Gradle é **`src/`**, não a raiz do repositório. Todos os comandos Gradle devem ser executados a partir de `src/`.

| Caminho | Papel |
| --- | --- |
| `src/app/` | App Android: Compose, ViewModels, serviços, auth, playback, download, update |
| `src/app/src/main/java/dev/shark/dizzer/` | Kotlin principal (`ui/`, `data/`, `backend/`, `playback/`, `auth/`, `download/`, `update/`, `widget/`, `nativecore/`) |
| `src/app/src/main/res/` | Strings, temas, drawables e recursos gerados |
| `src/app/src/main/AndroidManifest.xml` | Componentes, permissões, intent filters — fonte autoritativa |
| `src/app/src/main/cpp/` + `src/native/` | JNI, CMake, núcleo Rust/librespot e vendors patchados |
| `src/app/src/soloist/`, `src/soloist/` | Player experimental Soloist (runtime, launcher, seccomp) |
| `src/innertube/` | Módulo InnerTube vendido (fork do Metrolist), biblioteca autenticada do YouTube Music |
| `src/tools/` | Geração de ícones e ferramentas auxiliares |
| `docs/` | GUIA, ARQUITETURA, DEVELOPMENT, FAQ, privacidade, auditoria |
| `.github/` | CI (`build.yml`), release (`release.yml`), action de setup |

`src/innertube/` e os crates sob `src/native/vendor/` são código vendido/patchado. Preserve o pacote `com.metrolist.innertube` e as razões dos patches locais: diff com upstream é parte do fluxo de manutenção.

## 3. Comandos (somente quando autorizado)

```bash
cd src
./gradlew :app:assembleDebug               # build local padrão: arm64
./gradlew :app:assembleDebug -Pdizzer.allAbis=true   # arm64 + armeabi-v7a + universal
./gradlew :app:assembleDev -Pdizzer.allAbis=true     # build de trabalho, sem shrinker
./gradlew :app:testDebugUnitTest            # suíte JVM
./gradlew lint                              # lint sob demanda (checkReleaseBuilds=false)
```

Wrapper: Gradle 9.3.0. O build normal depende do task `cargoBuild`, que cross-compila o núcleo Rust para os ABIs escolhidos e copia as libs para `jniLibs`; antes do CMake, o task de DSP clona o tag `v2.4.24` do Bungee — sem rede/git o build falha. Toolchain necessária: JDK 21, Android SDK platform 37.0 e build-tools 36.0.0, NDK `28.2.13676358`, CMake 3.22.1, Rust stable com targets Android e `cargo-ndk` 4.1.2. Release assina com `keystore.properties` quando presente; sem ele, cai para a chave de debug — nunca distribua esse APK.

Ícones e alguns recursos são gerados: `cd src && python3 tools/icon.py`. O CI valida os assets gerados antes de compilar.

## 4. Stack e versões

Kotlin 2.3.21 / JVM 17, Gradle 9.3.0, AGP 8.13.2, Compose BOM 2026.06.01, Navigation Compose 2.8.5, Media3 1.11.1, Coroutines 1.9.0, OkHttp 4.12.0, Retrofit 2.11.0, kotlinx.serialization 1.7.3, Ktor 3.5.2. Versões autoritativas: `src/gradle/libs.versions.toml`.

Destaques: Jetpack Compose + Material3, Media3 (ExoPlayer/MediaSession) com decodificador Jellyfin FFmpeg 1.9.0+1, NewPipeExtractor `v0.26.4` (catálogo/streams públicos), MetrolistExtractor (usado pelo `:innertube`, biblioteca autenticada), Rive, Coil, Palette, Reorderable, Phosphor icons, backdrop (vidro líquido), androidx.javascriptengine (solver de desafios de stream autenticado), androidx.security.crypto, Timber, zxing + play-services-code-scanner (Jam), Firebase/Google code scanner.

`compileSdk = 37`, `minSdk = 26`, `targetSdk = 35`, `applicationId/namespace = dev.shark.dizzer`, `versionCode = 3`, `versionName = "0.3"`.

## 5. Arquitetura

```text
Compose UI (screens/sheets)
   → callback / ViewModel (MainViewModel, DizzerApp)
   → MediaController / MediaSession
   → PlaybackService (foreground)
   → MusicBackend
        ├── SpotifyBackend → librespot (JNI/Rust), Web API, Connect, Soloist
        ├── YouTubeBackend → ExoPlayer, NewPipeExtractor, InnerTube
        └── Local media → MediaStore
```

- `MusicBackend` é a fronteira entre UI e provedor. Recurso ausente deve ter resultado previsível, sem obrigar telas compartilhadas a conhecerem o provedor.
- `DizzerApp.kt` é a árvore de navegação/Compose principal; `MainActivity.kt` detém a conexão com `PlaybackService` e trata deep links.
- `PlaybackService.kt` possui a fila, o autoplay, crossfade, efeitos e handoff entre engines. `AutoplayRetry.kt` guarda a regra de retry do autoplay.
- `data/Catalog.kt`, `SpotifyLink.kt`, `Jam.kt`, `SpotifyPodcasts.kt` e `PlaylistScreen.openLinkOf()` concentram URIs e links.
- `auth/TokenStore.kt` serializa refresh com mutex e emite `_sessionLost` quando a sessão morre; `auth/SpotifyOAuth.kt` faz OAuth com PKCE S256 + `state` e callback loopback.
- `update/` procura, baixa e instala APKs via `PackageInstaller`; `download/` delega ao app `com.deniscerri.ytdl`.
- Serviços/receivers internos são `exported="false"`; `MainActivity`, `PlaybackService`, `MediaButtonReceiver` e receivers de widget são exportados — mexa no manifest com cuidado.

### YouTube Music

- `backend/youtube/YouTubeBackend.kt` é o contrato do provedor. Prefixos canônicos: `ytmusic:playlist:`, `ytmusic:artist:`, `ytmusic:album:`; `isStation()` identifica rádios.
- Catálogo público e resolução de stream: NewPipeExtractor. Biblioteca autenticada (playlists/seguidos do Google): módulo `:innertube` + sessão do usuário.
- Reprodução: ExoPlayer (`media3-exoplayer`, DASH/HLS e decodificador ffmpeg para áudio).
- UI consome URIs `ytmusic:` em busca, home, biblioteca, detalhe de playlist/álbum/artista, player, vídeo/PiP, letras, rádio, downloads.
- `ui/library/PlaylistScreen.kt:openLinkOf()` mapeia `ytmusic:artist:` → `music.youtube.com/channel/<id>` e `ytmusic:album:`/`playlist:` → `playlist?list=<id>`. `ui/DownloadHandoff.kt:CatalogPlaylist.openLink()` é a referência paralela — mantenha os dois consistentes.

## 6. Convenções observadas

- Kotlin idiomático, `val` por padrão, coroutines/Flow com `viewModelScope`/`lifecycleScope` e `Dispatchers.IO` para rede.
- Comentários explicam **por que** a decisão existe (histórico, bug evitado, limitação da API), não o que o código faz. Preserve esse tom ao editar.
- Não há ktlint, detekt ou spotless configurados: não invente tarefa de formatação. Siga o estilo ao redor e use `git diff --check`.
- Textos de UI vêm de `res/values/strings.xml`; use `stringResource(R.string....)` em Compose e adicione a string nova em `values/` quando necessário.
- Nomes de IDs de achados/tarefas (quando usados): `SEC-`, `OPT-`, `TST-`, `TRC-` com número sequencial.
- Métodos pequenos e locais; evite criar abstrações ou arquivos novos sem necessidade. `AutoplayRetry.kt` é um exemplo de lógica extraída para ser testável sem Media3.
- Erros de rede são tratados com `runCatching`/`getOrNull()` e log via `android.util.Log` ou Timber — nunca engula silenciosamente um erro que muda o estado do app.

## 7. Testes

- Suíte JVM em `src/app/src/test/java/dev/shark/dizzer/`: `backend/lyrics/`, `data/` (inclui `YouTubeListeningTest`), `playback/` (`PlayQueueTest`, `PlaybackSyncTest`, `AutoplayRetryTest`), `update/UpdaterVersionTest`, `ui/glass/`. Não há `androidTest`, testes instrumentados nem testes Rust na suíte padrão.
- JUnit 4 (`org.junit.Test`, `org.junit.Assert`). `org.json:json` está disponível para testes JVM porque `android.jar` só tem stubs.
- Testes devem provar o critério de aceite da mudança, não apenas existir. Ao corrigir um bug, adicione ou ajuste o teste que o pegaria.
- Não execute a suíte sem autorização (regra 1).

## 8. Armadilhas específicas

- **ABIs:** o build local só compila arm64 de propósito; `-Pdizzer.allAbis=true` custa uns 2 min a mais. O APK universal exclui x86/x86_64 (sem núcleo Rust para eles).
- **Build `dev`:** é release sem shrinker, `BuildConfig.DEBUG = false`, mas com `VERBOSE_LOG` e `GLASS_FLAGS` ligados. Use para medir UI sem o custo do R8.
- **Bungee:** o DSP de stretch é buscado da GitHub durante o build (`v2.4.24`) e usado pelo CMake; falha de rede/git quebra a compilação.
- **Release:** a tag `v*` precisa bater com `versionName`; o workflow publica só `dizzer-universal.apk` e se recusa a publicar build assinado com chave de debug.
- **Recursos gerados:** ícones vêm de `tools/icon.py`; não edite os PNGs diretamente.
- **NewPipeExtractor envelhece rápido:** versão antiga ainda busca, mas falha ao resolver stream ("The page needs to be reloaded"). Antes de culpar o código, confira a versão em `libs.versions.toml`.
- **Soloist:** experimental, 64 bits, depende de runtime próprio. Nunca faça o caminho librespot depender dele.
- **Notificações:** `POST_NOTIFICATIONS` só tem efeito no Android 13+; o app pede em Ajustes uma vez (`SettingsScreen.kt`) e oferece uma linha para permitir depois.
- **Foreground services:** no Android 14+ informe o tipo (`ServiceCompat.startForeground` + `FOREGROUND_SERVICE_TYPE_DATA_SYNC`), como `DownloadService` e `UpdateService` fazem.
- **Deep links:** `MainActivity.takeLink()` trata widget, `ACTION_SEND`, `ACTION_VIEW`. Links de Jam ficam pendentes até confirmação (dialog em `setContent`).
- **Idioma:** `README.md` e `docs/` em português; `README.en.md` é a versão em inglês. Comentários de código em inglês.

## 9. Fluxo recomendado para uma mudança

1. Leia o código ao redor e as referências (`rg`, `sed`, `nl`) antes de editar.
2. Faça edições pontuais com `edit`/`write`; se criar arquivo novo, siga o pacote e o estilo existentes.
3. Rode `git diff --check` e examine `git diff` procurando referências quebradas, escopo errado e imports faltando.
4. Atualize strings e testes relacionados.
5. Mostre `git status --short` e explique o que mudou em português.
6. Só rode build/test se o usuário pedir explicitamente; só commite/pushe se pedir explicitamente.

## 10. Documentação relacionada

- `docs/DEVELOPMENT.md` — ambiente, build, assinatura, release
- `docs/ARQUITETURA.md` — camadas, módulos, contratos
- `docs/GUIA.md` — manual do usuário (use para confirmar se um recurso existe)
- `docs/AUDIT-0.1.md` — auditoria prévia
- `README.md` / `README.en.md` — visão do produto e recursos declarados

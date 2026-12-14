# Contribuir com o Dizzer

Obrigado pelo interesse em melhorar o Dizzer. Este guia descreve um fluxo de contribuição seguro e reproduzível.

## Antes de começar
- Leia [Arquitetura](ARQUITETURA.md) e [Desenvolvimento](DEVELOPMENT.md).
- Confira issues abertas e evite duplicar trabalho.
- Identifique se a mudança é UI, backend, reprodução, build, documentação ou integração externa.
- Não prometa compatibilidade com um serviço externo sem teste.

## Ambiente
Consulte [DEVELOPMENT.md](DEVELOPMENT.md) para JDK, Android SDK, NDK, Rust, cargo-ndk e comandos de build. Execute comandos Gradle a partir de `src/`.

## Fluxo sugerido
1. Crie uma branch a partir de `main`.
2. Faça uma alteração pequena e focada.
3. Atualize testes e documentação quando o comportamento mudar.
4. Execute `./gradlew :app:testDebugUnitTest`.
5. Execute `./gradlew :app:assembleDebug`.
6. Revise o diff e remova logs temporários.
7. Abra um Pull Request com motivação, resumo, testes e limitações.

## Diretrizes de código
- Respeite os padrões Kotlin, Compose, coroutines e Media3 existentes.
- Não bloqueie a thread principal com rede, I/O ou processamento pesado.
- Não mantenha duas fontes de verdade para o estado do player.
- Trate indisponibilidade de recursos por backend de forma explícita.
- Preserve compatibilidade com minSdk 26 quando possível.
- Mantenha recursos e strings localizados.
- Evite registrar conteúdo privado ou credenciais.
- Fixe versões de ferramentas/dependências quando a estabilidade do build exigir.

## Alterações de reprodução
A reprodução é sensível a concorrência, lifecycle e estado do motor. Teste play/pause, seek, próxima/anterior, fila, troca de backend, saída Bluetooth, bloqueio de tela e interrupções. Não assuma que o comando enviado foi aplicado: observe o evento confirmado pelo player.

## Alterações nativas
Mudanças Rust/JNI/CMake devem considerar as ABIs publicadas, NDK, targets Rust e bibliotecas empacotadas. Verifique o APK final e não inclua binários locais sem necessidade.

## Segurança e segredos
Nunca inclua keystore, senha, token, cookie, Client Secret ou dados privados. Use secrets do GitHub Actions para automação. Não altere a chave de assinatura de release: perder ou trocar a chave impede atualizações no lugar para instalações existentes.

## Documentação
Mantenha README, páginas Pages, FAQ e documentos técnicos alinhados ao comportamento real. Não documente funcionalidades removidas como se estivessem disponíveis. Indique claramente o que foi testado, o que é experimental e o que depende de serviços externos.

## Issues
Inclua:
- versão do Dizzer e origem de instalação;
- Android e modelo do dispositivo;
- backend e player selecionados;
- passos reproduzíveis;
- resultado esperado e observado;
- relatório/logs sanitizados, se necessário.

## Licenças
Respeite as licenças do projeto e de cada dependência. Ao adicionar uma biblioteca, registre origem, versão, licença e modificações. Consulte os arquivos LICENSE e avisos existentes antes de redistribuir código.

# Auditoria da versão 0.1

Este documento registra o escopo técnico e as limitações documentadas para a versão 0.1. Não substitui testes de regressão em cada dispositivo nem auditoria independente de segurança.

## Escopo
A revisão abrange manifesto, configuração Gradle, serviços, autenticação, backends de música, reprodução, letras, efeitos, downloads, widgets, Android Auto, atualizador, dependências e documentação.

## Identidade e distribuição
- `applicationId`: `dev.shark.dizzer`.
- `versionName`: `0.1`.
- `versionCode`: `1`.
- APK de distribuição: `dizzer-universal.apk`.
- A assinatura de release deve permanecer persistente a partir de 0.1.
- Instalações anteriores ao reset de assinatura precisam ser removidas antes de instalar 0.1.

## Recursos documentados
Spotify, YouTube Music, mídia local, player em segundo plano, MediaSession, fila, efeitos de velocidade/pitch/reverb, letras sincronizadas, biblioteca, downloads/cache, Connect e Android Auto quando suportados pelo backend e ambiente.

## Remoção de sistemas vocais
A versão 0.1 não contém remoção de voz, máscara central, separação vocal, modo karaokê, controles ou processadores associados. Foram removidas implementações, UI, testes e documentação antiga relacionada. Letras sincronizadas continuam como recurso independente de letras.

## Limitações conhecidas
- YouTube Music depende de endpoints e mecanismos remotos sujeitos a alterações.
- Recursos Spotify dependem da conta, Premium, autenticação, limites da Web API e disponibilidade do serviço.
- O player Soloist é experimental e condicionado a compatibilidade do dispositivo.
- Android Auto e execução em segundo plano variam conforme Android, fabricante e políticas de instalação.
- Cache offline não garante disponibilidade permanente de catálogo remoto.
- Preparação para F-Droid não equivale a aprovação ou build reproduzível validado.

## Verificação
Os testes e builds devem ser conferidos nos workflows atuais do GitHub Actions. Não considere uma compilação concluída até que o workflow termine e o artefato esperado esteja disponível. Consulte [Actions](https://github.com/sharkzzkk/Dizzer/actions) e [Releases](https://github.com/sharkzzkk/Dizzer/releases).

## Documentos
- [Manual do usuário](GUIA.md)
- [Arquitetura](ARQUITETURA.md)
- [FAQ](FAQ.md)
- [Desenvolvimento](DEVELOPMENT.md)
- [Privacidade](PRIVACIDADE.md)

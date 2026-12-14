# Perguntas frequentes e solução de problemas

## Instalação e atualizações

### Qual Android é necessário?
Android 8.0 ou superior (API 26).

### O Android bloqueou o APK. O que faço?
Use o APK obtido na página Releases do repositório oficial. Autorize a instalação para a origem escolhida somente se você confia nela e confirme a instalação no diálogo do sistema.

### Por que não consigo atualizar uma versão antiga?
A assinatura foi redefinida na migração para 0.1. Instalações pré-0.1 precisam ser desinstaladas uma vez. Versões posteriores devem manter a mesma chave de release.

### O link do APK está indisponível.
Confira se existe uma release publicada com o arquivo `dizzer-universal.apk`. Um workflow de compilação ainda em andamento não significa que o pacote já foi publicado.

## Spotify

### Preciso de Premium?
Sim, para reprodução Spotify pelo cliente.

### Por que o Dizzer pede Client ID?
Algumas funções usam a Spotify Web API. O assistente orienta a registrar um aplicativo no painel oficial e informar o Client ID. Não envie senha ou Client Secret ao suporte.

### O Spotify conecta, mas não reproduz.
Confirme Premium ativo, sessão válida, rede, disponibilidade da faixa e compatibilidade do player selecionado. Tente trocar para o player padrão nas configurações se o caminho Soloist experimental apresentar falha.

### Connect não encontra meu celular.
Verifique se ambos os dispositivos estão na mesma rede, se a sessão Spotify está ativa e se o sistema não restringe atividade em segundo plano. Redes isoladas, VPNs e roteadores com isolamento de clientes podem impedir descoberta.

## YouTube Music

### Preciso entrar com Google?
Não para todos os recursos públicos. Login é necessário para biblioteca pessoal e recursos que dependem da sessão.

### A pesquisa funciona, mas a música não toca.
Atualize o Dizzer, teste outra faixa e tente novamente mais tarde. A entrega de streams depende de mecanismos remotos que podem mudar.

### Minha biblioteca não aparece.
Confirme login e sessão Google. Saia e entre novamente se a sessão expirou. Alguns itens podem não ser expostos pela interface remota usada pelo aplicativo.

## Reprodução e áudio

### A música para quando fecho a tela?
A reprodução é gerenciada por serviço de mídia. Verifique a notificação de reprodução e as configurações de bateria do fabricante; alguns sistemas encerram processos em segundo plano agressivamente.

### O efeito de velocidade/pitch não está disponível.
Nem todo backend ou formato suporta a mesma cadeia de DSP. A disponibilidade depende do player ativo e do tipo de stream.

### O reverb não funciona em todos os dispositivos.
Efeitos de áudio podem depender da sessão e implementação de áudio Android. Teste outra saída e reinicie a reprodução.

### O Dizzer tem removedor de voz ou karaokê?
Não. Remoção de voz, máscara central e interface de karaokê foram removidas do produto e do código na linha 0.1.

### Por que a qualidade do áudio varia?
A qualidade depende da fonte, plano, faixa, rede, codec, configurações e caminho de reprodução. Um rótulo de formato não garante que todos os provedores entreguem o mesmo master.

## Letras

### Não aparecem letras.
Nem todas as faixas têm letras disponíveis. Confira nome da faixa/artista, rede e fonte. Letras sincronizadas dependem de bases externas e metadados correspondentes.

### A letra está atrasada.
Ajuste o atraso de letras nas configurações de reprodução. Bluetooth pode adicionar latência variável.

### Posso usar arquivos LRC?
O player pode ler arquivos LRC associados a arquivos locais quando os metadados e o caminho correspondem. LRC estendido permite timestamps por palavra quando suportado.

## Downloads e offline

### Uma faixa baixada não toca offline.
O cache pode expirar ou o provedor pode exigir validação online. Verifique se o item foi realmente salvo pelo fluxo de download e se o arquivo permanece disponível.

### O modo offline não mostra minha biblioteca inteira.
O modo offline limita os itens aos dados e arquivos que já estão disponíveis localmente; não replica todo o catálogo remoto.

## Android Auto e widgets

### O Dizzer não aparece no Android Auto.
A visibilidade depende da versão do Android Auto e das políticas do aparelho. Em alguns dispositivos, aplicativos instalados fora da Play Store são ocultados. Se a opção “Fontes desconhecidas” existir nas opções de desenvolvedor do Android Auto, habilite-a e reinicie o Android Auto.

### Os botões do widget não atualizam.
Remova e adicione o widget novamente, confirme que o app não foi restringido pelo sistema e abra o Dizzer uma vez após atualizar.

## Desempenho e relatórios

### A interface está lenta logo após instalar.
O Android pode otimizar o aplicativo em segundo plano. Abra-o, aguarde alguns instantes e teste novamente. Em aparelhos modestos, reduza desfoque/refração e efeitos visuais.

### Como envio um bug report?
Use **Ajustes → Sobre → Salvar um relatório** e compartilhe o arquivo com o mantenedor. Leia o relatório antes de enviar e remova dados privados. Não publique tokens, cookies, senhas ou segredos.

### Onde peço ajuda?
Abra uma issue no [GitHub](https://github.com/sharkzzkk/Dizzer/issues) com versão do app, versão Android, modelo do aparelho, fonte, passos para reproduzir e resultado esperado/observado. Inclua logs sanitizados.

## Limitações conhecidas
- Serviços externos podem alterar APIs, endpoints, autenticação e formatos de stream.
- Recursos variam por fonte e conta.
- O projeto não controla disponibilidade de catálogo, letras, recomendações ou serviços remotos.
- Android Auto e execução em segundo plano dependem de políticas do fabricante.
- A preparação para F-Droid não significa inclusão aprovada ou build reproduzível.

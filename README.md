# Astra Mobile 1.2 — núcleo local persistente

Projeto Android em Kotlin + Jetpack Compose, preparado para abrir no Android Studio.

## Implementado nesta entrega
- Interface Android em tema escuro/roxo com Início, Conversar, Tarefas, Evolução e Ajustes.
- Tarefas persistidas localmente.
- Memórias explícitas e preferências de comunicação persistidas no aparelho.
- Histórico de conversa persistente (últimas 100 mensagens).
- Comandos locais no chat:
  - `adicionar tarefa: estudar`
  - `criar tarefa: revisar orçamento`
  - `minhas tarefas`
  - `lembrar: minha prioridade é concluir o projeto`
  - `ajuda`
- Área de privacidade e opção de apagar os dados locais.
- Sem acesso oculto a contatos, localização, microfone, acessibilidade ou outros aplicativos.

## Estado real das capacidades
Esta versão é um **protótipo funcional local**, não um assistente de IA completo. O chat executa comandos simples no próprio aparelho; ainda não há conexão com um modelo de IA, reconhecimento de voz, notificações, agenda ou execução em segundo plano. Não é correto apresentar essas funções como prontas.

## Arquitetura evolutiva planejada
- `core`: identidade, preferências, segurança e ciclo de vida.
- `memory`: armazenamento, busca, exportação e exclusão.
- `assistant`: interface de conversa e provedor de IA.
- `skills`: capacidades independentes (tarefas, agenda, voz etc.).
- `updates`: verificação de versão, changelog e fluxo de instalação aprovado pelo Android.

O aprendizado atual limita-se às preferências e memórias que o usuário decide salvar. Novos recursos serão distribuídos por atualizações verificadas; o aplicativo não altera nem substitui seu próprio código silenciosamente. Quando houver IA remota, as credenciais ficarão em um backend seguro, nunca embutidas no APK.

## Como gerar o APK
1. Instale o Android Studio em um computador.
2. Abra a pasta `AstraMobile` (não apenas o arquivo ZIP).
3. Aguarde a sincronização do Gradle e instale o SDK Android 35 se solicitado.
4. Selecione **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. O APK de depuração será gerado em `app/build/outputs/apk/debug/app-debug.apk`.

Requisitos configurados: Android Gradle Plugin 8.7.3, Kotlin 2.0.21, compileSdk 35 e minSdk 26 (Android 8.0+). A compilação não foi executada neste ambiente; portanto, o APK ainda precisa ser gerado e testado no Android Studio.

## Próxima prioridade para disponibilização
1. Compilar e corrigir qualquer incompatibilidade encontrada no Android Studio.
2. Conectar IA via backend protegido.
3. Implementar voz com permissão explícita.
4. Adicionar notificações e agenda como módulos opcionais.
5. Preparar assinatura de versão de lançamento e testes em aparelho físico.

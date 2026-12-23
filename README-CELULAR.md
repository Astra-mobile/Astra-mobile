# ASTRA MOBILE 1.3 — edição preparada para fluxo 100% pelo celular

## O que esta versão realmente faz
- Aplicativo Android em Kotlin + Jetpack Compose.
- Interface roxa com Início, Conversar, Tarefas, Evolução e Ajustes.
- Tarefas, memórias escolhidas pelo usuário, preferências e histórico salvos localmente.
- Comandos locais no chat: `adicionar tarefa: ...`, `minhas tarefas`, `lembrar: ...` e `ajuda`.
- Sem acesso oculto a contatos, microfone, localização ou outros aplicativos.

**Limite atual:** o chat ainda não está conectado a um modelo de IA. Voz, agenda, notificações e automações ainda não estão implementadas. Este pacote é o código-fonte; não é um APK já compilado.

## Gerar o APK usando somente o celular (GitHub Actions)

Você precisará de uma conta GitHub e do navegador do celular. Não é necessário instalar Android Studio.

1. Extraia este ZIP no celular.
2. No navegador, entre em https://github.com/new e crie um repositório vazio chamado `astra-mobile` (pode ser privado).
3. No repositório, escolha **Add file > Upload files** e envie o conteúdo da pasta `AstraMobile` (incluindo a pasta oculta `.github`; se o seletor não mostrar arquivos ocultos, use o app GitHub ou um gerenciador que permita selecionar `.github/workflows/build-apk.yml`).
4. Faça **Commit changes** na branch `main`.
5. Abra a aba **Actions**, selecione **Build Astra APK** e toque em **Run workflow** se a execução não iniciar automaticamente.
6. Aguarde a execução ficar verde. Abra a execução concluída, desça até **Artifacts** e baixe `Astra-Mobile-1.3-debug`.
7. Extraia o ZIP do artefato; dentro estará `app-debug.apk`. Toque nele para instalar. O Android poderá pedir autorização para instalar apps dessa origem.

## Se o envio de arquivos ocultos for difícil
Crie primeiro as pastas `.github` e `workflows` no repositório pelo GitHub e adicione o arquivo `build-apk.yml` com o conteúdo que está neste pacote. Depois envie o restante do projeto e execute o workflow.

## Atualizações
Cada nova versão do código pode ser enviada pelo celular ao mesmo repositório. O workflow recompila o APK e publica um novo artefato. Por segurança, o app não baixa nem instala código sozinho; a instalação de atualizações continua sob controle do usuário.

## Requisitos técnicos
- Android Gradle Plugin 8.7.3
- Gradle 8.9
- Java 17
- compileSdk 35 / minSdk 26 (Android 8.0+)

## Próximas entregas de desenvolvimento
1. Validar compilação e corrigir erros encontrados.
2. Conectar um backend de IA com credenciais protegidas (não colocar chave de API dentro do APK).
3. Implementar voz com permissão explícita.
4. Implementar notificações e agenda como módulos opcionais.
5. Preparar versão assinada de lançamento.

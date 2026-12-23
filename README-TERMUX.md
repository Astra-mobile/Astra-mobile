# ASTRA MOBILE 1.4 — desenvolvimento pelo Android com Termux + GitHub

## Estado real desta versão
- App Android em Kotlin + Jetpack Compose.
- Interface roxa com Início, Conversar, Tarefas, Evolução e Ajustes.
- Tarefas, memórias escolhidas, preferências e histórico salvos localmente.
- Comandos locais no chat: `adicionar tarefa: ...`, `minhas tarefas`, `lembrar: ...` e `ajuda`.
- Não acessa contatos, microfone, localização ou outros apps de forma oculta.
- Workflow GitHub Actions para compilar e disponibilizar o APK de depuração.

**Importante:** o chat ainda não está conectado a um modelo de IA. Voz, agenda, notificações e automações ainda não estão implementadas. Este ZIP contém código-fonte, não um APK compilado.

## Estratégia de compilação pelo celular
O desenvolvimento, edição, versionamento e acionamento da compilação são feitos no Android usando Termux. A compilação Android em si roda nos servidores do GitHub Actions, que já fornecem Java e Android SDK. Isso evita instalar um Android SDK pesado e ferramentas não oficiais no celular.

## 1. Criar o repositório GitHub
1. No navegador do celular, acesse https://github.com/new.
2. Crie um repositório chamado `astra-mobile`. Pode ser privado.
3. Não marque para criar README, licença ou `.gitignore` (deixe vazio).

## 2. Instalar Termux
Instale Termux por uma fonte oficial confiável, preferencialmente F-Droid ou GitHub oficial do projeto. Abra o Termux e execute:

```bash
pkg update -y && pkg upgrade -y
pkg install -y git gh nano openssh curl unzip
```

Extraia o ZIP do projeto para uma pasta acessível no Termux. Se estiver em Downloads:

```bash
termux-setup-storage
cd ~/storage/downloads
unzip AstraMobile-1.4-Termux.zip
cd AstraMobile
```

O nome exato do ZIP pode variar conforme o gerenciador de arquivos. Se necessário, mova a pasta `AstraMobile` para `$HOME` e entre nela.

## 3. Autenticar GitHub
Execute:

```bash
gh auth login
```

Escolha GitHub.com, HTTPS e autenticação pelo navegador. Não compartilhe token, senha ou código de autenticação no chat.

## 4. Publicar e compilar
Dentro da pasta que contém `app/`, `build.gradle.kts` e `scripts/`, execute:

```bash
bash scripts/publicar.sh SEU_USUARIO/astra-mobile
```

Troque `SEU_USUARIO` pelo seu nome de usuário do GitHub. O script cria o repositório Git local, envia os arquivos e solicita a compilação do APK no GitHub Actions.

Se preferir, faça manualmente:

```bash
git init -b main
git add .
git commit -m "Astra Mobile 1.4"
git remote add origin https://github.com/SEU_USUARIO/astra-mobile.git
git push -u origin main
gh workflow run build-apk.yml --repo SEU_USUARIO/astra-mobile --ref main
```

## 5. Acompanhar e baixar o APK
No Termux:

```bash
gh run list --repo SEU_USUARIO/astra-mobile
gh run watch --repo SEU_USUARIO/astra-mobile
gh run download --repo SEU_USUARIO/astra-mobile --name Astra-Mobile-1.4-debug
```

Ou no navegador: repositório > Actions > execução concluída > Artifacts > `Astra-Mobile-1.4-debug`. Baixe e extraia o ZIP do artefato; o arquivo será `app-debug.apk`.

O Android poderá pedir autorização para instalar aplicativos dessa origem. Só instale APK gerado pelo seu próprio repositório e workflow.

## 6. Próximas alterações
Edite arquivos pelo Termux usando `nano`, ou outro editor Android. Depois rode novamente:

```bash
bash scripts/publicar.sh SEU_USUARIO/astra-mobile
```

O envio ao branch `main` dispara automaticamente uma compilação. O script não solicita uma segunda execução, evitando builds duplicados.

## Segurança e evolução
- Não coloque chaves de API dentro do APK ou no repositório.
- Para IA online, usaremos um backend protegido e variáveis secretas do GitHub/servidor.
- O app não instalará atualizações de código silenciosamente. Cada APK será compilado e instalado com sua confirmação.
- O aprendizado atual é apenas salvar memórias e preferências que você escolhe registrar.

## Requisitos
- Android 8.0 ou superior (minSdk 26).
- Termux atualizado.
- Conta GitHub.
- Internet para sincronizar e compilar na nuvem.
